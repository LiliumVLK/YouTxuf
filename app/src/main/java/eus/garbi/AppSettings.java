package eus.garbi;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Ajustes de la app, en una página propia al estilo de YouTube. */
final class AppSettings {
    private final MainActivity act;
    private final ViewGroup root;
    private final float d;
    private FrameLayout choice;
    private LinearLayout list;

    AppSettings(MainActivity a, ViewGroup root) {
        this.act = a; this.root = root;
        d = a.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) { return Math.round(v * d); }

    private int statusBar() {
        int id = act.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? act.getResources().getDimensionPixelSize(id) : dp(24);
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private RippleDrawable ripple() {
        return new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF)));
    }

    boolean isOpen() { return !stack.isEmpty(); }

    boolean onBack() {
        if (choice != null) { closeChoice(); return true; }
        if (!stack.isEmpty()) { close(); return true; }
        return false;
    }

    /** Una página de ajustes (la principal o una de dentro). */
    private static final class Pg { FrameLayout frame; LinearLayout list; Runnable build; }
    private final java.util.ArrayList<Pg> stack = new java.util.ArrayList<>();

    void open() { if (stack.isEmpty()) push("Configuración", this::buildMain); }

    void openNotif() { open(); push("Notificaciones", this::buildNotif); }

    private void push(String titleText, Runnable builder) {
        Pg pg = new Pg();
        pg.frame = new FrameLayout(act);
        pg.frame.setBackgroundColor(Th.c(0xFF0F0F0F));
        pg.frame.setClickable(true);
        pg.frame.setElevation(dp(34 + stack.size()));
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        pg.frame.addView(col, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout bar = new LinearLayout(act);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), dp(4) + statusBar(), dp(8), dp(4));
        ImageView back = new ImageView(act);
        back.setImageResource(R.drawable.ic_back);
        back.setColorFilter(Th.c(0xFFF1F1F1));
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable m = new GradientDrawable();
        m.setShape(GradientDrawable.OVAL); m.setColor(Th.c(0xFFFFFFFF));
        back.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), null, m));
        back.setOnClickListener(v -> close());
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = text(titleText, 20, Th.c(0xFFF1F1F1), true);
        title.setPadding(dp(8), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(bar);
        ScrollView sv = new ScrollView(act);
        pg.list = new LinearLayout(act);
        pg.list.setOrientation(LinearLayout.VERTICAL);
        pg.list.setPadding(0, 0, 0, dp(60));
        sv.addView(pg.list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        pg.build = builder;
        stack.add(pg);
        build();
        root.addView(pg.frame, new FrameLayout.LayoutParams(-1, -1));
        pg.frame.setTranslationX(root.getWidth() > 0 ? root.getWidth() : dp(400));
        pg.frame.animate().translationX(0).setDuration(260).setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    }

    void close() {
        if (stack.isEmpty()) return;
        Pg pg = stack.remove(stack.size() - 1);
        final FrameLayout p = pg.frame;
        p.animate().translationX(p.getWidth()).setDuration(220).withEndAction(() -> root.removeView(p)).start();
        if (!stack.isEmpty()) build();
    }

    /** Cierra todas las páginas de ajustes. */
    void closeAll() { while (!stack.isEmpty()) close(); }

    /** Cambio de tema con los ajustes abiertos: se vuelven a montar (Configuración › General) con los colores nuevos. */
    void rethemeAtGeneral() {
        for (Pg pg : stack) root.removeView(pg.frame);
        stack.clear();
        push("Configuración", this::buildMain);
        push("General", this::buildGeneral);
    }

    /** Vuelve a pintar la página abierta (p. ej. tras cambiar la animación de entrada). */
    void refresh() { build(); }

    /** Abre directamente la página de los enlaces. */
    void openLinks() { open(); if (stack.isEmpty() || stack.get(stack.size() - 1).build != linksBuilder) push("Enlaces de YouTube", linksBuilder); }

    /** Al volver de los ajustes de Android: si hay ajustes abiertos se repintan, para que el estado sea el de ahora. */
    void linksChanged() { if (!stack.isEmpty()) build(); }

    private final Runnable linksBuilder = this::buildLinks;

    private void note(String t) {
        TextView n = text(t, 14, Th.c(0xFFAAAAAA), false);
        n.setSingleLine(false); n.setMaxLines(12); n.setLineSpacing(dp(2), 1f);
        n.setPadding(dp(20), dp(6), dp(20), dp(8));
        list.addView(n);
    }

    /** «Enlaces de YouTube»: quién los abre ahora mismo y, si no es esta app, los pasos exactos para arreglarlo. */
    private void buildLinks() {
        int st = act.linkState();
        java.util.List<String> miss = act.missingLinkHosts();
        boolean a12 = android.os.Build.VERSION.SDK_INT >= 31, official = act.officialYoutubeActive();
        head(st == MainActivity.LINKS_OK ? "Todo correcto" : "Falta algo");
        note(st == MainActivity.LINKS_OK ? "Los enlaces de YouTube que toques en otras apps (WhatsApp, Telegram, el navegador…) se abren en YouTxuf."
                : st == MainActivity.LINKS_OFFICIAL ? "Ahora mismo los enlaces se abren en la app oficial de YouTube. Android le da preferencia porque es la app «verificada» de Google, así que primero hay que quitárselos a ella (paso 1) y después dárselos a YouTxuf (paso 2). En ese orden: si no, Android no deja añadirlos."
                : st == MainActivity.LINKS_ASK ? "Android pregunta con qué app abrir los enlaces. La próxima vez que toques uno, elige YouTxuf y pulsa «Siempre»."
                : st == MainActivity.LINKS_OTHER ? "Hay otra app (o el navegador) abriendo parte de los enlaces. Mira abajo cuál es y sigue los pasos."
                : "Android no deja que una app se quede con los enlaces por su cuenta: hay que activarlo a mano una vez. El asistente te guía.");
        row(R.drawable.ic_logo, st != MainActivity.LINKS_OK ? "Arreglarlo con el asistente" : "Ver el asistente", "Dos pasos guiados, con comprobación", act::openLinkWizard);
        head("Quién abre ahora cada enlace");
        for (String[] t : MainActivity.LINK_TESTS) {
            String h = act.linkHandler(t[1]);
            boolean ok = h != null && h.equals(act.getPackageName());
            LinearLayout r = base(ok ? R.drawable.ic_check : R.drawable.ic_close, t[0], "Se abre en: " + act.appLabel(h));
            ((ImageView) r.getChildAt(0)).setColorFilter(ok ? 0xFF2BA640 : 0xFFE53935);
            r.setBackground(null); r.setMinimumHeight(dp(52)); r.setPadding(dp(20), dp(6), dp(16), dp(6));
            list.addView(r);
        }
        head("Pasos");
        int n = 1;
        if (official) {
            boolean done = !act.officialTakesLinks();
            row(done ? R.drawable.ic_check : R.drawable.ic_open, n++ + ". Quitárselos a la app oficial de YouTube",
                    done ? "Hecho (si vuelve a quedárselos, repítelo aquí)" : (a12 ? "Toca aquí y apaga «Abrir enlaces compatibles»" : "Toca aquí › «Abrir de forma predeterminada» › «Borrar valores predeterminados»"),
                    act::openOfficialYtSettings);
        }
        if (a12) {
            boolean done = miss.isEmpty();
            row(done ? R.drawable.ic_check : R.drawable.ic_open, n++ + ". Dárselos a YouTxuf", done ? "Hecho: están añadidas todas las direcciones"
                    : act.linkSwitchOff() ? "Toca aquí, enciende «Abrir enlaces compatibles», pulsa «Añadir enlace» y marca todas las casillas"
                    : "Toca aquí, pulsa «Añadir enlace» y marca estas: " + android.text.TextUtils.join(", ", miss), act::openLinkSettings);
        } else {
            row(st == MainActivity.LINKS_OK ? R.drawable.ic_check : R.drawable.ic_open, n++ + ". Elegir YouTxuf",
                    st == MainActivity.LINKS_OK ? "Hecho" : "Toca un enlace de YouTube en cualquier app, elige YouTxuf y pulsa «Siempre»", act::openLinkSettings);
        }
        if (official)
            row(R.drawable.ic_info, "Opcional: si aun así se le escapa alguno", "Algunas apps llaman directamente a la app oficial, sin preguntar a Android. Solo lo evita desactivarla: toca aquí › «Desactivar»", act::openOfficialYtInfo);
        head("Qué no se puede cambiar");
        note("• Los vídeos que una app reproduce dentro de sí misma (los incrustados en una web o en un chat) no son enlaces: se quedan ahí.\n• Si el enlace se toca dentro del navegador, es el navegador quien decide; normalmente ofrece abrirlo en la app.\n• Siempre funciona el camino manual: «Compartir» › YouTxuf, o copiar el enlace y abrir YouTxuf.");
    }

    private void build() {
        if (stack.isEmpty()) return;
        Pg pg = stack.get(stack.size() - 1);
        list = pg.list;
        list.removeAllViews();
        pg.build.run();
    }

    // ------------------------------------------------------------------ Configuración (como en la app oficial)
    private void buildMain() {
        head("Cuenta");
        row(R.drawable.ic_gear, "General", null, () -> push("General", this::buildGeneral));
        final boolean in = LoginScreen.loggedIn();      // sin sesión: nada que dependa de una cuenta
        if (in) row(R.drawable.ic_account, "Cambiar o gestionar cuenta", null, this::accounts);
        else row(R.drawable.ic_account, "Iniciar sesión", null, act::openLogin);
        if (in) row(R.drawable.ic_family, "Centro Familiar", null, () -> act.openInChrome("https://families.google.com/families"));
        row(R.drawable.ic_translate, "Idiomas", null, () -> push("Idiomas", this::buildLang));
        row(R.drawable.ic_timer, "Gestión del tiempo", null, () -> push("Gestión del tiempo", this::buildTime));
        if (in) row(R.drawable.ic_bell, "Notificaciones", null, () -> push("Notificaciones", this::buildNotif));
        if (in) row(R.drawable.ic_tag, "Compras y suscripciones", null, () -> { closeAll(); act.loadInBrowse("https://m.youtube.com/paid_memberships"); });
        if (in) row(R.drawable.ic_card, "Facturación y pagos", null, () -> act.openInChrome("https://payments.google.com/"));
        if (in) row(R.drawable.ic_history, "Gestionar todo el historial", null, () -> { closeAll(); act.loadInBrowse("https://m.youtube.com/feed/history"); });
        if (in) row(R.drawable.ic_account, "Tus datos en YouTxuf", null, () -> act.openInChrome("https://myaccount.google.com/yourdata/youtube"));
        row(R.drawable.ic_shield, "Privacidad", null, () -> push("Privacidad", this::buildPrivacy));
        row(R.drawable.ic_download, "Descargas", null, act::openDownloads);
        head("Preferencias de vídeo y audio");
        row(R.drawable.ic_quality, "Calidad", null, () -> push("Calidad", this::buildQuality));
        row(R.drawable.ic_play, "Reproducción", null, () -> push("Reproducción", this::buildPlayback));
        row(R.drawable.ic_cc, "Subtítulos", null, () -> {
            try { act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_CAPTIONING_SETTINGS)); } catch (Exception e) { act.appSnack("Este móvil no lo permite"); }
        });
        row(R.drawable.ic_tune, "Ahorro de datos", null, () -> push("Ahorro de datos", this::buildData));
        row(R.drawable.ic_access, "Accesibilidad", null, () -> push("Accesibilidad", this::buildAccess));
        row(R.drawable.ic_tv, "Ver en la televisión", null, () -> push("Ver en la televisión", this::buildTv));
        head("Aplicación");
        row(R.drawable.ic_skip, "Saltar patrocinios", sbDesc(MainActivity.sbMode()), this::chooseSb);
        toggle(R.drawable.ic_stat, "Ver los «No me gusta»", "Muestra cuántos hay, junto al botón (Return YouTube Dislike)",
                App.prefs.getBoolean("dislikesOn", true), v -> App.prefs.edit().putBoolean("dislikesOn", v).apply());
        row(R.drawable.ic_logo, "Animación de entrada", MainActivity.splashName(App.prefs.getInt("splashAnim", 6)),
                () -> { act.showSplashChooser(); });
        row(R.drawable.ic_logo, "Ver la bienvenida", "Los pasos de la primera vez: enlaces, avisos…", () -> { close(); act.openWelcome(); });
        { int ls = act.linkState();
          row(R.drawable.ic_open, "Enlaces de YouTube", ls == MainActivity.LINKS_OK ? "Correcto: los enlaces de otras apps se abren en YouTxuf"
                : ls == MainActivity.LINKS_OFFICIAL ? "Falta un paso: se los queda la app oficial de YouTube"
                : ls == MainActivity.LINKS_ASK ? "Falta un paso: Android pregunta con qué app abrirlos"
                : "Falta activarlo: toca para ver los pasos", () -> push("Enlaces de YouTube", linksBuilder)); }
        row(R.drawable.ic_shield, "Cambios de YouTube para YouTxuf", healthSummary(), () -> push("Cambios de YouTube para YouTxuf", this::buildHealth));
        row(R.drawable.ic_upload, "Copia de seguridad de los ajustes", "Guardarlos en un archivo o recuperarlos", () ->
                choose("Copia de seguridad", new String[]{"Guardar los ajustes en un archivo", "Restaurar desde un archivo"}, new String[]{"save", "open"}, "",
                        k -> { if ("save".equals(k)) act.backupSave(); else act.backupOpen(); }));
        toggle(R.drawable.ic_stat, "Comentarios con corazón al lado", "Diseño nuevo de los comentarios. Si algo se ve mal, apágalo y vuelven a verse como en YouTube",
                App.prefs.getBoolean("comments5", true), v -> App.prefs.edit().putBoolean("comments5", v).apply());
        toggle(R.drawable.ic_settings, "Botón de diagnóstico", "Botón verde flotante que abre la ventana de errores",
                DebugPanel.on(), v -> { if (act.dbg != null) act.dbg.setButtonVisible(v); });
        head("Ayuda y políticas");
        row(R.drawable.ic_help, "Ayuda", null, () -> act.openInChrome("https://support.google.com/youtube/?hl=es"));
        row(R.drawable.ic_doc, "Términos del Servicio de YouTube", null, () -> act.openInChrome("https://www.youtube.com/t/terms?hl=es"));
        row(R.drawable.ic_info, "Información", null, () -> push("Información", this::buildAbout));
    }

    /** «Cuentas»: la de ahora, las que has usado, añadir, gestionar y cerrar sesión. */
    private void accounts() {
        java.util.List<String> k = LoginScreen.known();
        String[] names = new String[k.size() + 3];
        String[] keys = new String[names.length];
        int i = 0;
        for (String e : k) { names[i] = e; keys[i] = "acc:" + e; i++; }
        names[i] = "Añadir cuenta"; keys[i++] = "add";
        names[i] = "Gestionar tu cuenta de Google"; keys[i++] = "manage";
        names[i] = LoginScreen.loggedIn() ? "Cerrar sesión" : "Iniciar sesión"; keys[i] = "out";
        choose("Cuentas", names, keys, k.isEmpty() || !LoginScreen.loggedIn() ? "" : "acc:" + k.get(0), key -> {
            if ("manage".equals(key)) act.openInChrome("https://myaccount.google.com/");
            else act.openLogin();
        });
    }

    private void buildQuality() {
        TextView t = text("Elige la calidad de reproducción predeterminada para todos los vídeos. Puedes cambiarla en cada vídeo desde los ajustes del reproductor.", 13, Th.c(0xFFAAAAAA), false);
        t.setPadding(dp(20), dp(8), dp(20), dp(4));
        list.addView(t);
        String[] names = {"Automática (recomendado)", "Mayor calidad de imagen", "Ahorro de datos"};
        String[] subs = {"Se ajusta para ofrecerte la mejor experiencia según tu situación", "Se consumen más datos", "La calidad de imagen es menor"};
        String[] keys = {"auto", "high", "saver"};
        head("Calidad de vídeo en redes móviles");
        radios(names, subs, keys, App.prefs.getString("qMobile", "auto"), k -> App.prefs.edit().putString("qMobile", k).apply());
        head("Calidad de vídeo con Wi-Fi");
        radios(names, subs, keys, App.prefs.getString("qWifi", "auto"), k -> App.prefs.edit().putString("qWifi", k).apply());
        head("Avanzado");
        row(0, "Calidad concreta", MainActivity.qName(App.prefs.getString("quality", "auto")) + " · si eliges una, manda sobre lo de arriba", this::chooseQuality);
    }

    private void radios(String[] names, String[] subs, String[] keys, String cur, java.util.function.Consumer<String> fn) {
        for (int i = 0; i < names.length; i++) {
            final String k = keys[i];
            LinearLayout r = base(0, names[i], subs[i]);
            ImageView rb = new ImageView(act);
            rb.setImageResource(k.equals(cur) ? R.drawable.ic_radio_on : R.drawable.ic_radio_off);
            rb.setColorFilter(k.equals(cur) ? Th.c(0xFF3EA6FF) : Th.c(0xFFAAAAAA));
            r.addView(rb, new LinearLayout.LayoutParams(dp(24), dp(24)));
            r.setOnClickListener(v -> { fn.accept(k); build(); });
            list.addView(r);
        }
    }

    private void buildPlayback() {
        toggle(0, "Reproducción automática", "Al terminar un vídeo, empieza el siguiente", act.autoplayOn(), act::setAutoplay);
        toggle(0, "Seguir donde lo dejaste", "Los vídeos largos empiezan en el minuto en el que los cerraste",
                App.prefs.getBoolean("resumeOn", true), v -> App.prefs.edit().putBoolean("resumeOn", v).apply());
        row(0, "Olvidar los minutos guardados", "Todos los vídeos volverán a empezar desde el principio", () -> {
            App.prefs.edit().remove("resume").remove("resumeLocal").apply();
            act.appSnack("Minutos guardados borrados");
        });
        row(0, "Reproducción en feeds", feedDesc(App.prefs.getString("feedPlay", "on")), () ->
                choose("Reproducción en feeds", new String[]{"Siempre activada", "Solo con Wi-Fi", "Desactivada"}, new String[]{"on", "wifi", "off"},
                        App.prefs.getString("feedPlay", "on"), k -> App.prefs.edit().putString("feedPlay", k).apply()));
        toggle(0, "Rotar Shorts", "Permite ver Shorts en horizontal al girar el móvil",
                App.prefs.getBoolean("rotateShorts", false), v -> App.prefs.edit().putBoolean("rotateShorts", v).apply());
        int dt = App.prefs.getInt("dtSeek", 10);
        row(0, "Doble toque para avanzar o retroceder", dt + " segundos", () ->
                choose("Doble toque para avanzar o retroceder", new String[]{"5 segundos", "10 segundos", "15 segundos", "20 segundos", "30 segundos", "60 segundos"},
                        new String[]{"5", "10", "15", "20", "30", "60"}, String.valueOf(dt), k -> App.prefs.edit().putInt("dtSeek", Integer.parseInt(k)).apply()));
        toggle(0, "Fila «Seguir viendo» en Inicio", "Los vídeos que dejaste a medias, para retomarlos",
                App.prefs.getBoolean("resumeRow", true), v -> App.prefs.edit().putBoolean("resumeRow", v).apply());
        toggle(0, "Resumen al mantener pulsado", "Mantén el dedo sobre un vídeo de una lista para ver un resumen de 10 segundos",
                App.prefs.getBoolean("holdSummary", true), v -> App.prefs.edit().putBoolean("holdSummary", v).apply());
        toggle(0, "Deslizar para buscar", "Arrastra el dedo en horizontal sobre el vídeo para avanzar o retroceder",
                App.prefs.getBoolean("swipeSeek", true), v -> App.prefs.edit().putBoolean("swipeSeek", v).apply());
        toggle(0, "Traducir los subtítulos al español", "Si el vídeo no los tiene en español, se usa la traducción automática de YouTube",
                App.prefs.getBoolean("capTranslate", true), v -> App.prefs.edit().putBoolean("capTranslate", v).apply());
        toggle(0, "Ampliar para ajustar a la pantalla", "Ampliar siempre los vídeos para que se ajusten a la pantalla completa",
                "cover".equals(App.prefs.getString("fit", "contain")), v -> App.prefs.edit().putString("fit", v ? "cover" : "contain").apply());
        toggle(0, "Imagen en imagen", "Si tocas el botón de inicio mientras ves un vídeo, este seguirá reproduciéndose en un reproductor en miniatura encima del resto de aplicaciones",
                App.prefs.getBoolean("pipOn", true), v -> App.prefs.edit().putBoolean("pipOn", v).apply());
        row(0, "Saltar patrocinios", sbDesc(MainActivity.sbMode()), this::chooseSb);
    }

    private void buildAccess() {
        long h = App.prefs.getLong("ctrlHide", 3000);
        String hn = h == 0 ? "Nunca" : (h / 1000) + " segundos";
        row(0, "Ocultar controles del reproductor", hn, () ->
                choose("Ocultar controles del reproductor", new String[]{"3 segundos", "5 segundos", "10 segundos", "30 segundos", "Nunca"},
                        new String[]{"3000", "5000", "10000", "30000", "0"}, String.valueOf(h), k -> App.prefs.edit().putLong("ctrlHide", Long.parseLong(k)).apply()));
        row(0, "Ajustes de accesibilidad de Android", "Tamaño del texto, lector de pantalla y más", () -> {
            try { act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Exception e) { act.appSnack("Este móvil no lo permite"); }
        });
    }

    private void buildTv() {
        row(0, "Iniciar sesión en la tele", "Escanea el QR que sale en YouTxuf TV (o en YouTube de la tele) o escribe su código, y tu cuenta entra sola", () -> { close(); act.openTvLogin(null); });
        row(0, "Enviar a una tele de tu casa", "Usa el botón de enviar (Chromecast) del reproductor cuando la tele y el móvil estén en la misma Wi-Fi", () -> act.appSnack("Abre un vídeo y toca el botón de enviar"));
        row(0, "Vincular con código de TV", "Otra forma de conectar: introduce el código que aparece en la app de YouTube de la tele", () -> act.openInChrome("https://www.youtube.com/pair"));
    }

    // ------------------------------------------------------------------ «Cambios de YouTube para YouTxuf»
    private String healthSummary() {
        int bad = 0, ok = 0;
        for (String[] c : Health.CHECKS) { org.json.JSONObject o = Health.get(c[0]); if (o == null) continue; if (o.optBoolean("ok", true)) ok++; else bad++; }
        if (bad > 0) return bad == 1 ? "Ahora mismo falla 1 cosa" : "Ahora mismo fallan " + bad + " cosas";
        return ok > 0 ? "Todo lo comprobado funciona" : "Todavía no se ha comprobado nada";
    }

    private void para(String s, int color, float sp, int top) {
        TextView t = text(s, sp, color, false);
        t.setPadding(dp(20), dp(top), dp(20), dp(4));
        t.setLineSpacing(0, 1.12f);
        list.addView(t);
    }

    /** Fila de estado: punto de color, nombre y debajo el estado. */
    private void statusRow(String title, String sub, int dot) {
        LinearLayout r = new LinearLayout(act);
        r.setPadding(dp(20), dp(10), dp(16), dp(10));
        TextView d = text("●", 14, dot, false);
        d.setPadding(0, dp(1), dp(16), 0);
        r.addView(d, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout tx = new LinearLayout(act);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(text(title, 15.5f, Th.c(0xFFF1F1F1), false));
        TextView st = text(sub, 13, Th.c(0xFFAAAAAA), false);
        st.setPadding(0, dp(2), 0, 0);
        tx.addView(st);
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        list.addView(r);
    }

    private void buildHealth() {
        para("YouTxuf funciona encima de la web de YouTube para móviles: usa sus páginas, su reproductor y sus datos, y los cambia para quitar anuncios y darles otro diseño. "
                + "Cuando YouTube cambia su web (lo hace a menudo y sin avisar), alguna de esas piezas puede dejar de encajar.\n\n"
                + "Mientras usas la app, YouTxuf comprueba en silencio cada pieza al pasar por ella. Aquí ves cómo está cada una y lo que ha cambiado. "
                + "No hay avisos ni notificaciones: solo se consulta aquí.", Th.c(0xFFCCCCCC), 14, 10);

        head("Ahora mismo");
        int bad = 0;
        for (String[] c : Health.CHECKS) {
            org.json.JSONObject o = Health.get(c[0]);
            if (o == null) { statusRow(c[1], "Sin comprobar todavía: se comprueba al usar esa parte · " + c[2], Th.c(0xFF717171)); continue; }
            boolean ok = o.optBoolean("ok", true);
            String det = o.optString("detail", "");
            if (ok) statusRow(c[1], "Funciona · comprobado " + Health.ago(o.optLong("checked")), 0xFF2BA640);
            else { bad++; statusRow(c[1], "Falla desde " + Health.ago(o.optLong("since")) + (det.isEmpty() ? "" : ": " + det) + " · " + c[2], 0xFFFF4E45); }
        }
        if (bad > 0) para("Lo que falla suele arreglarse con una versión nueva de YouTxuf. Si algo de esta lista no te funciona, cuéntalo con lo que pone aquí.", Th.c(0xFFAAAAAA), 13, 8);

        head("Cambios detectados en YouTube");
        String v = Health.version();
        para(v.isEmpty() ? "Todavía no se sabe qué versión de la web de YouTube estás usando."
                : "Versión de la web de YouTube: " + v + (Health.versionAt() > 0 ? " (vista por primera vez " + Health.ago(Health.versionAt()) + ")" : "")
                + ". YouTube la cambia cada pocos días; cuando cambia, conviene probar lo de arriba.", Th.c(0xFFAAAAAA), 13, 2);
        org.json.JSONArray h = Health.history();
        if (h.length() == 0) para("Sin cambios todavía.", Th.c(0xFF8A8A8A), 13.5f, 6);
        for (int i = h.length() - 1; i >= 0 && i >= h.length() - 40; i--) {
            org.json.JSONObject e = h.optJSONObject(i); if (e == null) continue;
            String m = e.optString("m", "");
            int col = m.startsWith("Ha dejado") ? 0xFFFF4E45 : m.startsWith("Vuelve") ? 0xFF2BA640 : 0xFF3EA6FF;
            statusRow(m, Health.when(e.optLong("t")), col);
        }
        if (h.length() > 0) row(0, "Borrar el historial", null, () -> { Health.clearHistory(); refresh(); });

        head("Lo que más suele fallar");
        String[][] often = {
                {"Anuncios", "YouTube cambia a menudo cómo manda los anuncios para que no se puedan quitar. Es lo primero que conviene probar tras una actualización: si ves un anuncio, es esto."},
                {"Reproductor", "El reproductor de YouTube que usa la app cambia sus funciones internas (pausar, buscar, calidad). Si un vídeo no arranca, no deja pasar de segundo o no cambia de calidad, suele ser esto."},
                {"Comentarios y menús", "La app reconoce los comentarios y los menús por los nombres internos de la web. YouTube los renombra a veces y entonces el diseño propio deja de aplicarse o el corazón no da el «Me gusta»."},
                {"Datos internos", "«Me gusta», «Guardar», el vídeo siguiente, el Mix y las fechas usan la misma conexión interna con YouTube. Si cambia la forma de sus respuestas, fallan varias cosas a la vez."},
                {"Diseño de las páginas", "Cabeceras de listas, página del vídeo e Inicio: si YouTube reorganiza la página, la app puede no encontrar dónde poner lo suyo y se ve la versión de YouTube."},
        };
        for (String[] o : often) statusRow(o[0], o[1], Th.c(0xFF8A8A8A));
    }

    private void buildAbout() {
        row(0, "Política de Privacidad de Google", "Consulta la Política de Privacidad para móviles", () -> act.openInChrome("https://policies.google.com/privacy?hl=es"));
        row(0, "Licencias de software libre", "NewPipe Extractor (GPLv3), listas de filtros de EasyList y uBlock, Return YouTube Dislike, SponsorBlock", () -> { });
        String ver = "";
        try { ver = act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName; } catch (Exception ignored) { }
        row(0, "Versión de la aplicación", ver, () -> { });
    }

    private void buildGeneral() {
        row(0, "Aspecto", Th.light ? "Tema claro" : "Tema oscuro", () ->
                choose("Aspecto", new String[]{"Tema oscuro", "Tema claro"}, new String[]{"dark", "light"}, Th.light ? "light" : "dark", k -> act.setThemeChoice(k)));
        toggle(0, "Ofrecer abrir el enlace copiado", "Si al entrar tienes copiado un enlace de YouTube, sale un aviso para abrirlo",
                App.prefs.getBoolean("clipOffer", true), v -> App.prefs.edit().putBoolean("clipOffer", v).apply());
        toggle(0, "Rotar Shorts", "Permite ver Shorts en horizontal al girar el móvil si no tienes el giro bloqueado",
                App.prefs.getBoolean("rotateShorts", false), v -> App.prefs.edit().putBoolean("rotateShorts", v).apply());
        row(0, "Reproducción en feeds", "Elige si quieres que los vídeos se reproduzcan mientras navegas · " + feedDesc(App.prefs.getString("feedPlay", "on")), () ->
                choose("Reproducción en feeds", new String[]{"Siempre activada", "Solo con Wi-Fi", "Desactivada"}, new String[]{"on", "wifi", "off"},
                        App.prefs.getString("feedPlay", "on"), k -> App.prefs.edit().putString("feedPlay", k).apply()));
        row(0, "Idioma de la búsqueda por voz", langName(App.prefs.getString("voiceLang", "es-ES")), () -> push("Idiomas", this::buildLang));
        toggle(0, "Modo Restringido", "Ayuda a ocultar vídeos que pueden no ser aptos para menores. Ningún filtro es 100 % infalible. Este ajuste solo se aplica en esta aplicación",
                act.restrictedOn(), act::setRestricted);
    }

    static String langName(String k) {
        switch (k) {
            case "eu-ES": return "Euskera";
            case "ca-ES": return "Catalán";
            case "gl-ES": return "Gallego";
            case "en-US": return "Inglés (Estados Unidos)";
            case "en-GB": return "Inglés (Reino Unido)";
            case "fr-FR": return "Francés";
            case "pt-PT": return "Portugués";
            case "it-IT": return "Italiano";
            case "de-DE": return "Alemán";
            default: return "Español (España)";
        }
    }

    static String feedDesc(String k) {
        switch (k) {
            case "wifi": return "Solo con Wi-Fi";
            case "off": return "Desactivada";
            default: return "Siempre activada";
        }
    }

    private void buildLang() {
        String[] keys = {"es-ES", "eu-ES", "ca-ES", "gl-ES", "en-US", "en-GB", "fr-FR", "pt-PT", "it-IT", "de-DE"};
        String[] names = {"Español (España)", "Euskera", "Catalán", "Gallego", "Inglés (Estados Unidos)", "Inglés (Reino Unido)", "Francés", "Portugués", "Italiano", "Alemán"};
        String cur = App.prefs.getString("voiceLang", "es-ES");
        String curN = names[0];
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) curN = names[i];
        row(0, "Idioma de la búsqueda por voz", curN, () -> choose("Idioma de la búsqueda por voz", names, keys, cur, k -> App.prefs.edit().putString("voiceLang", k).apply()));
        if (android.os.Build.VERSION.SDK_INT >= 33)
            row(0, "Idioma de la app", "Se cambia en los ajustes de Android", () -> {
                try {
                    act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_LOCALE_SETTINGS, android.net.Uri.parse("package:" + act.getPackageName())));
                } catch (Exception e) { act.appSnack("Este móvil no lo permite"); }
            });
    }

    private void buildTime() {
        // gráfico de los últimos 7 días, como en la app
        long[] mins = new long[7];
        String[] labels = new String[7];
        String[] dn = {"Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"};
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT);
        org.json.JSONObject days;
        try { days = new org.json.JSONObject(App.prefs.getString("useDays", "{}")); } catch (Exception e) { days = new org.json.JSONObject(); }
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.add(java.util.Calendar.DAY_OF_YEAR, -6);
        long total = 0;
        int withData = 0;
        for (int i = 0; i < 7; i++) {
            long ms = days.optLong(f.format(c.getTime()), 0);
            mins[i] = ms / 60000;
            total += ms;
            if (ms > 0) withData++;
            labels[i] = i == 6 ? "Hoy" : dn[c.get(java.util.Calendar.DAY_OF_WEEK) - 1];
            c.add(java.util.Calendar.DAY_OF_YEAR, 1);
        }
        long avg = withData == 0 ? 0 : total / withData / 60000;
        TextView a = text(fmtMin(avg) + " de media al día", 20, Th.c(0xFFF1F1F1), true);
        a.setPadding(dp(20), dp(12), dp(20), dp(4));
        list.addView(a);
        UsageChart ch = new UsageChart(act, mins, labels);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, dp(180));
        cl.setMargins(dp(20), dp(8), dp(20), dp(8));
        list.addView(ch, cl);
        pair("Hoy", fmtMin(mins[6]));
        pair("Los últimos 7 días", fmtMin(total / 60000));
        TextView n = text("Las estadísticas cuentan el tiempo que has tenido abierta esta app en este móvil.", 12, Th.c(0xFF717171), false);
        n.setPadding(dp(20), dp(8), dp(20), 0);
        list.addView(n);
        head("Recordatorios");
        String bed = App.prefs.getString("bedtime", "");
        row(0, "Recibir recordatorio de la hora de dormir", bed.isEmpty() ? "Desactivado" : "A las " + bed, () ->
                choose("Hora de dormir", new String[]{"Desactivado", "22:00", "22:30", "23:00", "23:30", "00:00", "00:30", "01:00"},
                        new String[]{"", "22:00", "22:30", "23:00", "23:30", "00:00", "00:30", "01:00"}, bed, k -> App.prefs.edit().putString("bedtime", k).remove("bedShown").apply()));
        int b = App.prefs.getInt("breakMin", 0);
        row(0, "Recordarme descansar", b == 0 ? "Desactivado" : "Cada " + b + " minutos", () ->
                choose("Recordarme descansar", new String[]{"Desactivado", "Cada 15 minutos", "Cada 30 minutos", "Cada 45 minutos", "Cada hora", "Cada hora y media", "Cada 2 horas"},
                        new String[]{"0", "15", "30", "45", "60", "90", "120"}, String.valueOf(b), k -> { App.prefs.edit().putInt("breakMin", Integer.parseInt(k)).putLong("useMs", 0).apply(); }));
        head("Límites diarios");
        int sl = App.prefs.getInt("shortsLimit", 0);
        row(0, "Límite del feed de Shorts", sl == 0 ? "Define durante cuánto tiempo puedes desplazarte por Shorts cada día" : sl + " minutos al día", () ->
                choose("Límite del feed de Shorts", new String[]{"Sin límite", "15 minutos", "30 minutos", "45 minutos", "1 hora", "2 horas"},
                        new String[]{"0", "15", "30", "45", "60", "120"}, String.valueOf(sl), k -> App.prefs.edit().putInt("shortsLimit", Integer.parseInt(k)).apply()));
    }

    private static String fmtMin(long m) {
        if (m < 60) return m + " min";
        return (m / 60) + " h " + (m % 60) + " min";
    }

    private void pair(String l, String v) {
        LinearLayout r = new LinearLayout(act);
        r.setPadding(dp(20), dp(10), dp(20), dp(10));
        TextView a = text(l, 15, Th.c(0xFFF1F1F1), false);
        r.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(text(v, 15, Th.c(0xFFAAAAAA), false));
        list.addView(r);
    }

    /** Barras azules de los últimos 7 días. */
    static final class UsageChart extends View {
        private final long[] v; private final String[] l;
        private final android.graphics.Paint bar = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint tx = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint ln = new android.graphics.Paint();
        UsageChart(android.content.Context c, long[] v, String[] l) {
            super(c); this.v = v; this.l = l;
            bar.setColor(Th.c(0xFF3EA6FF));
            tx.setColor(Th.c(0xFFAAAAAA));
            tx.setTextSize(11 * c.getResources().getDisplayMetrics().scaledDensity);
            tx.setTextAlign(android.graphics.Paint.Align.CENTER);
            ln.setColor(Th.c(0x33FFFFFF));
        }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth(), h = getHeight() - 20 * d;
            long max = 1;
            for (long x : v) max = Math.max(max, x);
            c.drawLine(0, h, w, h, ln);
            c.drawLine(0, h / 2, w, h / 2, ln);
            float slot = w / v.length, bw = slot * 0.5f;
            for (int i = 0; i < v.length; i++) {
                float bh = Math.max(v[i] > 0 ? 3 * d : 1 * d, (h - 8 * d) * v[i] / max);
                float x = slot * i + (slot - bw) / 2;
                c.drawRoundRect(x, h - bh, x + bw, h, 2 * d, 2 * d, bar);
                c.drawText(l[i], slot * i + slot / 2, getHeight() - 4 * d, tx);
            }
        }
    }

    private void buildNotif() {
        head("Controles");
        toggle(0, "Avisos de YouTxuf", "Notificaciones nuevas en el móvil, aunque la app esté cerrada",
                App.prefs.getBoolean("notifOn", true), v -> App.prefs.edit().putBoolean("notifOn", v).apply());
        toggle(0, "Desactivar sonidos y vibraciones", "Silenciar las notificaciones de 22:00 a 8:00",
                App.prefs.getBoolean("nQuiet", false), v -> App.prefs.edit().putBoolean("nQuiet", v).apply());
        head("Actualizaciones");
        toggle(0, "Suscripciones", "Notificarme sobre actividad relacionada con los canales a los que me he suscrito",
                App.prefs.getBoolean("nSubs", true), v -> App.prefs.edit().putBoolean("nSubs", v).apply());
        head("Recomendaciones para ti");
        toggle(0, "Vídeos recomendados", "Notificarme sobre vídeos que podrían gustarme según lo que he visto",
                App.prefs.getBoolean("nRecos", true), v -> App.prefs.edit().putBoolean("nRecos", v).apply());
        head("Social");
        toggle(0, "Actividad en mis comentarios", "Notificarme sobre respuestas, Me gusta y otro tipo de actividad en mis comentarios",
                App.prefs.getBoolean("nComments", true), v -> App.prefs.edit().putBoolean("nComments", v).apply());
        toggle(0, "Menciones", "Notificarme cuando alguien mencione mi canal",
                App.prefs.getBoolean("nMentions", true), v -> App.prefs.edit().putBoolean("nMentions", v).apply());
        head("Android");
        row(0, "Ajustes de notificaciones de Android", "Sonido, vibración y estilo de los avisos", () -> {
            try {
                act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, act.getPackageName()));
            } catch (Exception ignored) { }
        });
    }

    private void buildData() {
        toggle(0, "Modo de ahorro de datos", "Con datos móviles, los vídeos se ven como mucho a 480p",
                App.prefs.getBoolean("dataSaver", false), v -> App.prefs.edit().putBoolean("dataSaver", v).apply());
        toggle(0, "Menos datos cuando no hay imagen", "En «Solo audio», con la app en segundo plano o con la pantalla apagada, los vídeos siguientes se piden a la calidad mínima (144p)",
                App.prefs.getBoolean("audioSaver", true), v -> App.prefs.edit().putBoolean("audioSaver", v).apply());
        toggle(0, "Bajar también el vídeo que está sonando", "Ahorra desde el primer momento, pero el sonido se corta un instante al quitar y al volver a poner la imagen",
                App.prefs.getBoolean("audioSaverNow", false), v -> App.prefs.edit().putBoolean("audioSaverNow", v).apply());
        head("Configuración predeterminada");
        toggle(0, "Reproducción en feeds solo con Wi-Fi", "Los vídeos de Inicio no empiezan solos con datos móviles",
                "wifi".equals(App.prefs.getString("feedPlay", "on")), v -> App.prefs.edit().putString("feedPlay", v ? "wifi" : "on").apply());
        toggle(0, "Descargar solo con Wi-Fi", "Las descargas esperan a tener Wi-Fi",
                App.prefs.getBoolean("dlWifi", false), v -> App.prefs.edit().putBoolean("dlWifi", v).apply());
    }

    private void buildPrivacy() {
        row(0, "Borrar el historial de búsquedas", "Las búsquedas guardadas en la app", () -> {
            App.prefs.edit().remove("searchHist").apply();
            act.appSnack("Historial de búsquedas borrado");
        });
        if (LoginScreen.loggedIn()) row(0, "Historial de YouTxuf", "Lo que has visto, en tu cuenta", () -> { closeAll(); act.loadInBrowse("https://m.youtube.com/feed/history"); });
    }

    static String sbDesc(String m) {
        switch (m) {
            case "auto": return "Automático: se saltan solos";
            case "off": return "Desactivado";
            default: return "Con botón: tú decides si lo saltas";
        }
    }

    private void head(String t) {
        TextView h = text(t, 16, Th.c(0xFFF1F1F1), true);
        h.setPadding(dp(20), dp(22), dp(20), dp(6));
        list.addView(h);
    }

    private LinearLayout base(int icon, String title, String sub) {
        LinearLayout r = new LinearLayout(act);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(20), dp(12), dp(16), dp(12));
        r.setBackground(ripple());
        r.setMinimumHeight(dp(64));
        if (icon != 0) {
            ImageView ic = new ImageView(act);
            ic.setImageResource(icon);
            if (icon != R.drawable.ic_logo) ic.setColorFilter(Th.c(0xFFF1F1F1));
            r.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));
        }
        LinearLayout tx = new LinearLayout(act);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(icon != 0 ? dp(24) : 0, 0, dp(12), 0);
        tx.addView(text(title, 16, Th.c(0xFFF1F1F1), false));
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(sub, 13, Th.c(0xFFAAAAAA), false);
            s.setPadding(0, dp(2), 0, 0);
            tx.addView(s);
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    private void row(int icon, String title, String sub, Runnable fn) {
        LinearLayout r = base(icon, title, sub);
        r.setOnClickListener(v -> fn.run());
        list.addView(r);
    }

    interface Bool { void set(boolean v); }

    /** Interruptor al estilo de YouTube (azul cuando está activado). */
    private void toggle(int icon, String title, String sub, boolean on, Bool fn) {
        LinearLayout r = base(icon, title, sub);
        FrameLayout sw = new FrameLayout(act);
        View track = new View(act), knob = new View(act);
        GradientDrawable tg = new GradientDrawable(); tg.setCornerRadius(dp(8));
        GradientDrawable kg = new GradientDrawable(); kg.setShape(GradientDrawable.OVAL);
        track.setBackground(tg); knob.setBackground(kg);
        sw.addView(track, new FrameLayout.LayoutParams(dp(36), dp(14), Gravity.CENTER_VERTICAL));
        sw.addView(knob, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER_VERTICAL));
        knob.setElevation(dp(2));
        final boolean[] st = {on};
        Runnable paint = () -> {
            tg.setColor(st[0] ? Th.c(0x803EA6FF) : Th.c(0x4DFFFFFF));
            kg.setColor(st[0] ? Th.c(0xFF3EA6FF) : Th.c(0xFFE0E0E0));
            knob.animate().translationX(st[0] ? dp(16) : 0).setDuration(150).start();
        };
        paint.run();
        r.addView(sw, new LinearLayout.LayoutParams(dp(36), dp(24)));
        r.setOnClickListener(v -> { st[0] = !st[0]; paint.run(); fn.set(st[0]); });
        list.addView(r);
    }

    // ---- elegir entre varias opciones (hoja de abajo)
    private void choose(String title, String[] names, String[] keys, String cur, java.util.function.Consumer<String> fn) {
        closeChoice();
        choice = new FrameLayout(act);
        choice.setBackgroundColor(Th.c(0x99000000));
        choice.setElevation(dp(40));
        choice.setClickable(true);
        choice.setOnClickListener(v -> closeChoice());
        LinearLayout sheet = new LinearLayout(act);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.c(0xFF212121));
        bg.setCornerRadii(new float[]{dp(16), dp(16), dp(16), dp(16), 0, 0, 0, 0});
        sheet.setBackground(bg);
        sheet.setPadding(0, dp(8), 0, dp(16));
        View handle = new View(act);
        handle.setBackgroundResource(R.drawable.handle);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(36), dp(4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.bottomMargin = dp(8);
        sheet.addView(handle, hl);
        TextView h = text(title, 14, Th.c(0xFFAAAAAA), false);
        h.setPadding(dp(20), dp(6), dp(20), dp(8));
        sheet.addView(h);
        for (int i = 0; i < names.length; i++) {
            final String k = keys[i];
            LinearLayout r = new LinearLayout(act);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(20), dp(13), dp(20), dp(13));
            r.setBackground(ripple());
            ImageView ck = new ImageView(act);
            ck.setImageResource(R.drawable.ic_check);
            ck.setColorFilter(Th.c(0xFFF1F1F1));
            ck.setVisibility(k.equals(cur) ? View.VISIBLE : View.INVISIBLE);
            r.addView(ck, new LinearLayout.LayoutParams(dp(22), dp(22)));
            TextView t = text(names[i], 15, Th.c(0xFFF1F1F1), false);
            t.setPadding(dp(20), 0, 0, 0);
            r.addView(t);
            r.setOnClickListener(v -> { fn.accept(k); closeChoice(); build(); });
            sheet.addView(r);
        }
        choice.addView(sheet, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.addView(choice, new FrameLayout.LayoutParams(-1, -1));
        sheet.setTranslationY(dp(500));
        sheet.animate().translationY(0).setDuration(220).start();
    }

    private void closeChoice() {
        if (choice == null) return;
        root.removeView(choice);
        choice = null;
    }

    private void chooseQuality() {
        String[] keys = {"max", "auto", "hd2160", "hd1440", "hd1080", "hd720", "large", "medium", "small", "tiny"};
        String[] names = new String[keys.length];
        for (int i = 0; i < keys.length; i++) names[i] = MainActivity.qName(keys[i]);
        choose("Calidad predeterminada", names, keys, App.prefs.getString("quality", "auto"),
                k -> App.prefs.edit().putString("quality", k).apply());
    }

    private void chooseSb() {
        String[] keys = {"btn", "auto", "off"};
        String[] names = {"Con botón (tú decides)", "Automático", "Desactivado"};
        choose("Saltar patrocinios", names, keys, MainActivity.sbMode(), k -> App.prefs.edit().putString("sbMode", k).apply());
    }
}
