package eus.garbi;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;

import org.json.JSONObject;

import java.io.File;

/** Reproductor para lo descargado: pantalla completa, con los gestos del reproductor de la app y sin internet. */
final class LocalPlayer {
    interface Host { void localSnack(String msg, String action, Runnable onAction); void localOpening(); void localState(); }

    private final Activity act;
    private final ViewGroup root;
    private final Host host;
    private final float d;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout page, ctrl;
    private VideoView vv;
    private ImageView art, playBtn, fsBtn;
    private TextView titleV, timeV;
    private YtSeekBar seek;
    private SeekRipple ripple;
    private File file;
    // la música suena con un reproductor propio (sin pantalla), para que siga con la app en segundo plano o la pantalla apagada
    private MediaPlayer mp;
    private boolean audio;
    // lista de reproducción: lo descargado, seguido
    private java.util.List<File> queue = new java.util.ArrayList<>();
    private java.util.List<Integer> order = new java.util.ArrayList<>();
    private int oi;
    private boolean shuffle, repeat;
    private ImageView prevBtn, nextBtn, shufBtn, repBtn;
    private TextView countV;
    private boolean prepared, landscape, ctrlShown;
    private int dur;
    private long lastSave;

    LocalPlayer(Activity a, ViewGroup root, Host host) {
        this.act = a; this.root = root; this.host = host;
        d = a.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) { return Math.round(v * d); }

    boolean isOpen() { return page != null; }

    private int statusBar() {
        int id = act.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? act.getResources().getDimensionPixelSize(id) : dp(24);
    }

    private ImageView icon(int res, int pad, View.OnClickListener l) {
        ImageView b = new ImageView(act);
        b.setImageResource(res);
        b.setColorFilter(Color.WHITE);
        b.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setOnClickListener(l);
        return b;
    }

    static boolean isVideo(File f) {
        String n = f.getName().toLowerCase(java.util.Locale.ROOT);
        return n.endsWith(".mp4") || n.endsWith(".webm") || n.endsWith(".mkv") || n.endsWith(".3gp");
    }

    void open(File f) { open(java.util.Collections.singletonList(f), 0, false); }

