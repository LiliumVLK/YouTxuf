package eus.garbi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/** Servicio en primer plano: mantiene el vídeo sonando con la pantalla apagada y muestra los controles. */
public class PlaybackService extends Service {

    interface Ctl { void play(); void pause(); void toggle(); void stopAll(); }

    static volatile Ctl ctl;
    /** Cuándo se ha conectado un auricular (lo apunta MainActivity). */
    static volatile long headsetConnectedAt;
    static boolean justConnected() { return android.os.SystemClock.elapsedRealtime() - headsetConnectedAt < 3000; }
    static volatile String title = "YouTxuf";
    static volatile boolean playing;
    private static PlaybackService instance;

    static final String CH = "playback";
    static final String A_TOGGLE = "eus.garbi.TOGGLE", A_STOP = "eus.garbi.STOP";

    private MediaSession session;
    private PowerManager.WakeLock wake;
    private WifiManager.WifiLock wifi;

    static void start(Context c) {
        if (instance != null) { instance.refresh(); return; }
        try {
            Intent i = new Intent(c, PlaybackService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception ignored) { }
    }

    static volatile String author = "", vid = "";
    private static volatile android.graphics.Bitmap art;
    private static volatile String artFor = "";

    static void update(String t, boolean p, String id, String by) {
        title = t == null || t.isEmpty() ? "YouTxuf" : t;
        playing = p;
        author = by == null ? "" : by;
        String nid = id == null ? "" : id;
        if (!nid.equals(vid)) { vid = nid; art = null; loadArt(nid); }
        if (instance != null) instance.refresh();
    }

    /** Miniatura del vídeo para el reproductor de la barra de notificaciones (recortada a 16:9). */
    private static void loadArt(String id) {
        if (!id.matches("[A-Za-z0-9_-]{11}")) return;
        new Thread(() -> {
            android.graphics.Bitmap b = null;
            for (String q : new String[]{"maxresdefault", "hqdefault"}) {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://i.ytimg.com/vi/" + id + "/" + q + ".jpg").openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(8000);
                    if (c.getResponseCode() != 200) continue;
                    try (java.io.InputStream in = c.getInputStream()) { b = android.graphics.BitmapFactory.decodeStream(in); }
                    if (b != null && b.getWidth() > 130) break;   // maxres inexistente = imagen gris de 120 px
                    b = null;
                } catch (Exception ignored) { }
            }
            if (b == null) return;
            int w = b.getWidth(), h = b.getHeight(), ch = Math.min(h, w * 9 / 16);
            android.graphics.Bitmap crop = android.graphics.Bitmap.createBitmap(b, 0, (h - ch) / 2, w, ch);
            if (crop.getWidth() > 640) crop = android.graphics.Bitmap.createScaledBitmap(crop, 640, 360, true);
            if (!id.equals(vid)) return;
            art = crop; artFor = id;
            PlaybackService s = instance;
            if (s != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(s::refresh);
        }).start();
    }

    static void stop(Context c) {
        if (instance != null) instance.stopSelfNow();
    }

    static boolean running() { return instance != null; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, I18n.t("Reproducción"), NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        session = new MediaSession(this, "Garbi");
        session.setCallback(new MediaSession.Callback() {
            // algunos auriculares mandan «pausa» o «play» nada más conectarse: en esos segundos no se hace caso
            @Override public void onPlay() { Ctl c = ctl; if (c != null && !justConnected()) c.play(); }
            @Override public void onPause() { Ctl c = ctl; if (c != null && !justConnected()) c.pause(); }
            @Override public void onStop() { Ctl c = ctl; if (c != null) c.stopAll(); }
        });
        session.setActive(true);
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "garbi:play");
        wake.setReferenceCounted(false);
        wake.acquire(6 * 60 * 60 * 1000L);
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (wm != null) {
            wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "garbi:play");
            wifi.setReferenceCounted(false);
            wifi.acquire();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startFg();
        String a = intent == null ? null : intent.getAction();
        Ctl c = ctl;
        if (A_TOGGLE.equals(a)) { if (c != null) c.toggle(); }
        else if (A_STOP.equals(a)) { if (c != null) c.stopAll(); stopSelfNow(); }
        if (c == null && a != null) stopSelfNow();
        return START_NOT_STICKY;
    }

    private void startFg() {
        Notification n = build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(1, n);
    }

    void refresh() {
        try {
            MediaMetadata.Builder mb = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, author.isEmpty() ? "YouTxuf" : author);
            android.graphics.Bitmap a = art;
            if (a != null && vid.equals(artFor)) {
                mb.putBitmap(MediaMetadata.METADATA_KEY_ART, a);
                mb.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, a);
                mb.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, a);
            }
            session.setMetadata(mb.build());
            session.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP)
                    .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                    .build());
            getSystemService(NotificationManager.class).notify(1, build());
        } catch (Exception ignored) { }
    }

    private Notification build() {
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), fl);
        PendingIntent tog = PendingIntent.getService(this, 1, new Intent(this, PlaybackService.class).setAction(A_TOGGLE), fl);
        PendingIntent stp = PendingIntent.getService(this, 2, new Intent(this, PlaybackService.class).setAction(A_STOP), fl);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(author.isEmpty() ? (playing ? I18n.t("Reproduciendo") : I18n.t("En pausa")) : author)
                .setContentIntent(open)
                .setOngoing(playing)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, playing ? R.drawable.ic_pause : R.drawable.ic_play), playing ? I18n.t("Pausar") : I18n.t("Reproducir"), tog).build())
                .addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_close), I18n.t("Cerrar"), stp).build())
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1));
        android.graphics.Bitmap a = art;
        if (a != null && vid.equals(artFor)) b.setLargeIcon(a);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);
        return b.build();
    }

    void stopSelfNow() {
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        instance = null;
        try { session.setActive(false); session.release(); } catch (Exception ignored) { }
        try { if (wake.isHeld()) wake.release(); } catch (Exception ignored) { }
        try { if (wifi != null && wifi.isHeld()) wifi.release(); } catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
