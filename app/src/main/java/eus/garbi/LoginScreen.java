package eus.garbi;

import android.accounts.AccountManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.webkit.CookieManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pantalla de inicio de sesión con Google (la primera vez que se abre la app, y desde Ajustes).
 * Las cuentas de Google del móvil se eligen con el selector de cuentas del propio Android;
 * después se abre la página de Google con esa cuenta ya escrita para confirmar.
 */
final class LoginScreen {
    static final int REQ_PICK = 7302;

    interface Done { void on(); }

    private final MainActivity act;
    private final ViewGroup root;
    private final float d;
    private FrameLayout view;
    private Done done;
    /** Se ha mandado a la página de Google y se espera volver a YouTube con la sesión iniciada. */
    static boolean pending;
    static String pendingEmail = "";

    LoginScreen(MainActivity a, ViewGroup root) {
        this.act = a; this.root = root;
        d = a.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) { return Math.round(v * d); }

    static boolean loggedIn() {
        try {
            String c = CookieManager.getInstance().getCookie("https://m.youtube.com");
            return c != null && (c.contains("SAPISID=") || c.contains("__Secure-3PAPISID=") || c.contains("LOGIN_INFO="));
        } catch (Exception e) { return false; }
    }

    /** La primera vez: se enseña si no hay sesión iniciada. */
    static boolean shouldShowFirstRun() {
        if (App.prefs.getBoolean("loginAsked", false)) return false;
        if (loggedIn()) { App.prefs.edit().putBoolean("loginAsked", true).apply(); return false; }
        return true;
    }

    boolean isOpen() { return view != null; }

    private boolean instant;
    /** Sin animación de entrada: para que ya esté puesta debajo de la intro cuando esta se va. */
    void showNow(Done onDone) { instant = true; show(onDone); instant = false; }

    void show(Done onDone) {
        if (view != null) return;
        done = onDone;
        view = new FrameLayout(act);
        view.setBackgroundColor(Th.c(0xFF0F0F0F));
        view.setElevation(dp(80));
        view.setClickable(true);
        ScrollView sv = new ScrollView(act);
        sv.setFillViewport(true);
        view.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(28), dp(56), dp(28), dp(28));
        sv.addView(col, new ScrollView.LayoutParams(-1, -2));

        // logo + nombre
        LinearLayout brand = new LinearLayout(act);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView lg = new ImageView(act);
        lg.setImageResource(R.drawable.ic_logo);
        brand.addView(lg, new LinearLayout.LayoutParams(dp(48), dp(34)));
        TextView nm = txt("YouTxuf", 28, Th.c(0xFFF1F1F1), true);
        nm.setLetterSpacing(-0.04f);
        nm.setPadding(dp(6), 0, 0, 0);
        brand.addView(nm);
        col.addView(brand);

        boolean in = loggedIn();
        TextView h = txt(in ? I18n.t("Tu cuenta") : I18n.t("Inicia sesión"), 24, Th.c(0xFFF1F1F1), true);
        h.setGravity(Gravity.CENTER);
        h.setPadding(0, dp(36), 0, dp(10));
        col.addView(h);
        TextView sub = txt(in ? I18n.t("Ya has iniciado sesión con una cuenta de Google. Puedes cambiar de cuenta o cerrar la sesión.")
                : I18n.t("Usa tu cuenta de Google para ver tus suscripciones, tu historial, tus listas y tus vídeos que te gustan."), 15, Th.c(0xFFAAAAAA), false);
        sub.setGravity(Gravity.CENTER);
        sub.setSingleLine(false);
        sub.setLineSpacing(0, 1.15f);
        col.addView(sub, new LinearLayout.LayoutParams(-1, -2));

        // tarjeta de cuentas
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cg = new GradientDrawable();
        cg.setCornerRadius(dp(16));
        cg.setColor(Th.c(0xFF212121));
        card.setBackground(cg);
        card.setClipToOutline(true);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.topMargin = dp(32);
        col.addView(card, cl);

        List<String> known = known();
        for (String e : known) card.addView(accountRow(e, null, () -> signIn(e)));
        card.addView(accountRow(null, I18n.t("Elegir una cuenta del móvil"), this::pick));
        card.addView(accountRow(null, I18n.t("Usar otra cuenta"), () -> signIn("")));

