package eus.garbi;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** Botón flotante + ventana verde de diagnóstico; los dos se pueden arrastrar. */
final class DebugPanel {
    private static final ArrayDeque<String> lines = new ArrayDeque<>();
    private static DebugPanel inst;
    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT);

    private final Context ctx;
    private final FrameLayout root;
    private final float d;
    private final TextView fab;
    private LinearLayout win;
    private TextView text;
    private ScrollView scroll;

    static void log(String s) {
        if (s == null) return;
        String l = fmt.format(new Date()) + "  " + s;
        synchronized (lines) {
            lines.addLast(l);
            while (lines.size() > 400) lines.removeFirst();
        }
        ui.post(() -> { if (inst != null) inst.refresh(); });
    }

    static boolean on() {
        // el botón queda quitado (una sola vez se apaga a quien lo tuviera); se puede volver a poner en Configuración
        if (!App.prefs.getBoolean("dbgOff1", false)) App.prefs.edit().putBoolean("dbgBtn", false).putBoolean("dbgOff1", true).apply();
        return App.prefs.getBoolean("dbgBtn", false);
    }

    DebugPanel(Context c, FrameLayout root) {
        this.ctx = c; this.root = root;
        d = c.getResources().getDisplayMetrics().density;
        inst = this;
        fab = new TextView(c);
        fab.setText("DBG");
        fab.setTextSize(11);
        fab.setTypeface(Typeface.DEFAULT_BOLD);
        fab.setTextColor(0xFF00140A);
        fab.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xE600E676);
        g.setStroke(dp(1.5f), 0xFF003D1F);
        fab.setBackground(g);
        fab.setElevation(dp(200));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP | Gravity.START);
        root.addView(fab, lp);
        fab.setX(App.prefs.getFloat("dbgX", c.getResources().getDisplayMetrics().widthPixels - dp(60)));
        fab.setY(App.prefs.getFloat("dbgY", c.getResources().getDisplayMetrics().heightPixels * 0.55f));
        drag(fab, fab, () -> App.prefs.edit().putFloat("dbgX", fab.getX()).putFloat("dbgY", fab.getY()).apply(), this::toggle);
        fab.setVisibility(on() ? View.VISIBLE : View.GONE);
    }

    void setButtonVisible(boolean v) {
        App.prefs.edit().putBoolean("dbgBtn", v).apply();
        fab.setVisibility(v ? View.VISIBLE : View.GONE);
        if (!v && win != null) toggle();
    }

    private int dp(float v) { return Math.round(v * d); }

    /** Arrastrar «handle» mueve «target»; un toque sin mover llama a «tap». */
    private void drag(View handle, View target, Runnable moved, Runnable tap) {
        final float[] st = new float[4];
        final boolean[] mv = {false};
        handle.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    st[0] = e.getRawX(); st[1] = e.getRawY(); st[2] = target.getX(); st[3] = target.getY(); mv[0] = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - st[0], dy = e.getRawY() - st[1];
                    if (Math.abs(dx) + Math.abs(dy) > dp(6)) mv[0] = true;
                    if (mv[0]) {
                        float nx = Math.max(0, Math.min(root.getWidth() - target.getWidth(), st[2] + dx));
                        float ny = Math.max(0, Math.min(root.getHeight() - dp(40), st[3] + dy));
                        target.setX(nx); target.setY(ny);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (mv[0]) { if (moved != null) moved.run(); } else if (tap != null) tap.run();
                    return true;
            }
            return true;
        });
    }

    private void toggle() {
        if (win != null) {
            App.prefs.edit().putFloat("dbgWX", win.getX()).putFloat("dbgWY", win.getY()).apply();
            root.removeView(win); win = null; text = null; return;
        }
        win = new LinearLayout(ctx);
        win.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(0xE6003D1F);
        bg.setStroke(dp(1.5f), 0xFF00E676);
        win.setBackground(bg);
        win.setElevation(dp(199));
        win.setClipToOutline(true);
        LinearLayout bar = new LinearLayout(ctx);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xFF00C853);
        bar.setPadding(dp(10), 0, dp(4), 0);
        TextView t = new TextView(ctx);
        t.setText("≡ Diagnóstico (arrastra aquí)");
        t.setTextColor(0xFF00140A);
        t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        bar.addView(btn("Copiar", () -> {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("diag", all()));
        }));
        bar.addView(btn("Borrar", () -> { synchronized (lines) { lines.clear(); } refresh(); }));
        bar.addView(btn("✕", this::toggle));
        win.addView(bar, new LinearLayout.LayoutParams(-1, dp(36)));
        scroll = new ScrollView(ctx);
        text = new TextView(ctx);
        text.setTextColor(0xFFB9F6CA);
        text.setTextSize(10);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextIsSelectable(true);
        text.setPadding(dp(8), dp(6), dp(8), dp(6));
        scroll.addView(text);
        win.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        // asa de abajo a la derecha para cambiar el tamaño
        TextView rs = new TextView(ctx);
        rs.setText("⇲");
        rs.setTextColor(0xFF00E676);
        rs.setTextSize(16);
        rs.setGravity(Gravity.END);
        rs.setPadding(0, 0, dp(8), dp(2));
        win.addView(rs, new LinearLayout.LayoutParams(-1, dp(24)));
        int w = Math.round(App.prefs.getFloat("dbgWW", root.getWidth() * 0.92f));
        int h = Math.round(App.prefs.getFloat("dbgWH", root.getHeight() * 0.42f));
        root.addView(win, new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.START));
        win.setX(App.prefs.getFloat("dbgWX", root.getWidth() * 0.04f));
        win.setY(App.prefs.getFloat("dbgWY", root.getHeight() * 0.12f));
        drag(bar, win, () -> App.prefs.edit().putFloat("dbgWX", win.getX()).putFloat("dbgWY", win.getY()).apply(), null);
        final float[] st = new float[4];
        rs.setOnTouchListener((v, e) -> {
            ViewGroup.LayoutParams p = win.getLayoutParams();
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { st[0] = e.getRawX(); st[1] = e.getRawY(); st[2] = p.width; st[3] = p.height; }
            else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                p.width = (int) Math.max(dp(160), st[2] + e.getRawX() - st[0]);
                p.height = (int) Math.max(dp(120), st[3] + e.getRawY() - st[1]);
                win.setLayoutParams(p);
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP)
                App.prefs.edit().putFloat("dbgWW", p.width).putFloat("dbgWH", p.height).apply();
            return true;
        });
        refresh();
    }

    private TextView btn(String s, Runnable r) {
        TextView b = new TextView(ctx);
        b.setText(s);
        b.setTextColor(0xFF00140A);
        b.setTextSize(12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private static String all() {
        StringBuilder sb = new StringBuilder();
        synchronized (lines) { for (String l : lines) sb.append(l).append('\n'); }
        return sb.toString();
    }

    private void refresh() {
        if (text == null) return;
        boolean atEnd = scroll.getScrollY() + scroll.getHeight() >= text.getHeight() - dp(30);
        text.setText(all());
        if (atEnd) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }
}
