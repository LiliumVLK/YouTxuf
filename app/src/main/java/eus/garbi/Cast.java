package eus.garbi;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.mediarouter.media.MediaRouteSelector;
import androidx.mediarouter.media.MediaRouter;

import com.google.android.gms.cast.CastMediaControlIntent;
import com.google.android.gms.cast.MediaInfo;
import com.google.android.gms.cast.MediaLoadRequestData;
import com.google.android.gms.cast.MediaMetadata;
import com.google.android.gms.cast.framework.CastContext;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.SessionManager;
import com.google.android.gms.cast.framework.SessionManagerListener;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import com.google.android.gms.common.images.WebImage;

import org.schabi.newpipe.extractor.services.youtube.ItagItem;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import eus.garbi.dl.Extract;

/**
 * Chromecast: busca dispositivos, abre sesión con el receptor multimedia de Google y le manda el vídeo.
 * El vídeo se sirve desde el móvil (manifiesto DASH con varias calidades + audio, pasando por un pequeño
 * servidor local que añade las cabeceras que exige el Chromecast). Sin anuncios.
 */
public final class Cast {

    public interface Host {
        void castSnack(String msg);
        void castStarted(String vid); // se ha empezado a ver en la tele: el móvil pasa a modo Chromecast
        void castStateChanged();     // cambia el icono del botón
        void castSentToTv();         // el vídeo se ha abierto en YouTxuf TV: aquí se deja de reproducir
    }

    private final Activity act;
    private final ViewGroup root;
    private final Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private CastContext ctx;
    private MediaRouter router;
    private MediaRouteSelector selector;
    private FrameLayout dlg;
    private LinearLayout list;
    private TextView searching;
    private String pVid, pTitle, pAuthor;
    private double pStart;
    private boolean pending;
    private String castVid = "";

    public Cast(Activity a, ViewGroup root, Host host) {
        this.act = a;
        this.root = root;
        this.host = host;
        try {
            ctx = CastContext.getSharedInstance(a);
            router = MediaRouter.getInstance(a);
            selector = new MediaRouteSelector.Builder()
                    .addControlCategory(CastMediaControlIntent.categoryForCast(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID))
                    .build();
            ctx.getSessionManager().addSessionManagerListener(sessions, CastSession.class);
        } catch (Throwable t) {
            ctx = null;
        }
    }

    public boolean available() { return ctx != null; }

    public boolean connected() {
        CastSession s = session();
        return s != null && s.isConnected();
    }

    private CastSession session() {
        try { return ctx == null ? null : ctx.getSessionManager().getCurrentCastSession(); } catch (Throwable t) { return null; }
    }

    public String deviceName() {
        CastSession s = session();
        try { return s != null && s.getCastDevice() != null ? s.getCastDevice().getFriendlyName() : I18n.t("la tele"); } catch (Throwable t) { return I18n.t("la tele"); }
    }

    // ------------------------------------------------------------------ botón

    /** Toca el botón de enviar: si ya hay tele conectada se manda/controla, si no se buscan dispositivos. */
    public void open(String vid, String title, String author, double startSec) {
        if (vid == null || vid.isEmpty()) { host.castSnack(I18n.t("No hay ningún vídeo para enviar")); return; }
        pVid = vid; pTitle = title == null ? "" : title; pAuthor = author == null ? "" : author; pStart = Math.max(0, startSec);
        if (connected()) showControl();
        else showPicker();
    }

    public boolean onBack() {
        if (dlg == null) return false;
        close();
        return true;
    }

    // ------------------------------------------------------------------ sesiones

