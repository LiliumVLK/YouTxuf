package eus.garbi;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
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

/**
 * Asistente «para tontos»: que los enlaces de YouTube de otras apps se abran en YouTxuf.
 * Un solo botón que va llevando de una pantalla de ajustes de Android a la siguiente:
 *   1) apagar «Abrir enlaces compatibles» en la app oficial de YouTube (no hace falta desactivarla)
 *   2) encender ese mismo interruptor en YouTxuf y añadirle los enlaces.
 * Android no deja hacer ninguna de las dos cosas sin que la persona lo toque; el asistente dice qué y comprueba que quede hecho.
 */
final class LinkWizard {
    private final MainActivity act;
    private final ViewGroup root;
    private final float d;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private FrameLayout view;
    private TextView kick, title, sub, btn, alt, later;
    private android.webkit.WebView demo;
    private ScrollView stepsScroll;
    private boolean demoReady;
    private String demoKey = "";
    private LinearLayout steps;
    private boolean closing, wasOk;      // wasOk: ya estaba todo bien al abrirlo (se abre para repasar: no se cierra solo)
    Runnable onClose;       // (la bienvenida) qué hacer al cerrarse el asistente

    LinkWizard(MainActivity a, ViewGroup r) { act = a; root = r; d = a.getResources().getDisplayMetrics().density; }

    private int dp(float v) { return Math.round(v * d); }
    boolean isOpen() { return view != null; }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    @android.annotation.SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    void show() {
        if (view != null) { update(); return; }
        tried1 = false; tried2 = false; closing = false; demoReady = false; demoKey = "";
        wasOk = act.linkState() == MainActivity.LINKS_OK;
        view = new FrameLayout(act);
        view.setBackgroundColor(Th.c(0xFF0F0F0F));
        view.setClickable(true);
        view.setElevation(dp(140));       // por encima de todo, también de la pantalla de inicio de sesión
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(24), dp(46), dp(24), dp(18));
        view.addView(col, new FrameLayout.LayoutParams(-1, -1));

        kick = text("", 12, Th.light ? 0xFFE00000 : 0xFFFF4B4B, true);
        kick.setLetterSpacing(.16f);
        col.addView(kick, new LinearLayout.LayoutParams(-1, -2));
        title = text("", 22, Th.c(0xFFF1F1F1), true);
        title.setPadding(0, dp(4), 0, 0);
        col.addView(title, new LinearLayout.LayoutParams(-1, -2));
        sub = text("", 14, Th.c(0xFFAAAAAA), false);
        sub.setPadding(0, dp(5), 0, dp(10)); sub.setLineSpacing(dp(2), 1f);
        col.addView(sub, new LinearLayout.LayoutParams(-1, -2));