    /** Abre una lista: empieza por «start» y sigue con las demás (en orden o barajadas). */
    void open(java.util.List<File> list, int start, boolean shuf) {
        if (list == null || list.isEmpty()) return;
        if (page != null) close();
        host.localOpening();
        queue = new java.util.ArrayList<>(list);
        shuffle = shuf;
        repeat = App.prefs.getBoolean("lpRepeat", false);
        makeOrder(Math.max(0, Math.min(queue.size() - 1, start)));
        final File f = queue.get(order.get(oi));
        file = f;
        prepared = false;
        page = new FrameLayout(act);
        page.setBackgroundColor(0xFF000000);
        page.setClickable(true);
        page.setElevation(dp(60));

        vv = new VideoView(act);
        FrameLayout.LayoutParams vl = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        page.addView(vv, vl);

        // música: portada (o el icono) en el centro
        art = new ImageView(act);
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        art.setVisibility(isVideo(f) ? View.GONE : View.VISIBLE);
        art.setImageResource(R.drawable.ic_music);
        art.setColorFilter(0x66FFFFFF);
        page.addView(art, new FrameLayout.LayoutParams(dp(200), dp(200), Gravity.CENTER));

        ripple = new SeekRipple(act, null);
        page.addView(ripple, new FrameLayout.LayoutParams(-1, -1));

        // controles
        ctrl = new FrameLayout(act);
        ctrl.setBackgroundColor(0x66000000);
        page.addView(ctrl, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout top = new LinearLayout(act);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(4), statusBar(), dp(12), 0);
        top.addView(icon(R.drawable.ic_back, 12, v -> close()), new LinearLayout.LayoutParams(dp(48), dp(48)));
        titleV = new TextView(act);
        titleV.setText(f.getName().replaceAll("\\.[^.]+$", ""));
        titleV.setTextColor(0xFFF1F1F1);
        titleV.setTextSize(15);
        titleV.setSingleLine(true);
        titleV.setEllipsize(TextUtils.TruncateAt.END);
        titleV.setPadding(dp(6), 0, 0, 0);
        top.addView(titleV, new LinearLayout.LayoutParams(0, -2, 1f));
        ctrl.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        playBtn = icon(R.drawable.ic_pause, 14, v -> { togglePlay(); showCtrl(true); });
        GradientDrawable pb = new GradientDrawable();
        pb.setShape(GradientDrawable.OVAL);
        pb.setColor(0x55000000);
        playBtn.setBackground(pb);
        ctrl.addView(playBtn, new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER));
        // anterior / siguiente, a los lados (solo si hay lista)
        prevBtn = icon(R.drawable.ic_skip_prev, 10, v -> { step(-1, false); showCtrl(true); });
        nextBtn = icon(R.drawable.ic_skip_next, 10, v -> { step(1, false); showCtrl(true); });
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER); pl.rightMargin = dp(92); pl.leftMargin = 0;
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER); nl.leftMargin = dp(92);
        pl.setMargins(0, 0, dp(184), 0); nl.setMargins(dp(184), 0, 0, 0);
        ctrl.addView(prevBtn, pl);
        ctrl.addView(nextBtn, nl);
        boolean many = queue.size() > 1;
        prevBtn.setVisibility(many ? View.VISIBLE : View.GONE);
        nextBtn.setVisibility(many ? View.VISIBLE : View.GONE);

        LinearLayout bottom = new LinearLayout(act);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(12), 0, dp(4), dp(10));
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        timeV = new TextView(act);
        timeV.setTextColor(0xFFF1F1F1);
        timeV.setTextSize(12);
        timeV.setText("0:00 / 0:00");
        row.addView(timeV, new LinearLayout.LayoutParams(0, -2, 1f));
        countV = new TextView(act);
        countV.setTextColor(0xFFAAAAAA);
        countV.setTextSize(12);
        countV.setPadding(0, 0, dp(6), 0);
        row.addView(countV);
        shufBtn = icon(R.drawable.ic_shuffle, 11, v -> { shuffle = !shuffle; makeOrder(order.get(oi)); paintQueue(); showCtrl(true); });
        repBtn = icon(R.drawable.ic_repeat, 11, v -> { repeat = !repeat; App.prefs.edit().putBoolean("lpRepeat", repeat).apply(); paintQueue(); showCtrl(true); });
        if (queue.size() > 1) { row.addView(shufBtn, new LinearLayout.LayoutParams(dp(44), dp(44))); row.addView(repBtn, new LinearLayout.LayoutParams(dp(44), dp(44))); }
        fsBtn = icon(R.drawable.ic_fullscreen, 10, v -> setLandscape(!landscape));
        row.addView(fsBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        bottom.addView(row);
        seek = new YtSeekBar(act, null);
        seek.setInteractive(true);
        seek.setListener(new YtSeekBar.Listener() {
            @Override public void onScrubStart() { ui.removeCallbacks(hideR); }
            @Override public void onScrub(float f) { if (dur > 0) timeV.setText(MainActivity.fmtTime(f * dur / 1000.0) + " / " + MainActivity.fmtTime(dur / 1000.0)); }
            @Override public void onScrubEnd(float f) { if (prepared && dur > 0) pSeek((int) (f * dur)); showCtrl(true); }
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, dp(24));
        sl.rightMargin = dp(8);
        bottom.addView(seek, sl);
        ctrl.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        // gestos: un toque muestra/oculta, dos toques a un lado adelantan o atrasan 10 s
        GestureDetector gd = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            long lastDouble;
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) { showCtrl(!ctrlShown); return true; }
            @Override public boolean onDoubleTap(MotionEvent e) { doubleSeek(e); lastDouble = System.currentTimeMillis(); return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                // toques seguidos después de un doble toque: siguen sumando
                if (System.currentTimeMillis() - lastDouble < 700) { doubleSeek(e); lastDouble = System.currentTimeMillis(); }
                return false;
            }
        });
        View touch = new View(act);
        touch.setOnTouchListener((v, e) -> gd.onTouchEvent(e));
        page.addView(touch, page.indexOfChild(ctrl), new FrameLayout.LayoutParams(-1, -1));
        // la capa de controles deja pasar los toques que no son de un botón
        ctrl.setOnTouchListener((v, e) -> gd.onTouchEvent(e));

        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        page.setAlpha(0f);
        page.animate().alpha(1f).setDuration(200).start();

        vv.setOnPreparedListener(m -> onPrepared(vv.getDuration()));
        vv.setOnCompletionListener(m -> onCompleted());
        vv.setOnErrorListener((m, w, e) -> { onFailed(); return true; });
        paintQueue();
        load();
        showCtrl(true);
    }

    // ---- lista: orden, pasar de una a otra
    private void makeOrder(int first) {
        order = new java.util.ArrayList<>();
        for (int i = 0; i < queue.size(); i++) if (i != first) order.add(i);
        if (shuffle) java.util.Collections.shuffle(order);
        else { order.clear(); for (int i = 0; i < queue.size(); i++) order.add(i); }
        if (shuffle) { order.add(0, first); oi = 0; } else oi = first;
    }

    private void paintQueue() {
        if (countV == null) return;
        countV.setText(queue.size() > 1 ? (oi + 1) + " / " + queue.size() : "");
        if (shufBtn != null) shufBtn.setColorFilter(shuffle ? 0xFF3EA6FF : Color.WHITE);
        if (repBtn != null) repBtn.setColorFilter(repeat ? 0xFF3EA6FF : Color.WHITE);
    }

    /** Siguiente (+1) o anterior (−1). «auto» = ha terminado sola la que sonaba. */
    private void step(int d, boolean auto) {
        if (page == null || queue.size() < 2) return;
        if (d < 0 && prepared && pPos() > 4000) { pSeek(0); update(); return; }      // «anterior» primero vuelve al principio
        int n = oi + d;
        if (n >= order.size()) { if (auto && !repeat) { playBtn.setImageResource(R.drawable.ic_replay); showCtrl(true); return; } n = 0; }
        if (n < 0) n = order.size() - 1;
        savePos();
        oi = n;
        load();
    }

    /** Carga el archivo que toca de la lista. */
    private void load() {
        if (page == null) return;
        stopEngines();
        file = queue.get(order.get(oi));
        audio = !isVideo(file);
        prepared = false;
        dur = 0;
        titleV.setText(file.getName().replaceAll("\\.[^.]+$", ""));
        paintQueue();
        seek.setProgress(0); seek.setBuffered(0);
        timeV.setText("0:00 / 0:00");
        playBtn.setImageResource(R.drawable.ic_pause);
        art.setVisibility(audio ? View.VISIBLE : View.GONE);
        if (audio) { art.setImageResource(R.drawable.ic_music); art.setColorFilter(0x66FFFFFF); loadArt(file); }
        vv.setVisibility(audio ? View.GONE : View.VISIBLE);
        final File f = file;
        try {
            if (audio) {
                mp = new MediaPlayer();
                mp.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build());
                mp.setWakeMode(act.getApplicationContext(), android.os.PowerManager.PARTIAL_WAKE_LOCK);
                final MediaPlayer me = mp;
                mp.setOnPreparedListener(m -> { if (mp == me && file == f) onPrepared(m.getDuration()); });
                mp.setOnCompletionListener(m -> { if (mp == me) onCompleted(); });
                mp.setOnErrorListener((m, w, e) -> { if (mp == me) onFailed(); return true; });
                mp.setDataSource(f.getAbsolutePath());
                mp.prepareAsync();
            } else {
                vv.setVideoPath(f.getAbsolutePath());
            }
        } catch (Exception e) { onFailed(); }
        host.localState();
    }

    private void onPrepared(int d) {
        if (page == null) return;
        prepared = true;
        dur = d;
        double at = savedPos();
        if (queue.size() < 2 && App.prefs.getBoolean("resumeOn", true) && at > 15 && at * 1000 < dur - 20000) {
            pSeek((int) (at * 1000));
            host.localSnack(I18n.t("Continuando desde ") + MainActivity.fmtTime(at), I18n.t("AL INICIO"), () -> { if (page != null) pSeek(0); });
        }
        focus(true);
        pStart();
        showCtrl(true);
        ui.removeCallbacks(tick);
        tick.run();
        host.localState();
    }

    private void onCompleted() {
        if (page == null) return;
        removePos();
        if (queue.size() > 1) step(1, true);
        else { playBtn.setImageResource(R.drawable.ic_replay); showCtrl(true); }
        host.localState();
    }

    private int fails;
    private void onFailed() {
        if (page == null) return;
        // en una lista, un archivo que no se puede reproducir se salta (sin entrar en bucle si fallan todos)
        if (queue.size() > 1 && ++fails < queue.size()) { ui.post(() -> step(1, false)); return; }
        host.localSnack(I18n.t("No se ha podido reproducir este archivo"), null, null);
        close();
    }

    // ---- los dos motores (vídeo en pantalla / música sin pantalla) detrás de las mismas órdenes
    private boolean pIsPlaying() { try { return audio ? mp != null && prepared && mp.isPlaying() : vv != null && vv.isPlaying(); } catch (Exception e) { return false; } }
    private int pPos() { try { return audio ? (mp != null && prepared ? mp.getCurrentPosition() : 0) : (vv != null ? vv.getCurrentPosition() : 0); } catch (Exception e) { return 0; } }
    private void pSeek(int ms) { try { ms = Math.max(0, ms); if (audio) { if (mp != null && prepared) mp.seekTo(ms); } else if (vv != null) vv.seekTo(ms); } catch (Exception ignored) { } }
    private void pStart() { try { if (audio) { if (mp != null && prepared) mp.start(); } else if (vv != null) vv.start(); } catch (Exception ignored) { } }
    private void pPause() { try { if (audio) { if (mp != null && prepared && mp.isPlaying()) mp.pause(); } else if (vv != null) vv.pause(); } catch (Exception ignored) { } }
    private int pBuffer() { return audio ? 100 : (vv != null ? vv.getBufferPercentage() : 0); }
    private void stopEngines() {
        try { if (mp != null) { mp.setOnCompletionListener(null); mp.setOnErrorListener(null); mp.release(); } } catch (Exception ignored) { }
        mp = null;
        try { if (vv != null) vv.stopPlayback(); } catch (Exception ignored) { }
    }

    // ---- otra app empieza a sonar (o entra una llamada): se pausa
    private final android.media.AudioManager.OnAudioFocusChangeListener focusL = ch -> {
        if (ch == android.media.AudioManager.AUDIOFOCUS_LOSS || ch == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) ui.post(() -> pause());
    };
    private void focus(boolean on) {
        try {
            android.media.AudioManager am = (android.media.AudioManager) act.getSystemService(android.content.Context.AUDIO_SERVICE);
            if (on) am.requestAudioFocus(focusL, android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.AUDIOFOCUS_GAIN);
            else am.abandonAudioFocus(focusL);
        } catch (Exception ignored) { }
    }

    // ---- para el aviso de reproducción de la barra de notificaciones
    boolean isPlaying() { return page != null && pIsPlaying(); }
    boolean isAudio() { return page != null && audio; }
    String title() { return file == null ? "" : file.getName().replaceAll("\\.[^.]+$", ""); }
    void play() { if (page != null && prepared && !pIsPlaying()) { focus(true); pStart(); update(); host.localState(); } }
    void pause() { if (page != null && pIsPlaying()) { pPause(); savePos(); update(); host.localState(); } }

    private void loadArt(File f) {
        new Thread(() -> {
            Bitmap b = null;
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(f.getAbsolutePath());
                byte[] a = r.getEmbeddedPicture();
                if (a != null) b = BitmapFactory.decodeByteArray(a, 0, a.length);
            } catch (Exception ignored) {
            } finally { try { r.release(); } catch (Exception ignored) { } }
            final Bitmap fb = b;
            if (fb != null) ui.post(() -> { if (art != null) { art.clearColorFilter(); art.setImageBitmap(fb); } });
        }).start();
    }

    private void doubleSeek(MotionEvent e) {
        if (!prepared) return;
        boolean right = e.getX() > page.getWidth() / 2f;
        ripple.show(right, e.getX(), e.getY(), true);
        int sec = App.prefs.getInt("dtSeek", 10) * 1000;
        int p = pPos() + (right ? sec : -sec);
        pSeek(Math.max(0, Math.min(dur - 500, p)));
        update();
    }

    private void togglePlay() {
        if (!prepared) return;
        if (pIsPlaying()) { pPause(); savePos(); }
        else { if (dur > 0 && pPos() >= dur - 300) pSeek(0); focus(true); pStart(); }
        update();
        host.localState();
    }

    private final Runnable hideR = () -> showCtrl(false);

    private void showCtrl(boolean on) {
        if (ctrl == null) return;
        ctrlShown = on;
        ui.removeCallbacks(hideR);
        ctrl.animate().cancel();
        if (on) {
            ctrl.setVisibility(View.VISIBLE);
            ctrl.animate().alpha(1f).setDuration(150).start();
            if (pIsPlaying() && !audio) ui.postDelayed(hideR, 3000);
        } else if (isVideo(file)) {
            ctrl.animate().alpha(0f).setDuration(200).withEndAction(() -> { if (ctrl != null && !ctrlShown) ctrl.setVisibility(View.INVISIBLE); }).start();
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (page == null) return;
            update();
            long now = System.currentTimeMillis();
            if (pIsPlaying() && now - lastSave > 5000) { lastSave = now; savePos(); }
            ui.postDelayed(this, 250);
        }
    };

    private void update() {
        if (page == null || !prepared) return;
        int p = pPos();
        if (!seek.isScrubbing()) {
            seek.setProgress(dur > 0 ? p / (float) dur : 0);
            seek.setBuffered(pBuffer() / 100f);
            timeV.setText(MainActivity.fmtTime(p / 1000.0) + " / " + MainActivity.fmtTime(dur / 1000.0));
        }
        boolean playing = pIsPlaying();
        if (playing || p < dur - 300) playBtn.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private void setLandscape(boolean on) {
        landscape = on;
        act.setRequestedOrientation(on ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        fsBtn.setImageResource(on ? R.drawable.ic_fullscreen_exit : R.drawable.ic_fullscreen);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = act.getWindow().getInsetsController();
            if (c != null) {
                if (on) { c.hide(WindowInsets.Type.systemBars()); c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
                else c.show(WindowInsets.Type.systemBars());
            }
        }
    }

    void close() {
        if (page == null) return;
        savePos();
        ui.removeCallbacks(tick);
        ui.removeCallbacks(hideR);
        if (landscape) setLandscape(false);
        act.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        final FrameLayout pg = page;
        stopEngines();
        focus(false);
        page = null; vv = null; ctrl = null; art = null; countV = null;
        host.localState();
        pg.animate().alpha(0f).setDuration(180).withEndAction(() -> root.removeView(pg)).start();
    }

    /** La app pasa a segundo plano: el vídeo se pausa (no se ve), la música sigue sonando. */
    void onPause() { if (page != null && !audio && pIsPlaying()) { pPause(); savePos(); update(); host.localState(); } }

    // ---- seguir donde lo dejaste (también con lo descargado)
    private String key() { return file.getAbsolutePath() + "|" + file.length(); }

    private double savedPos() {
        try {
            JSONObject o = new JSONObject(App.prefs.getString("resumeLocal", "{}")).optJSONObject(key());
            return o == null ? -1 : o.optDouble("t", -1);
        } catch (Exception e) { return -1; }
    }

    private void removePos() {
        try {
            JSONObject all = new JSONObject(App.prefs.getString("resumeLocal", "{}"));
            all.remove(key());
            App.prefs.edit().putString("resumeLocal", all.toString()).apply();
        } catch (Exception ignored) { }
    }

    private void savePos() {
        if (page == null || !prepared || file == null || !App.prefs.getBoolean("resumeOn", true)) return;
        try {
            double t = pPos() / 1000.0;
            JSONObject all = new JSONObject(App.prefs.getString("resumeLocal", "{}"));
            if (t < 10 || t * 1000 > dur - 30000 || dur < 90000) all.remove(key());
            else all.put(key(), new JSONObject().put("t", t).put("at", System.currentTimeMillis()));
            if (all.length() > 200) {
                String oldest = null; long ot = Long.MAX_VALUE;
                for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
                    String k = it.next(); JSONObject o = all.optJSONObject(k); long a = o == null ? 0 : o.optLong("at");
                    if (a < ot) { ot = a; oldest = k; }
                }
                if (oldest != null) all.remove(oldest);
            }
            App.prefs.edit().putString("resumeLocal", all.toString()).apply();
        } catch (Exception ignored) { }
    }
}