    private final SessionManagerListener<CastSession> sessions = new SessionManagerListener<CastSession>() {
        @Override public void onSessionStarting(CastSession s) { }
        @Override public void onSessionStarted(CastSession s, String id) { host.castStateChanged(); if (pending) { pending = false; load(); } }
        @Override public void onSessionStartFailed(CastSession s, int e) { pending = false; host.castSnack(I18n.t("No se ha podido conectar con el dispositivo")); host.castStateChanged(); }
        @Override public void onSessionEnding(CastSession s) { }
        @Override public void onSessionEnded(CastSession s, int e) { host.castStateChanged(); }
        @Override public void onSessionResuming(CastSession s, String id) { }
        @Override public void onSessionResumed(CastSession s, boolean b) { host.castStateChanged(); if (pending) { pending = false; load(); } }
        @Override public void onSessionResumeFailed(CastSession s, int e) { host.castStateChanged(); }
        @Override public void onSessionSuspended(CastSession s, int r) { }
    };

    // ------------------------------------------------------------------ diálogos (estilo YouTube)

    private float d() { return act.getResources().getDisplayMetrics().density; }

    private LinearLayout card(String titleText) {
        float d = d();
        close();
        dlg = new FrameLayout(act);
        dlg.setBackgroundColor(0x99000000);
        dlg.setClickable(true);
        dlg.setElevation(d * 40);
        dlg.setOnClickListener(v -> close());
        LinearLayout c = new LinearLayout(act);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF212121);
        bg.setCornerRadius(d * 12);
        c.setBackground(bg);
        c.setPadding(0, (int) (d * 20), 0, (int) (d * 8));
        TextView t = new TextView(act);
        t.setText(titleText);
        t.setTextColor(0xFFF1F1F1);
        t.setTextSize(18);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding((int) (d * 24), 0, (int) (d * 24), (int) (d * 10));
        c.addView(t);
        int w = (int) Math.min(d * 340, act.getResources().getDisplayMetrics().widthPixels - d * 48);
        dlg.addView(c, new FrameLayout.LayoutParams(w, -2, Gravity.CENTER));
        root.addView(dlg, new FrameLayout.LayoutParams(-1, -1));
        dlg.setAlpha(0f);
        dlg.animate().alpha(1f).setDuration(160).start();
        c.setScaleX(0.94f); c.setScaleY(0.94f);
        c.animate().scaleX(1f).scaleY(1f).setDuration(200).start();
        return c;
    }

    private View row(int icon, String text, String sub, View.OnClickListener l) {
        float d = d();
        LinearLayout r = new LinearLayout(act);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding((int) (d * 24), (int) (d * 12), (int) (d * 24), (int) (d * 12));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), null, new GradientDrawable() {{ setColor(0xFFFFFFFF); }}));
        r.setClickable(true);
        r.setOnClickListener(l);
        if (icon != 0) {
            ImageView iv = new ImageView(act);
            iv.setImageResource(icon);
            r.addView(iv, new LinearLayout.LayoutParams((int) (d * 24), (int) (d * 24)));
        }
        LinearLayout tx = new LinearLayout(act);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(icon != 0 ? (int) (d * 20) : 0, 0, 0, 0);
        TextView a = new TextView(act);
        a.setText(text);
        a.setTextColor(0xFFF1F1F1);
        a.setTextSize(15);
        tx.addView(a);
        if (sub != null && !sub.isEmpty()) {
            TextView b = new TextView(act);
            b.setText(sub);
            b.setTextColor(0xFFAAAAAA);
            b.setTextSize(12.5f);
            tx.addView(b);
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    private View textButton(String text, View.OnClickListener l) {
        float d = d();
        LinearLayout wrap = new LinearLayout(act);
        wrap.setGravity(Gravity.END);
        wrap.setPadding(0, (int) (d * 6), (int) (d * 12), 0);
        TextView b = new TextView(act);
        b.setText(text);
        b.setTextColor(0xFF3EA6FF);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setPadding((int) (d * 16), (int) (d * 12), (int) (d * 16), (int) (d * 12));
        GradientDrawable m = new GradientDrawable();
        m.setColor(0xFFFFFFFF);
        m.setCornerRadius(d * 20);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, m));
        b.setClickable(true);
        b.setOnClickListener(l);
        wrap.addView(b);
        return wrap;
    }

    private void close() {
        if (router != null) try { router.removeCallback(discovery); } catch (Throwable ignored) { }
        if (dlg == null) return;
        final View v = dlg;
        dlg = null;
        list = null;
        v.animate().alpha(0f).setDuration(140).withEndAction(() -> root.removeView(v)).start();
    }

    // ---- elegir dispositivo
    private final MediaRouter.Callback discovery = new MediaRouter.Callback() {
        @Override public void onRouteAdded(MediaRouter r, MediaRouter.RouteInfo i) { fillRoutes(); }
        @Override public void onRouteRemoved(MediaRouter r, MediaRouter.RouteInfo i) { fillRoutes(); }
        @Override public void onRouteChanged(MediaRouter r, MediaRouter.RouteInfo i) { fillRoutes(); }
    };

    private void showPicker() {
        LinearLayout c = card(I18n.t("Enviar a un dispositivo"));
        float d = d();
        searching = new TextView(act);
        searching.setText(I18n.t("Buscando dispositivos en tu red Wi‑Fi…"));
        searching.setTextColor(0xFFAAAAAA);
        searching.setTextSize(14);
        searching.setPadding((int) (d * 24), (int) (d * 4), (int) (d * 24), (int) (d * 10));
        c.addView(searching);
        ScrollView sv = new ScrollView(act);
        list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        c.addView(sv, new LinearLayout.LayoutParams(-1, -2));
        c.addView(textButton(I18n.t("Cancelar"), v -> close()));
        try {
            if (router != null) router.addCallback(selector, discovery, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN | MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY);
        } catch (Throwable ignored) { }
        // teles con YouTxuf TV instalada: el vídeo se abre en esa app, no en el Chromecast
        tvs.clear();
        final LinearLayout mine = list;
        TvLink.discover(act, found -> { if (list == null || list != mine) return; tvs.clear(); tvs.addAll(found); fillRoutes(); });
        fillRoutes();
        ui.postDelayed(() -> {
            if (list != null && list.getChildCount() == 0 && searching != null)
                searching.setText(I18n.t("No aparece ninguna tele. Comprueba que el móvil y la tele estén en la misma red Wi‑Fi."));
        }, 9000);
    }

    private final List<TvLink.Tv> tvs = new ArrayList<>();

    /** La dirección en la red de un Chromecast (para saber si es una tele que también tiene YouTxuf TV). */
    private static String routeIp(MediaRouter.RouteInfo r) {
        try {
            com.google.android.gms.cast.CastDevice cd = com.google.android.gms.cast.CastDevice.getFromBundle(r.getExtras());
            return cd == null || cd.getInetAddress() == null ? null : cd.getInetAddress().getHostAddress();
        } catch (Throwable t) { return null; }
    }

    private void sendToTv(TvLink.Tv tv) {
        final String vid = pVid; final double at = pStart;
        close();
        host.castSnack(I18n.t("Enviando a ") + tv.name + "…");
        TvLink.play(tv, vid, at, (ok, opened) -> {
            if (!ok) { host.castSnack(I18n.t("No se ha podido enviar a ") + tv.name + I18n.t(". Comprueba que la tele esté encendida")); return; }
            if (opened) { host.castSentToTv(); host.castSnack(I18n.t("Abierto en YouTxuf TV · ") + tv.name); }
            else host.castSnack(I18n.t("La tele lo ha recibido, pero no puede abrirse sola: abre YouTxuf TV o actívale «Mostrar sobre otras apps»"));
        });
    }

    private void fillRoutes() {
        if (list == null) return;
        list.removeAllViews();
        Set<String> mineIps = new HashSet<>();
        for (TvLink.Tv tv : tvs) {
            mineIps.add(tv.ip);
            list.addView(row(R.drawable.ic_tv, tv.name, I18n.t("Se abre en YouTxuf TV"), v -> sendToTv(tv)));
        }
        List<MediaRouter.RouteInfo> rs = new ArrayList<>();
        if (router != null) for (MediaRouter.RouteInfo r : router.getRoutes())
            if (!r.isDefault() && !r.isBluetooth() && r.isEnabled() && r.matchesSelector(selector) && !mineIps.contains(routeIp(r))) rs.add(r);   // la misma tele por Chromecast: sobra
        for (MediaRouter.RouteInfo r : rs) {
            String sub = r.getDescription() == null ? "" : r.getDescription().toString();
            list.addView(row(R.drawable.ic_cast, r.getName(), sub, v -> {
                pending = true;
                try { router.selectRoute(r); } catch (Throwable t) { pending = false; host.castSnack(I18n.t("No se ha podido conectar")); }
                host.castSnack(I18n.t("Conectando con ") + r.getName() + "…");
                close();
            }));
        }
        if (searching != null && (!rs.isEmpty() || !tvs.isEmpty())) searching.setText(I18n.t("Elige dónde ver el vídeo"));
    }

    // ---- ya conectado
    private void showControl() {
        LinearLayout c = card(I18n.t("Conectado a ") + deviceName());
        RemoteMediaClient rc = client();
        float d = d();
        if (rc != null && rc.getMediaInfo() != null && rc.getMediaInfo().getMetadata() != null) {
            TextView now = new TextView(act);
            now.setText(I18n.t("Ahora: ") + rc.getMediaInfo().getMetadata().getString(MediaMetadata.KEY_TITLE));
            now.setTextColor(0xFFAAAAAA);
            now.setTextSize(13.5f);
            now.setMaxLines(2);
            now.setPadding((int) (d * 24), 0, (int) (d * 24), (int) (d * 8));
            c.addView(now);
        }
        c.addView(row(R.drawable.ic_cast_on, I18n.t("Ver este vídeo en la tele"), pTitle, v -> { close(); load(); }));
        if (rc != null && rc.hasMediaSession()) {
            boolean playing = rc.isPlaying();
            c.addView(row(playing ? R.drawable.ic_pause : R.drawable.ic_play, playing ? I18n.t("Pausar en la tele") : I18n.t("Reanudar en la tele"), null, v -> {
                close();
                try { if (rc.isPlaying()) rc.pause(); else rc.play(); } catch (Throwable ignored) { }
            }));
        }
        c.addView(row(R.drawable.ic_close, I18n.t("Dejar de enviar"), null, v -> {
            close();
            String dn = deviceName();
            stop();
            host.castSnack(I18n.t("Has dejado de enviar a ") + dn);
        }));
        c.addView(textButton(I18n.t("Cerrar"), v -> close()));
    }

    private RemoteMediaClient client() {
        CastSession s = session();
        return s == null ? null : s.getRemoteMediaClient();
    }

    // ------------------------------------------------------------------ mando a distancia

    /** Manda directamente otro vídeo a la tele (ya conectada). */
    public void send(String vid, String title, String author, double startSec) {
        if (!connected() || vid == null || vid.isEmpty()) return;
        pVid = vid; pTitle = title == null ? "" : title; pAuthor = author == null ? "" : author; pStart = Math.max(0, startSec);
        load();
    }

    public String castingVid() { return castVid; }

    public void togglePlay() { RemoteMediaClient rc = client(); try { if (rc != null) rc.togglePlayback(); } catch (Throwable ignored) { } }
    public void play() { RemoteMediaClient rc = client(); try { if (rc != null) rc.play(); } catch (Throwable ignored) { } }
    public void pause() { RemoteMediaClient rc = client(); try { if (rc != null) rc.pause(); } catch (Throwable ignored) { } }

    public void seek(double sec) {
        RemoteMediaClient rc = client();
        try {
            if (rc != null) rc.seek(new com.google.android.gms.cast.MediaSeekOptions.Builder().setPosition((long) (sec * 1000)).build());
        } catch (Throwable ignored) { }
    }

    /** Deja de enviar: la tele se para y se cierra la sesión. */
    public void stop() {
        castVid = "";
        try { if (ctx != null) ctx.getSessionManager().endCurrentSession(true); } catch (Throwable ignored) { }
    }

    public double remoteDuration() {
        RemoteMediaClient rc = client();
        try { return rc == null ? 0 : rc.getStreamDuration() / 1000.0; } catch (Throwable t) { return 0; }
    }

    public boolean remotePlaying() {
        RemoteMediaClient rc = client();
        try { return rc != null && rc.isPlaying(); } catch (Throwable t) { return false; }
    }

    public boolean remoteBuffering() {
        RemoteMediaClient rc = client();
        try { return rc != null && (rc.isBuffering() || rc.isLoadingNextItem() || rc.getPlayerState() == com.google.android.gms.cast.MediaStatus.PLAYER_STATE_LOADING); } catch (Throwable t) { return false; }
    }

    public boolean remoteEnded() {
        RemoteMediaClient rc = client();
        try { return rc != null && rc.getPlayerState() == com.google.android.gms.cast.MediaStatus.PLAYER_STATE_IDLE && rc.getIdleReason() == com.google.android.gms.cast.MediaStatus.IDLE_REASON_FINISHED; } catch (Throwable t) { return false; }
    }

    /** Segundos por los que va la tele (para seguir en el móvil al dejar de enviar). */
    public double remotePosition() {
        RemoteMediaClient rc = client();
        try { return rc == null ? -1 : rc.getApproximateStreamPosition() / 1000.0; } catch (Throwable t) { return -1; }
    }

    // ------------------------------------------------------------------ enviar el vídeo

    private void load() {
        final String vid = pVid, title = pTitle, author = pAuthor;
        final double start = pStart;
        host.castSnack(I18n.t("Preparando el vídeo para ") + deviceName() + "…");
        new Thread(() -> {
            try {
                StreamInfo info = Extract.info(vid);
                String ip = wifiIp();
                MediaInfo.Builder mb;
                boolean live = info.getStreamType() == StreamType.LIVE_STREAM || info.getStreamType() == StreamType.AUDIO_LIVE_STREAM;
                String thumb = "https://i.ytimg.com/vi/" + vid + "/hqdefault.jpg";
                MediaMetadata md = new MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE);
                String t = title.isEmpty() ? info.getName() : title;
                md.putString(MediaMetadata.KEY_TITLE, t);
                md.putString(MediaMetadata.KEY_SUBTITLE, author.isEmpty() ? info.getUploaderName() : author);
                md.addImage(new WebImage(Uri.parse(thumb)));
                if (live && info.getHlsUrl() != null && !info.getHlsUrl().isEmpty()) {
                    mb = new MediaInfo.Builder(info.getHlsUrl()).setStreamType(MediaInfo.STREAM_TYPE_LIVE)
                            .setContentType("application/x-mpegURL");
                } else {
                    if (ip == null) throw new Exception("wifi");
                    Server s = Server.get();
                    String mpd = buildMpd(info, s, ip);
                    if (mpd != null) {
                        String tok = s.putText(mpd, "application/dash+xml");
                        mb = new MediaInfo.Builder("http://" + ip + ":" + s.port + "/" + tok + ".mpd")
                                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED).setContentType("application/dash+xml");
                    } else {
                        // sin flujos separados: vídeo con audio de siempre (menos calidad)
                        VideoStream best = null;
                        for (VideoStream v : info.getVideoStreams())
                            if (v.getDeliveryMethod() == DeliveryMethod.PROGRESSIVE_HTTP && v.isUrl() && (best == null || v.getHeight() > best.getHeight())) best = v;
                        if (best == null) throw new Exception("streams");
                        String tok = s.putUrl(best.getContent(), "video/mp4");
                        mb = new MediaInfo.Builder("http://" + ip + ":" + s.port + "/" + tok)
                                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED).setContentType("video/mp4");
                    }
                    if (info.getDuration() > 0) mb.setStreamDuration(info.getDuration() * 1000L);
                }
                final MediaInfo mi = mb.setMetadata(md).build();
                ui.post(() -> {
                    RemoteMediaClient rc = client();
                    if (rc == null) { host.castSnack(I18n.t("Se ha perdido la conexión con la tele")); return; }
                    MediaLoadRequestData req = new MediaLoadRequestData.Builder().setMediaInfo(mi).setAutoplay(true)
                            .setCurrentTime(live ? 0 : (long) (start * 1000)).build();
                    rc.load(req).setResultCallback(r -> {
                        if (r.getStatus().isSuccess()) host.castSnack(I18n.t("Reproduciendo en ") + deviceName());
                        else host.castSnack(I18n.t("La tele no ha podido abrir el vídeo"));
                    });
                    castVid = vid;
                    host.castStarted(vid);
                });
            } catch (Exception e) {
                final String m = "wifi".equals(e.getMessage()) ? I18n.t("Conéctate a la misma red Wi‑Fi que la tele") : I18n.t("No se ha podido preparar el vídeo para enviarlo");
                ui.post(() -> host.castSnack(m));
            }
        }, "cast-load").start();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Manifiesto DASH: varias calidades H.264 (hasta 1080p) + el mejor audio AAC. */
    private static String buildMpd(StreamInfo info, Server s, String ip) {
        List<VideoStream> vids = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        List<VideoStream> all = new ArrayList<>(info.getVideoOnlyStreams());
        Collections.sort(all, (a, b) -> b.getHeight() != a.getHeight() ? b.getHeight() - a.getHeight() : b.getFps() - a.getFps());
        for (VideoStream v : all) {
            ItagItem it = v.getItagItem();
            String c = v.getCodec() == null ? "" : v.getCodec();
            if (it == null || v.getDeliveryMethod() != DeliveryMethod.PROGRESSIVE_HTTP || !v.isUrl() || !c.startsWith("avc1")) continue;
            if (v.getHeight() > 1080 || v.getHeight() <= 0 || it.getIndexEnd() <= 0 || it.getInitEnd() <= 0) continue;
            if (!seen.add(v.getHeight())) continue;
            vids.add(v);
        }
        AudioStream aud = null;
        for (AudioStream a : info.getAudioStreams()) {
            ItagItem it = a.getItagItem();
            String c = a.getCodec() == null ? "" : a.getCodec();
            if (it == null || a.getDeliveryMethod() != DeliveryMethod.PROGRESSIVE_HTTP || !a.isUrl() || !c.startsWith("mp4a")) continue;
            if (it.getIndexEnd() <= 0 || it.getInitEnd() <= 0) continue;
            // pista de audio original si hay varias (doblajes)
            boolean orig = it.getAudioTrackType() == null || it.getAudioTrackType().name().equals("ORIGINAL");
            boolean bestOrig = aud == null || aud.getItagItem().getAudioTrackType() == null || aud.getItagItem().getAudioTrackType().name().equals("ORIGINAL");
            if (aud == null || (orig && !bestOrig) || (orig == bestOrig && a.getAverageBitrate() > aud.getAverageBitrate())) aud = a;
        }
        if (vids.isEmpty() || aud == null) return null;
        double dur = info.getDuration();
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<MPD xmlns=\"urn:mpeg:dash:schema:mpd:2011\" profiles=\"urn:mpeg:dash:profile:isoff-on-demand:2011\" type=\"static\" minBufferTime=\"PT2S\"");
        if (dur > 0) sb.append(" mediaPresentationDuration=\"PT").append(dur).append("S\"");
        sb.append(">\n<Period>\n<AdaptationSet id=\"0\" contentType=\"video\" mimeType=\"video/mp4\" subsegmentAlignment=\"true\" subsegmentStartsWithSAP=\"1\">\n");
        int n = 0;
        for (VideoStream v : vids) {
            ItagItem it = v.getItagItem();
            String tok = s.putUrl(v.getContent(), "video/mp4");
            int bw = it.getBitrate() > 0 ? it.getBitrate() : Math.max(300000, v.getHeight() * 4000);
            sb.append(String.format(Locale.ROOT, "<Representation id=\"v%d\" codecs=\"%s\" bandwidth=\"%d\" width=\"%d\" height=\"%d\" frameRate=\"%d\">\n",
                    n++, esc(v.getCodec()), bw, v.getWidth() > 0 ? v.getWidth() : v.getHeight() * 16 / 9, v.getHeight(), v.getFps() > 0 ? v.getFps() : 30));
            sb.append("<BaseURL>").append(esc("http://" + ip + ":" + s.port + "/" + tok)).append("</BaseURL>\n");
            sb.append(String.format(Locale.ROOT, "<SegmentBase indexRange=\"%d-%d\"><Initialization range=\"%d-%d\"/></SegmentBase>\n</Representation>\n",
                    it.getIndexStart(), it.getIndexEnd(), it.getInitStart(), it.getInitEnd()));
        }
        sb.append("</AdaptationSet>\n");
        ItagItem ai = aud.getItagItem();
        String atok = s.putUrl(aud.getContent(), "audio/mp4");
        sb.append("<AdaptationSet id=\"1\" contentType=\"audio\" mimeType=\"audio/mp4\" subsegmentAlignment=\"true\" subsegmentStartsWithSAP=\"1\">\n");
        sb.append(String.format(Locale.ROOT, "<Representation id=\"a0\" codecs=\"%s\" bandwidth=\"%d\" audioSamplingRate=\"%d\">\n",
                esc(aud.getCodec()), ai.getBitrate() > 0 ? ai.getBitrate() : 128000, ai.getSampleRate() > 0 ? ai.getSampleRate() : 44100));
        sb.append(String.format(Locale.ROOT, "<AudioChannelConfiguration schemeIdUri=\"urn:mpeg:dash:23003:3:audio_channel_configuration:2011\" value=\"%d\"/>\n",
                ai.getAudioChannels() > 0 ? ai.getAudioChannels() : 2));
        sb.append("<BaseURL>").append(esc("http://" + ip + ":" + s.port + "/" + atok)).append("</BaseURL>\n");
        sb.append(String.format(Locale.ROOT, "<SegmentBase indexRange=\"%d-%d\"><Initialization range=\"%d-%d\"/></SegmentBase>\n</Representation>\n</AdaptationSet>\n",
                ai.getIndexStart(), ai.getIndexEnd(), ai.getInitStart(), ai.getInitEnd()));
        sb.append("</Period>\n</MPD>\n");
        return sb.toString();
    }

    /** IP del móvil en la red local (Wi‑Fi o similar). */
    static String wifiIp() {
        try {
            String fallback = null;
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                String n = ni.getName().toLowerCase(Locale.ROOT);
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    if (n.startsWith("wlan") || n.startsWith("eth") || n.startsWith("ap")) return a.getHostAddress();
                    if (fallback == null && !n.startsWith("rmnet") && !n.startsWith("ccmni") && !n.startsWith("tun")) fallback = a.getHostAddress();
                }
            }
            return fallback;
        } catch (Exception e) { return null; }
    }

    // ------------------------------------------------------------------ servidor local

    /** Servidor HTTP mínimo: sirve el manifiesto y hace de puente con googlevideo (rangos + CORS para el Chromecast). */
    static final class Server {
        private static Server inst;
        final int port;
        private final ServerSocket ss;
        private final Map<String, String[]> items = new ConcurrentHashMap<>();
        private int seq;

        static synchronized Server get() throws Exception {
            if (inst == null) inst = new Server();
            return inst;
        }

        private Server() throws Exception {
            ss = new ServerSocket(0, 50, null);
            port = ss.getLocalPort();
            Thread t = new Thread(() -> {
                while (true) {
                    try {
                        Socket c = ss.accept();
                        new Thread(() -> handle(c), "cast-http").start();
                    } catch (Exception e) { if (ss.isClosed()) return; }
                }
            }, "cast-server");
            t.setDaemon(true);
            t.start();
        }

        synchronized String putUrl(String url, String type) {
            String k = "s" + Long.toString(System.nanoTime(), 36) + (seq++);
            items.put(k, new String[]{"u", url, type});
            return k;
        }

        synchronized String putText(String text, String type) {
            String k = "m" + Long.toString(System.nanoTime(), 36) + (seq++);
            items.put(k, new String[]{"t", text, type});
            return k;
        }

        private static void cors(StringBuilder h) {
            h.append("Access-Control-Allow-Origin: *\r\n")
                    .append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
                    .append("Access-Control-Allow-Headers: *\r\n")
                    .append("Access-Control-Expose-Headers: Content-Length, Content-Range, Accept-Ranges\r\n");
        }

        private void handle(Socket c) {
            try {
                c.setSoTimeout(30000);
                InputStream in = c.getInputStream();
                OutputStream out = c.getOutputStream();
                BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.ISO_8859_1));
                String line = br.readLine();
                if (line == null) { c.close(); return; }
                String[] rq = line.split(" ");
                String method = rq.length > 0 ? rq[0] : "GET", path = rq.length > 1 ? rq[1] : "/";
                Map<String, String> hd = new HashMap<>();
                String l;
                while ((l = br.readLine()) != null && !l.isEmpty()) {
                    int i = l.indexOf(':');
                    if (i > 0) hd.put(l.substring(0, i).trim().toLowerCase(Locale.ROOT), l.substring(i + 1).trim());
                }
                StringBuilder h = new StringBuilder();
                if ("OPTIONS".equals(method)) {
                    h.append("HTTP/1.1 204 No Content\r\n");
                    cors(h);
                    h.append("Content-Length: 0\r\nConnection: close\r\n\r\n");
                    out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
                    out.flush(); c.close(); return;
                }
                String key = path.replaceFirst("^/", "").replaceFirst("\\.mpd$", "").replaceAll("[?#].*$", "");
                String[] it = items.get(key);
                if (it == null) {
                    h.append("HTTP/1.1 404 Not Found\r\n"); cors(h); h.append("Content-Length: 0\r\nConnection: close\r\n\r\n");
                    out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1)); out.flush(); c.close(); return;
                }
                if ("t".equals(it[0])) {
                    byte[] body = it[1].getBytes(StandardCharsets.UTF_8);
                    h.append("HTTP/1.1 200 OK\r\nContent-Type: ").append(it[2]).append("\r\nContent-Length: ").append(body.length).append("\r\n");
                    cors(h);
                    h.append("Cache-Control: no-cache\r\nConnection: close\r\n\r\n");
                    out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
                    if (!"HEAD".equals(method)) out.write(body);
                    out.flush(); c.close(); return;
                }
                // puente con googlevideo
                HttpURLConnection u = (HttpURLConnection) new URL(it[1]).openConnection();
                u.setRequestProperty("User-Agent", Extract.UA);
                String range = hd.get("range");
                if (range != null) u.setRequestProperty("Range", range);
                u.setRequestMethod("HEAD".equals(method) ? "HEAD" : "GET");
                u.setConnectTimeout(15000);
                u.setReadTimeout(30000);
                int code = u.getResponseCode();
                h.append("HTTP/1.1 ").append(code).append(code == 206 ? " Partial Content" : code == 200 ? " OK" : " Error").append("\r\n");
                h.append("Content-Type: ").append(it[2]).append("\r\n");
                String cl = u.getHeaderField("Content-Length"), cr = u.getHeaderField("Content-Range");
                if (cl != null) h.append("Content-Length: ").append(cl).append("\r\n");
                if (cr != null) h.append("Content-Range: ").append(cr).append("\r\n");
                h.append("Accept-Ranges: bytes\r\n");
                cors(h);
                h.append("Connection: close\r\n\r\n");
                out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
                if (!"HEAD".equals(method)) {
                    InputStream src = code >= 400 ? u.getErrorStream() : u.getInputStream();
                    if (src != null) {
                        byte[] buf = new byte[64 * 1024];
                        int n;
                        while ((n = src.read(buf)) > 0) out.write(buf, 0, n);
                        src.close();
                    }
                }
                out.flush();
                u.disconnect();
                c.close();
            } catch (Exception e) {
                try { c.close(); } catch (Exception ignored) { }
            }
        }
    }
}
