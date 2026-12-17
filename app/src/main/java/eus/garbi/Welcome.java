package eus.garbi;

import android.annotation.SuppressLint;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Bienvenida: la primera vez que se abre la app, todo lo que hay que conceder o configurar va seguido y en orden:
 *   presentación → enlaces de YouTube (el asistente) → permiso de avisos → listo (y debajo queda el inicio de sesión).
 * El diseño («Ilustraciones»: una escena animada por paso y una hoja con el texto y el botón) es una página propia,
 * assets/welcome/index.html; aquí se decide qué pasos hay y se hace lo que la página pide.
 */
final class Welcome {
    private final MainActivity act;
    private final ViewGroup root;
    private FrameLayout view;
    private WebView web;
    private boolean ready;

    Welcome(MainActivity a, ViewGroup r) { act = a; root = r; }

    boolean isOpen() { return view != null; }

    private void js(String code) { if (web != null && ready) web.evaluateJavascript(code, null); }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    /** instant: sin fundido de entrada (se coloca debajo de la intro mientras esta aún se ve). */
    void show(boolean instant) {
        if (view != null) return;
        ready = false;
        wasOk = act.linkState() == MainActivity.LINKS_OK;
        float d = act.getResources().getDisplayMetrics().density;
        view = new FrameLayout(act);
        view.setBackgroundColor(Th.light ? 0xFFFFFFFF : 0xFF0F0F0F);
        view.setClickable(true);
        view.setElevation(110 * d);          // por encima del inicio de sesión y por debajo de la intro; el asistente de enlaces se abre encima
        web = new WebView(act);
        web.setBackgroundColor(Th.light ? 0xFFFFFFFF : 0xFF0F0F0F);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(true);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setLongClickable(false);
        web.setOnLongClickListener(v -> true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void ready() { act.runOnUiThread(Welcome.this::init); }
            @JavascriptInterface public void next() { }
            @JavascriptInterface public void links() { act.runOnUiThread(() -> { if (view != null) act.openLinkWizard(Welcome.this::afterLinks); }); }
            @JavascriptInterface public void notif() { act.runOnUiThread(() -> { if (view != null) act.requestNotifPermission(); }); }
            @JavascriptInterface public void finish() { act.runOnUiThread(Welcome.this::finish); }
        }, "WelcomeBridge");
        view.addView(web, new FrameLayout.LayoutParams(-1, -1));
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        if (!instant) { view.setAlpha(0f); view.animate().alpha(1f).setDuration(200).start(); }
        web.loadUrl("file:///android_asset/welcome/index.html" + (Th.light ? "?light=1" : ""));
    }

    /** La página está cargada: se le dice qué pasos hay (los que ya no hacen falta no salen; el de enlaces sale siempre). */
    private void init() {
        if (view == null) return;
        ready = true;
        try {
            JSONArray pages = new JSONArray().put("intro").put("links");
            if (act.needsNotifPermission()) pages.put("notif");
            pages.put("done");
            JSONObject cfg = new JSONObject().put("pages", pages).put("linksOk", act.linkState() == MainActivity.LINKS_OK).put("anon", !LoginScreen.loggedIn());
            JSONObject tr = new JSONObject();
            for (String k : new String[]{"ANUNCIO", "PATROCINIO", "Sin anuncios", "Segundo plano", "¡Mira este vídeo!", "Nuevo vídeo de tu canal favorito", "Descarga completada", "BIENVENIDO", "Esto es YouTxuf", "YouTube sin anuncios, a tu manera.", "Lo dejamos listo en un paso.", "Lo dejamos listo en {n} pasos.", "Empezar", "PASO {i} DE {n}", "HECHO", "Los vídeos que te manden por WhatsApp, Telegram o el navegador ya se abren aquí.", "Repasar", "Que los vídeos que te manden por WhatsApp o Telegram se abran aquí y no en la app de YouTube.", "Configurar", "Avisos", "Controles con la pantalla apagada, el progreso de las descargas y los vídeos nuevos de tus canales.", "Permitir", "¡Todo listo!", "Solo queda iniciar sesión para tener tus suscripciones (o entrar sin cuenta).", "Ya puedes ver YouTube a tu manera.", "Entrar", "Elige tu idioma", "Podrás cambiarlo cuando quieras en Configuración.", "Descargas", "Enlaces de YouTube", "Continuar", "Ahora no"}) { String v = I18n.t(k); if (!v.equals(k)) tr.put(k, v); }
            cfg.put("tr", tr);
            js("W.init(" + cfg + ")");
        } catch (Exception e) { DebugPanel.log("bienvenida: " + e); finish(); }
    }

    /** Al cerrarse el asistente de enlaces: si ha quedado hecho se pasa al paso siguiente; si no, se queda en este. */
    private void afterLinks() {
        boolean ok = act.linkState() == MainActivity.LINKS_OK;
        js("W.links(" + ok + "," + (ok && !wasOk) + ")");
        wasOk = ok;
    }
    private boolean wasOk;

    /** Android ha contestado al permiso de avisos. */
    void onNotifAnswered() { js("W.next()"); }

    /** Atrás: paso anterior; en el primero, se cierra la bienvenida. */
    boolean back() {
        if (view == null) return false;
        if (ready) js("W.back()"); else finish();
        return true;
    }

    private void finish() {
        if (view == null) return;
        App.prefs.edit().putBoolean("welcome2Done", true).apply();
        final View v = view; final WebView w = web;
        view = null; web = null; ready = false;
        v.animate().alpha(0f).setDuration(220).withEndAction(() -> { root.removeView(v); try { w.destroy(); } catch (Exception ignored) { } }).start();
    }
}
