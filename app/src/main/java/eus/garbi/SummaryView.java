package eus.garbi;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.schabi.newpipe.extractor.stream.Frameset;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import eus.garbi.dl.Extract;

/** Resumen de un vídeo al mantenerlo pulsado: unos 10 segundos de imágenes repartidas por todo el vídeo
 *  (las miniaturas que YouTube usa en la barra de progreso). Tocar el resumen abre el vídeo; tocar fuera lo cierra. */
final class SummaryView {
    private static final int FRAMES = 40, STEP_MS = 250;      // 40 imágenes × 0,25 s = 10 s

    private final MainActivity act;
    private final ViewGroup root;
    private final float d;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();

    private FrameLayout page;
    private ImageView img;
    private TextView timeV, hintV;
    private View bar, spin;
    private int token, frame;
    private String id = "";
    private Frameset set;
    private double dur;
    private final Map<Integer, Bitmap> sheets = new HashMap<>();
    private long waitSince;

    SummaryView(MainActivity a, ViewGroup root) { act = a; this.root = root; d = a.getResources().getDisplayMetrics().density; }

    private int dp(float v) { return Math.round(v * d); }

    boolean isOpen() { return page != null; }

    void open(String vid, String title) {
        if (page != null) close();
        id = vid;
        final int tk = ++token;
        frame = 0; set = null; sheets.clear(); waitSince = 0;
        page = new FrameLayout(act);
        page.setBackgroundColor(0xD9000000);
        page.setClickable(true);
        page.setElevation(dp(70));
        page.setOnClickListener(v -> close());
        try { root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); } catch (Exception ignored) { }

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        int w = Math.min(root.getWidth() - dp(32), dp(520));
        if (w <= 0) w = dp(328);
        FrameLayout box = new FrameLayout(act);
        GradientDrawable bb = new GradientDrawable(); bb.setColor(0xFF000000); bb.setCornerRadius(dp(14));
        box.setBackground(bb);
        box.setClipToOutline(true);
        box.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14)); } });
        img = new ImageView(act);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(img, new FrameLayout.LayoutParams(-1, -1));
        spin = new MinimalSpinner(act, null);
        box.addView(spin, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        timeV = new TextView(act);
        timeV.setTextColor(0xFFFFFFFF); timeV.setTextSize(12);
        GradientDrawable tg = new GradientDrawable(); tg.setColor(0xB3000000); tg.setCornerRadius(dp(5));
        timeV.setBackground(tg);
        timeV.setPadding(dp(6), dp(2), dp(6), dp(2));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        tl.setMargins(0, 0, dp(8), dp(10));
        box.addView(timeV, tl);
        timeV.setVisibility(View.GONE);
        FrameLayout track = new FrameLayout(act);
        track.setBackgroundColor(0x66FFFFFF);
        bar = new View(act);
        bar.setBackgroundColor(0xFFFF0000);
        track.addView(bar, new FrameLayout.LayoutParams(0, -1));
        box.addView(track, new FrameLayout.LayoutParams(-1, dp(3), Gravity.BOTTOM));
        box.setOnClickListener(v -> { String go = id; close(); act.summaryOpen(go); });
        col.addView(box, new LinearLayout.LayoutParams(w, Math.round(w * 9f / 16f)));

        final TextView tt = new TextView(act);
        tt.setText(title);
        tt.setTextColor(0xFFF1F1F1); tt.setTextSize(15);
        tt.setMaxLines(2); tt.setEllipsize(TextUtils.TruncateAt.END);
        tt.setPadding(dp(4), dp(12), dp(4), 0);
        col.addView(tt, new LinearLayout.LayoutParams(w, -2));
        hintV = new TextView(act);
        hintV.setText(I18n.t("Preparando el resumen…"));
        hintV.setTextColor(0xFFAAAAAA); hintV.setTextSize(12);
        hintV.setPadding(dp(4), dp(4), dp(4), 0);
        col.addView(hintV, new LinearLayout.LayoutParams(w, -2));

        page.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        page.setAlpha(0f);
        page.animate().alpha(1f).setDuration(160).start();

        // mientras llegan los datos, la portada del vídeo
        bg.execute(() -> {
            Bitmap cover = fetch("https://i.ytimg.com/vi/" + vid + "/hqdefault.jpg");
            ui.post(() -> { if (tk == token && page != null && set == null && cover != null) img.setImageBitmap(cover); });
            try {
                StreamInfo info = Extract.info(vid);
                Frameset best = null;
                List<Frameset> fs = info.getPreviewFrames();
                if (fs != null) for (Frameset f : fs) if (f.getTotalCount() > 3 && (best == null || f.getFrameWidth() > best.getFrameWidth())) best = f;
                final Frameset fb = best;
                final double du = info.getDuration();
                final String nm = info.getName();
                ui.post(() -> {
                    if (tk != token || page == null) return;
                    if (tt.getText().length() == 0 && nm != null) tt.setText(nm);
                    if (fb == null || fb.getUrls() == null || fb.getUrls().isEmpty()) { fail(I18n.t("Este vídeo no tiene resumen (es un directo o es muy reciente). Toca la imagen para verlo.")); return; }
                    set = fb; dur = du;
                    hintV.setText(I18n.t("Resumen de todo el vídeo · toca la imagen para verlo"));
                    loadSheets(tk);
                    ui.post(tickR);
                });
            } catch (Throwable e) {
                DebugPanel.log("resumen: " + e);
                ui.post(() -> { if (tk == token && page != null) fail(I18n.t("No se ha podido preparar el resumen. Toca la imagen para ver el vídeo.")); });
            }
        });
    }

    private void fail(String msg) {
        if (spin != null) spin.setVisibility(View.GONE);
        if (hintV != null) hintV.setText(msg);
    }

    /** Índice (dentro de todas las miniaturas del vídeo) de la imagen k del resumen. */
    private int idxOf(int k) {
        int n = Math.max(1, set.getTotalCount() - 1);      // la última suele ser el final en negro
        return Math.min(n - 1, Math.round(k * (n - 1) / (float) Math.max(1, FRAMES - 1)));
    }

    private int perSheet() { return Math.max(1, set.getFramesPerPageX() * set.getFramesPerPageY()); }

    /** Descarga, en orden, las hojas de miniaturas que va a necesitar el resumen. */
    private void loadSheets(final int tk) {
        final Frameset f = set;
        bg.execute(() -> {
            int last = -1;
            for (int k = 0; k < FRAMES; k++) {
                if (tk != token) return;
                final int sheet = idxOfFor(f, k) / Math.max(1, f.getFramesPerPageX() * f.getFramesPerPageY());
                if (sheet == last || sheet >= f.getUrls().size()) continue;
                last = sheet;
                final Bitmap b = fetch(f.getUrls().get(sheet));
                ui.post(() -> { if (tk == token && b != null) sheets.put(sheet, b); else if (tk == token) sheets.put(sheet, null); });
            }
        });
    }

    private static int idxOfFor(Frameset f, int k) {
        int n = Math.max(1, f.getTotalCount() - 1);
        return Math.min(n - 1, Math.round(k * (n - 1) / (float) Math.max(1, FRAMES - 1)));
    }

    private final Runnable tickR = new Runnable() {
        @Override public void run() {
            if (page == null || set == null) return;
            if (frame >= FRAMES) {      // terminado: se queda un momento y se cierra solo
                ui.postDelayed(() -> { if (page != null && frame >= FRAMES) close(); }, 1600);
                return;
            }
            int idx = idxOf(frame), per = perSheet(), sheet = idx / per, cell = idx % per;
            if (!sheets.containsKey(sheet)) {      // aún no ha llegado esa hoja: se espera (sin saltarse nada), con un tope
                if (waitSince == 0) waitSince = System.currentTimeMillis();
                if (System.currentTimeMillis() - waitSince > 8000) { frame++; waitSince = 0; }
                ui.postDelayed(this, 80);
                return;
            }
            waitSince = 0;
            Bitmap b = sheets.get(sheet);
            if (b != null) {
                int fw = set.getFrameWidth(), fh = set.getFrameHeight();
                int x = (cell % set.getFramesPerPageX()) * fw, y = (cell / set.getFramesPerPageX()) * fh;
                if (x + fw <= b.getWidth() && y + fh <= b.getHeight()) {
                    try { img.setImageBitmap(Bitmap.createBitmap(b, x, y, fw, fh)); } catch (Exception ignored) { }
                    spin.setVisibility(View.GONE);
                }
            }
            double at = dur > 0 ? dur * idx / Math.max(1, set.getTotalCount() - 1) : 0;
            if (dur > 0) { timeV.setVisibility(View.VISIBLE); timeV.setText(MainActivity.fmtTime(at) + " / " + MainActivity.fmtTime(dur)); }
            ViewGroup.LayoutParams lp = bar.getLayoutParams();
            lp.width = Math.round(((View) bar.getParent()).getWidth() * (frame + 1) / (float) FRAMES);
            bar.setLayoutParams(lp);
            frame++;
            ui.postDelayed(this, STEP_MS);
        }
    };

    private static Bitmap fetch(String url) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", Extract.UA);
            try (java.io.InputStream in = c.getInputStream()) { return BitmapFactory.decodeStream(in); }
        } catch (Exception e) { return null; }
    }

    void close() {
        if (page == null) return;
        token++;
        ui.removeCallbacks(tickR);
        final FrameLayout pg = page;
        page = null; img = null; set = null;
        sheets.clear();
        pg.animate().alpha(0f).setDuration(140).withEndAction(() -> root.removeView(pg)).start();
    }
}