        if (in) {
            TextView out = txt(I18n.t("Cerrar sesión"), 15, Th.c(0xFF3EA6FF), true);
            out.setGravity(Gravity.CENTER);
            out.setPadding(dp(16), dp(14), dp(16), dp(14));
            out.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x223EA6FF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
            out.setOnClickListener(v -> signOut());
            LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-2, -2);
            ol.topMargin = dp(20);
            col.addView(out, ol);
        }

        View grow = new View(act);
        col.addView(grow, new LinearLayout.LayoutParams(1, 0, 1f));

        TextView later = txt(in ? I18n.t("Volver") : I18n.t("Ahora no"), 15, Th.c(0xFFF1F1F1), true);
        later.setGravity(Gravity.CENTER);
        GradientDrawable lb = new GradientDrawable();
        lb.setCornerRadius(dp(24));
        lb.setColor(Th.c(0x1AFFFFFF));
        later.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), lb, null));
        later.setOnClickListener(v -> close(true));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, dp(48));
        ll.topMargin = dp(28);
        col.addView(later, ll);
        TextView note = txt(I18n.t("La contraseña se escribe en la página de Google, nunca en esta app."), 12, Th.c(0xFF717171), false);
        note.setSingleLine(false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(12), 0, 0);
        col.addView(note, new LinearLayout.LayoutParams(-1, -2));

        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        view.setAlpha(0f);
        col.setTranslationY(dp(24));
        if (instant) { view.setAlpha(1f); col.setTranslationY(0); return; }
        view.animate().alpha(1f).setDuration(220).start();
        col.animate().translationY(0).setDuration(380).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    }

    private TextView txt(String s, float sp, int color, boolean medium) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private View accountRow(String email, String label, Runnable fn) {
        LinearLayout r = new LinearLayout(act);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(14), dp(16), dp(14));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
        if (email != null) {
            TextView av = txt(email.substring(0, 1).toUpperCase(Locale.ROOT), 18, 0xFFFFFFFF, true);
            av.setGravity(Gravity.CENTER);
            GradientDrawable ag = new GradientDrawable();
            ag.setShape(GradientDrawable.OVAL);
            int[] cols = {0xFFE8453C, 0xFF1A73E8, 0xFF188038, 0xFFF29900, 0xFF9334E6, 0xFF00897B};
            ag.setColor(cols[Math.abs(email.hashCode()) % cols.length]);
            av.setBackground(ag);
            r.addView(av, new LinearLayout.LayoutParams(dp(40), dp(40)));
            LinearLayout tx = new LinearLayout(act);
            tx.setOrientation(LinearLayout.VERTICAL);
            tx.setPadding(dp(14), 0, 0, 0);
            String name = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
            TextView n = txt(name, 15, Th.c(0xFFF1F1F1), true);
            n.setSingleLine(true); n.setEllipsize(TextUtils.TruncateAt.END);
            TextView e = txt(email, 13, Th.c(0xFFAAAAAA), false);
            e.setSingleLine(true); e.setEllipsize(TextUtils.TruncateAt.END);
            tx.addView(n); tx.addView(e);
            r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        } else {
            ImageView ic = new ImageView(act);
            ic.setImageResource(label.equals(I18n.t("Elegir una cuenta del móvil")) ? R.drawable.ic_account : R.drawable.ic_add_account);
            ic.setColorFilter(Th.c(0xFFF1F1F1));
            ic.setPadding(dp(8), dp(8), dp(8), dp(8));
            r.addView(ic, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView t = txt(label, 15, Th.c(0xFFF1F1F1), false);
            t.setPadding(dp(14), 0, 0, 0);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        r.setOnClickListener(v -> fn.run());
        return r;
    }

    /** Selector de cuentas de Google del propio Android (no hace falta ningún permiso). */
    private void pick() {
        try {
            Intent i = AccountManager.newChooseAccountIntent(null, null, new String[]{"com.google"}, null, null, null, null);
            act.startActivityForResult(i, REQ_PICK);
        } catch (Exception e) { signIn(""); }
    }

    void onPicked(Intent data) {
        String email = data == null ? null : data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
        if (email != null && !email.isEmpty()) signIn(email);      // directo a la página de Google, con el correo ya puesto
    }

    private void signIn(String email) {
        pending = true;
        pendingEmail = email == null ? "" : email;
        try {
            String cont = "https://www.youtube.com/signin?action_handle_signin=true&app=m&hl=" + I18n.hl() + "&next=" + URLEncoder.encode("https://m.youtube.com/", "UTF-8");
            String url = "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&hl=" + I18n.hl() + "&continue=" + URLEncoder.encode(cont, "UTF-8");
            if (!pendingEmail.isEmpty()) {
                String e = URLEncoder.encode(pendingEmail, "UTF-8");
                url += "&Email=" + e + "&login_hint=" + e;
            }
            act.coverLoad(url);
        } catch (Exception ignored) { }
        close(false);
    }

    private void signOut() {
        App.prefs.edit().putBoolean("loginAsked", true).apply();
        close(false);
        act.coverLoad("https://m.youtube.com/logout?app=m&hl=" + I18n.hl());
        act.appSnack(I18n.t("Sesión cerrada"));
    }

    /** Volver a YouTube después de la página de Google: si ya hay sesión, se apunta la cuenta. */
    static boolean checkReturn() {
        if (!pending || !loggedIn()) return false;
        pending = false;
        App.prefs.edit().putBoolean("loginAsked", true).apply();
        if (!pendingEmail.isEmpty()) {
            List<String> k = known();
            k.remove(pendingEmail);
            k.add(0, pendingEmail);
            while (k.size() > 5) k.remove(k.size() - 1);
            App.prefs.edit().putString("loginEmails", new JSONArray(k).toString()).apply();
        }
        return true;
    }

    static List<String> known() {
        List<String> out = new ArrayList<>();
        try { JSONArray a = new JSONArray(App.prefs.getString("loginEmails", "[]")); for (int i = 0; i < a.length(); i++) out.add(a.getString(i)); } catch (Exception ignored) { }
        return out;
    }

    boolean onBack() { if (view == null) return false; close(true); return true; }

    void close(boolean skipped) {
        if (view == null) return;
        if (skipped) App.prefs.edit().putBoolean("loginAsked", true).apply();
        if (skipped && !loggedIn()) act.showSearchHome();          // «Ahora no» lleva siempre a la portada del buscador
        final FrameLayout v = view;
        view = null;
        v.animate().alpha(0f).setDuration(200).withEndAction(() -> root.removeView(v)).start();
        Done d0 = done;
        done = null;
        if (d0 != null) d0.on();
    }
}