        // en medio: la guía animada del paso que toca (un mini móvil que enseña qué tocar) o, cuando ya está todo, la lista de pasos
        FrameLayout mid = new FrameLayout(act);
        demo = new android.webkit.WebView(act);
        demo.setBackgroundColor(0);
        demo.getSettings().setJavaScriptEnabled(true);
        demo.getSettings().setAllowFileAccess(true);
        demo.setOverScrollMode(View.OVER_SCROLL_NEVER);
        demo.setVerticalScrollBarEnabled(false);
        demo.setOnLongClickListener(v -> true);
        demo.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface public void ready() { act.runOnUiThread(() -> { demoReady = true; update(); }); }
        }, "GuideBridge");
        mid.addView(demo, new FrameLayout.LayoutParams(-1, -1));
        stepsScroll = new ScrollView(act);
        steps = new LinearLayout(act);
        steps.setOrientation(LinearLayout.VERTICAL);
        steps.setPadding(0, dp(10), 0, 0);
        stepsScroll.addView(steps, new ScrollView.LayoutParams(-1, -2));
        mid.addView(stepsScroll, new FrameLayout.LayoutParams(-1, -1));
        col.addView(mid, new LinearLayout.LayoutParams(-1, 0, 1f));

        btn = text("", 15, 0xFFFFFFFF, true);
        btn.setGravity(Gravity.CENTER); btn.setAllCaps(true); btn.setLetterSpacing(.02f);
        GradientDrawable bg = new GradientDrawable(); bg.setCornerRadius(dp(27)); bg.setColor(0xFFFF0000);
        GradientDrawable mk = new GradientDrawable(); mk.setCornerRadius(dp(27)); mk.setColor(0xFFFFFFFF);
        btn.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), bg, mk));
        btn.setOnClickListener(v -> main());
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(54)); bl.topMargin = dp(8);
        col.addView(btn, bl);
        alt = text("", 14, Th.c(0xFF3EA6FF), false);
        alt.setGravity(Gravity.CENTER); alt.setPadding(dp(12), dp(12), dp(12), dp(4));
        col.addView(alt, new LinearLayout.LayoutParams(-1, -2));
        later = text(I18n.t("Ahora no"), 14, Th.c(0xFFAAAAAA), false);
        later.setGravity(Gravity.CENTER); later.setPadding(dp(12), dp(10), dp(12), dp(8));
        later.setOnClickListener(v -> close());
        col.addView(later, new LinearLayout.LayoutParams(-1, -2));

        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        view.setAlpha(0f); view.animate().alpha(1f).setDuration(220).start();
        demo.loadUrl("file:///android_asset/guide/index.html" + (Th.light ? "?light=1" : ""));
        update();
    }

    /** Enseña en el mini móvil el paso n (1: ajustes de YouTube; 2: ajustes de YouTxuf), o la lista de pasos si n es 0. */
    private void showDemo(int n) {
        demo.setVisibility(n > 0 ? View.VISIBLE : View.INVISIBLE);
        stepsScroll.setVisibility(n > 0 ? View.GONE : View.VISIBLE);
        if (n <= 0 || !demoReady) return;
        String key = n + "," + (n == 2 && act.linkSwitchOff());
        if (key.equals(demoKey)) return;
        demoKey = key;
        demo.evaluateJavascript("G.set(" + key + ")", null);
    }

    void close() {
        if (view == null) return;
        final View v = view; view = null;
        final android.webkit.WebView w = demo; demo = null; demoReady = false;
        ui.removeCallbacksAndMessages(null);
        v.animate().alpha(0f).setDuration(180).withEndAction(() -> { root.removeView(v); try { if (w != null) w.destroy(); } catch (Exception ignored) { } }).start();
        if (onClose != null) { Runnable r = onClose; onClose = null; r.run(); }
    }

    private boolean a12() { return android.os.Build.VERSION.SDK_INT >= 31; }
    /** Paso 1 hecho: la app oficial ya no se queda los enlaces (o no está). No hace falta desactivarla. */
    private boolean s1done() { return !act.officialYoutubeActive() || !act.officialTakesLinks(); }
    /** Paso 2 hecho: YouTxuf tiene añadidas las direcciones. */
    private boolean s2done() { return a12() ? act.missingLinkHosts().isEmpty() : act.linkState() == MainActivity.LINKS_OK; }
    private boolean allOk() { return act.linkState() == MainActivity.LINKS_OK; }

    private void step(int n, boolean done, boolean current, String t, String s) {
        LinearLayout r = new LinearLayout(act);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(16));
        g.setColor(Th.c(current ? 0xFF272727 : 0xFF1A1A1A));
        if (current) g.setStroke(dp(1.5f), 0xFFFF0000);
        r.setBackground(g);
        TextView num = text(done ? "✓" : String.valueOf(n), 16, 0xFFFFFFFF, true);
        num.setGravity(Gravity.CENTER);
        GradientDrawable c = new GradientDrawable(); c.setShape(GradientDrawable.OVAL); c.setColor(done ? 0xFF2BA640 : current ? 0xFFFF0000 : 0xFF606060);
        num.setBackground(c);
        r.addView(num, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout tx = new LinearLayout(act);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(14), 0, 0, 0);
        tx.addView(text(t, 16, Th.c(done ? 0xFFAAAAAA : 0xFFF1F1F1), true));
        if (s != null) { TextView st = text(s, 14, Th.c(done ? 0xFFAAAAAA : 0xFFD0D0D0), false); st.setPadding(0, dp(4), 0, 0); st.setLineSpacing(dp(3), 1f); tx.addView(st); }
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10);
        steps.addView(r, lp);
    }

    /** Pinta el estado de ahora mismo (se llama también cada vez que se vuelve a la app). */
    void update() {
        if (view == null || closing) return;
        boolean has1 = act.officialYoutubeActive(), d1 = s1done(), d2 = s2done(), ok = allOk();
        steps.removeAllViews();
        int n = 1;
        if (has1) step(n++, d1, !d1, I18n.t("Quitarle los enlaces a YouTube"),
                d1 ? I18n.t("Hecho") : a12() ? I18n.t("Se abre la pantalla «Abrir de forma predeterminada» de YouTube.\n① Apaga el interruptor «Abrir enlaces compatibles».\n② Vuelve atrás.")
                        : I18n.t("Se abre la ficha de YouTube.\n① Entra en «Abrir de forma predeterminada».\n② Pulsa «Borrar valores predeterminados».\n③ Vuelve atrás."));
        step(n, d2, d1 && !d2, I18n.t("Dárselos a YouTxuf"),
                d2 ? I18n.t("Hecho") : a12() ? I18n.t("Se abre la misma pantalla, pero de YouTxuf.\n① Enciende «Abrir enlaces compatibles».\n② Pulsa «Añadir enlace».\n③ Marca TODAS las casillas.\n④ Pulsa «Añadir» y vuelve atrás.")
                        : I18n.t("Toca un enlace de YouTube en cualquier app, elige YouTxuf y pulsa «Siempre»."));
        alt.setVisibility(View.GONE); alt.setOnClickListener(null);
        later.setVisibility(View.VISIBLE);
        later.setText(I18n.t("Ahora no")); later.setOnClickListener(v -> close());
        if (ok) {
            showDemo(0);
            kick.setText("HECHO");
            title.setText(I18n.t("¡Listo!"));
            sub.setText(I18n.t("Los enlaces de YouTube que toques en otras apps se abrirán en YouTxuf."));
            btn.setText(I18n.t("Entendido"));
            later.setVisibility(View.GONE);
            if (wasOk) {            // abierto para repasar: se quedan los pasos a la vista y se puede volver a entrar en los ajustes
                sub.setText(I18n.t("Ya está hecho: los enlaces de YouTube se abren en YouTxuf. Si quieres repasarlo, estos son los dos sitios."));
                if (has1 || act.officialInstalled()) { alt.setText(I18n.t("Abrir los ajustes de enlaces de YouTube")); alt.setVisibility(View.VISIBLE); alt.setOnClickListener(v -> act.openOfficialYtSettings()); }
                later.setText(I18n.t("Abrir los ajustes de enlaces de YouTxuf")); later.setVisibility(View.VISIBLE); later.setOnClickListener(v -> act.openLinkSettings());
                return;
            }
            closing = true;
            ui.postDelayed(this::close, 2600);
            return;
        }
        int total = has1 ? 2 : 1;
        if (!d1) {
            showDemo(a12() ? 1 : 0);
            kick.setText(I18n.t("PASO 1 DE ") + total);
            title.setText(I18n.t("Quitarle los enlaces a YouTube"));
            sub.setText(tried1 ? I18n.t("El interruptor «Abrir enlaces compatibles» de YouTube sigue encendido. Apágalo y vuelve atrás.")
                    : I18n.t("Mira cómo se hace y luego hazlo igual. No hace falta desinstalar ni desactivar YouTube."));
            btn.setText(tried1 ? I18n.t("Abrir otra vez los ajustes de YouTube") : I18n.t("Abrir los ajustes de YouTube"));
        } else if (!d2) {
            showDemo(a12() ? 2 : 0);
            kick.setText("PASO " + total + " DE " + total);
            title.setText(I18n.t("Dárselos a YouTxuf"));
            sub.setText(has1 ? I18n.t("Paso 1 hecho. Mira cómo se hace el último y hazlo igual.") : I18n.t("Mira cómo se hace y luego hazlo igual. Solo hay que hacerlo una vez."));
            btn.setText(tried2 ? I18n.t("Abrir otra vez los ajustes de YouTxuf") : I18n.t("Abrir los ajustes de YouTxuf"));
            if (tried2) {
                java.util.List<String> miss = act.missingLinkHosts();
                sub.setText(act.linkSwitchOff() ? I18n.t("Falta encender «Abrir enlaces compatibles» en YouTxuf y añadir los enlaces.")
                        : I18n.t("Faltan por marcar en «Añadir enlace»: ") + android.text.TextUtils.join(", ", miss));
            }
        } else {                     // los dos pasos hechos y aun así no se abren aquí
            showDemo(0);
            kick.setText("CASI");
            title.setText(I18n.t("Enlaces de YouTube"));
            sub.setText(I18n.t("Los dos pasos están hechos, pero ahora mismo los enlaces se abren en «") + act.appLabel(act.linkHandler(MainActivity.LINK_TESTS[0][1])) + I18n.t("». Mira en Configuración › Enlaces de YouTube quién abre cada uno."));
            btn.setText(I18n.t("Cerrar"));
        }
    }

    private boolean tried1, tried2;

    private void main() {
        if (view == null) return;
        if (allOk()) { close(); return; }
        if (!s1done()) {
            tried1 = true;
            android.widget.Toast.makeText(act, a12() ? I18n.t("Apaga «Abrir enlaces compatibles» y vuelve atrás") : I18n.t("«Abrir de forma predeterminada» › «Borrar valores predeterminados»"), android.widget.Toast.LENGTH_LONG).show();
            act.openOfficialYtSettings();
        } else if (!s2done()) {
            tried2 = true;
            android.widget.Toast.makeText(act, I18n.t("Enciende el interruptor › «Añadir enlace» › marca todas › «Añadir»"), android.widget.Toast.LENGTH_LONG).show();
            act.openLinkSettings();
        } else close();
    }

    /** Al volver a la app desde los ajustes de Android: se repinta con lo que haya cambiado. */
    void onResume() { if (view != null) update(); }
}
