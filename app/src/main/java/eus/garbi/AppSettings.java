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

    void open() { if (stack.isEmpty()) push(I18n.t("Configuración"), this::buildMain); }

    void openNotif() { open(); push(I18n.t("Notificaciones"), this::buildNotif); }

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
        push(I18n.t("Configuración"), this::buildMain);
        push(I18n.t("General"), this::buildGeneral);
    }

    /** Vuelve a pintar la página abierta (p. ej. tras cambiar la animación de entrada). */
    void refresh() { build(); }

    /** Abre directamente la página de los enlaces. */
    void openLinks() { open(); if (stack.isEmpty() || stack.get(stack.size() - 1).build != linksBuilder) push(I18n.t("Enlaces de YouTube"), linksBuilder); }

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
        head(st == MainActivity.LINKS_OK ? I18n.t("Todo correcto") : I18n.t("Falta algo"));
        note(st == MainActivity.LINKS_OK ? I18n.t("Los enlaces de YouTube que toques en otras apps (WhatsApp, Telegram, el navegador…) se abren en YouTxuf.")
                : st == MainActivity.LINKS_OFFICIAL ? I18n.t("Ahora mismo los enlaces se abren en la app oficial de YouTube. Android le da preferencia porque es la app «verificada» de Google, así que primero hay que quitárselos a ella (paso 1) y después dárselos a YouTxuf (paso 2). En ese orden: si no, Android no deja añadirlos.")
                : st == MainActivity.LINKS_ASK ? I18n.t("Android pregunta con qué app abrir los enlaces. La próxima vez que toques uno, elige YouTxuf y pulsa «Siempre».")
                : st == MainActivity.LINKS_OTHER ? I18n.t("Hay otra app (o el navegador) abriendo parte de los enlaces. Mira abajo cuál es y sigue los pasos.")
                : I18n.t("Android no deja que una app se quede con los enlaces por su cuenta: hay que activarlo a mano una vez. El asistente te guía."));
        row(R.drawable.ic_logo, st != MainActivity.LINKS_OK ? I18n.t("Arreglarlo con el asistente") : I18n.t("Ver el asistente"), I18n.t("Dos pasos guiados, con comprobación"), act::openLinkWizard);
        head(I18n.t("Quién abre ahora cada enlace"));
        for (String[] t : MainActivity.LINK_TESTS) {
            String h = act.linkHandler(t[1]);
            boolean ok = h != null && h.equals(act.getPackageName());
            LinearLayout r = base(ok ? R.drawable.ic_check : R.drawable.ic_close, t[0], I18n.t("Se abre en: ") + act.appLabel(h));
            ((ImageView) r.getChildAt(0)).setColorFilter(ok ? 0xFF2BA640 : 0xFFE53935);
            r.setBackground(null); r.setMinimumHeight(dp(52)); r.setPadding(dp(20), dp(6), dp(16), dp(6));
            list.addView(r);
        }
        head(I18n.t("Pasos"));
        int n = 1;
        if (official) {
            boolean done = !act.officialTakesLinks();
            row(done ? R.drawable.ic_check : R.drawable.ic_open, n++ + I18n.t(". Quitárselos a la app oficial de YouTube"),
                    done ? I18n.t("Hecho (si vuelve a quedárselos, repítelo aquí)") : (a12 ? I18n.t("Toca aquí y apaga «Abrir enlaces compatibles»") : I18n.t("Toca aquí › «Abrir de forma predeterminada» › «Borrar valores predeterminados»")),
                    act::openOfficialYtSettings);
        }
        if (a12) {
            boolean done = miss.isEmpty();
            row(done ? R.drawable.ic_check : R.drawable.ic_open, n++ + I18n.t(". Dárselos a YouTxuf"), done ? I18n.t("Hecho: están añadidas todas las direcciones")
                    : act.linkSwitchOff() ? I18n.t("Toca aquí, enciende «Abrir enlaces compatibles», pulsa «Añadir enlace» y marca todas las casillas")
                    : I18n.t("Toca aquí, pulsa «Añadir enlace» y marca estas: ") + android.text.TextUtils.join(", ", miss), act::openLinkSettings);
        } else {
            row(st == MainActivity.LINKS_OK ? R.drawable.ic_check : R.drawable.ic_open, n++ + I18n.t(". Elegir YouTxuf"),
                    st == MainActivity.LINKS_OK ? I18n.t("Hecho") : I18n.t("Toca un enlace de YouTube en cualquier app, elige YouTxuf y pulsa «Siempre»"), act::openLinkSettings);
        }
        if (official)
            row(R.drawable.ic_info, I18n.t("Opcional: si aun así se le escapa alguno"), I18n.t("Algunas apps llaman directamente a la app oficial, sin preguntar a Android. Solo lo evita desactivarla: toca aquí › «Desactivar»"), act::openOfficialYtInfo);
        head(I18n.t("Qué no se puede cambiar"));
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
        head(I18n.t("Cuenta"));
        row(R.drawable.ic_gear, I18n.t("General"), null, () -> push(I18n.t("General"), this::buildGeneral));
        final boolean in = LoginScreen.loggedIn();      // sin sesión: nada que dependa de una cuenta
        if (in) row(R.drawable.ic_account, I18n.t("Cambiar o gestionar cuenta"), null, this::accounts);
        else row(R.drawable.ic_account, I18n.t("Iniciar sesión"), null, act::openLogin);
        if (in) row(R.drawable.ic_family, I18n.t("Centro Familiar"), null, () -> act.openInChrome("https://families.google.com/families"));
        row(R.drawable.ic_translate, I18n.t("Idiomas"), I18n.NAMES[java.util.Arrays.asList(I18n.CODES).indexOf(I18n.lang())], () -> push(I18n.t("Idiomas"), this::buildLang));
        row(R.drawable.ic_timer, I18n.t("Gestión del tiempo"), null, () -> push(I18n.t("Gestión del tiempo"), this::buildTime));
        if (in) row(R.drawable.ic_bell, I18n.t("Notificaciones"), null, () -> push(I18n.t("Notificaciones"), this::buildNotif));
        if (in) row(R.drawable.ic_tag, I18n.t("Compras y suscripciones"), null, () -> { closeAll(); act.loadInBrowse("https://m.youtube.com/paid_memberships"); });
        if (in) row(R.drawable.ic_card, I18n.t("Facturación y pagos"), null, () -> act.openInChrome("https://payments.google.com/"));
        if (in) row(R.drawable.ic_history, I18n.t("Gestionar todo el historial"), null, () -> { closeAll(); act.loadInBrowse("https://m.youtube.com/feed/history"); });
        if (in) row(R.drawable.ic_account, I18n.t("Tus datos en YouTxuf"), null, () -> act.openInChrome("https://myaccount.google.com/yourdata/youtube"));
        row(R.drawable.ic_shield, I18n.t("Privacidad"), null, () -> push(I18n.t("Privacidad"), this::buildPrivacy));
        row(R.drawable.ic_download, I18n.t("Descargas"), null, act::openDownloads);
        head(I18n.t("Preferencias de vídeo y audio"));
        row(R.drawable.ic_quality, I18n.t("Calidad"), null, () -> push(I18n.t("Calidad"), this::buildQuality));
        row(R.drawable.ic_play, I18n.t("Reproducción"), null, () -> push(I18n.t("Reproducción"), this::buildPlayback));
        row(R.drawable.ic_cc, I18n.t("Subtítulos"), null, () -> {
            try { act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_CAPTIONING_SETTINGS)); } catch (Exception e) { act.appSnack(I18n.t("Este móvil no lo permite")); }
        });
        row(R.drawable.ic_tune, I18n.t("Ahorro de datos"), null, () -> push(I18n.t("Ahorro de datos"), this::buildData));
        row(R.drawable.ic_access, I18n.t("Accesibilidad"), null, () -> push(I18n.t("Accesibilidad"), this::buildAccess));
        row(R.drawable.ic_tv, I18n.t("Ver en la televisión"), null, () -> push(I18n.t("Ver en la televisión"), this::buildTv));
        head(I18n.t("Aplicación"));
        row(R.drawable.ic_skip, I18n.t("Saltar patrocinios"), sbDesc(MainActivity.sbMode()), this::chooseSb);
        toggle(R.drawable.ic_stat, I18n.t("Ver los «No me gusta»"), I18n.t("Muestra cuántos hay, junto al botón (Return YouTube Dislike)"),
                App.prefs.getBoolean("dislikesOn", true), v -> App.prefs.edit().putBoolean("dislikesOn", v).apply());
        row(R.drawable.ic_logo, I18n.t("Animación de entrada"), MainActivity.splashName(App.prefs.getInt("splashAnim", 6)),
                () -> { act.showSplashChooser(); });
        row(R.drawable.ic_logo, I18n.t("Ver la bienvenida"), I18n.t("Los pasos de la primera vez: enlaces, avisos…"), () -> { close(); act.openWelcome(); });
        { int ls = act.linkState();
          row(R.drawable.ic_open, I18n.t("Enlaces de YouTube"), ls == MainActivity.LINKS_OK ? I18n.t("Correcto: los enlaces de otras apps se abren en YouTxuf")
                : ls == MainActivity.LINKS_OFFICIAL ? I18n.t("Falta un paso: se los queda la app oficial de YouTube")
                : ls == MainActivity.LINKS_ASK ? I18n.t("Falta un paso: Android pregunta con qué app abrirlos")
                : I18n.t("Falta activarlo: toca para ver los pasos"), () -> push(I18n.t("Enlaces de YouTube"), linksBuilder)); }
        row(R.drawable.ic_shield, I18n.t("Actualizaciones"), updateSummary(), () -> push(I18n.t("Actualizaciones"), this::buildUpdate));
        row(R.drawable.ic_shield, I18n.t("Cambios de YouTube para YouTxuf"), healthSummary(), () -> push(I18n.t("Cambios de YouTube para YouTxuf"), this::buildHealth));
        row(R.drawable.ic_upload, I18n.t("Copia de seguridad de los ajustes"), I18n.t("Guardarlos en un archivo o recuperarlos"), () ->
                choose(I18n.t("Copia de seguridad"), new String[]{I18n.t("Guardar los ajustes en un archivo"), I18n.t("Restaurar desde un archivo")}, new String[]{"save", "open"}, "",
                        k -> { if ("save".equals(k)) act.backupSave(); else act.backupOpen(); }));
        toggle(R.drawable.ic_stat, I18n.t("Comentarios con corazón al lado"), I18n.t("Diseño nuevo de los comentarios. Si algo se ve mal, apágalo y vuelven a verse como en YouTube"),
                App.prefs.getBoolean("comments5", true), v -> App.prefs.edit().putBoolean("comments5", v).apply());
        toggle(R.drawable.ic_settings, I18n.t("Botón de diagnóstico"), I18n.t("Botón verde flotante que abre la ventana de errores"),
                DebugPanel.on(), v -> { if (act.dbg != null) act.dbg.setButtonVisible(v); });
        head(I18n.t("Ayuda y políticas"));
        row(R.drawable.ic_help, I18n.t("Ayuda"), null, () -> act.openInChrome("https://support.google.com/youtube/?hl=" + I18n.hl()));
        row(R.drawable.ic_doc, I18n.t("Términos del Servicio de YouTube"), null, () -> act.openInChrome("https://www.youtube.com/t/terms?hl=" + I18n.hl()));
        row(R.drawable.ic_info, I18n.t("Información"), null, () -> push(I18n.t("Información"), this::buildAbout));
    }

    /** «Cuentas»: la de ahora, las que has usado, añadir, gestionar y cerrar sesión. */
    private void accounts() {
        java.util.List<String> k = LoginScreen.known();
        String[] names = new String[k.size() + 3];
        String[] keys = new String[names.length];
        int i = 0;
        for (String e : k) { names[i] = e; keys[i] = "acc:" + e; i++; }
        names[i] = I18n.t("Añadir cuenta"); keys[i++] = "add";
        names[i] = I18n.t("Gestionar tu cuenta de Google"); keys[i++] = "manage";
        names[i] = LoginScreen.loggedIn() ? I18n.t("Cerrar sesión") : I18n.t("Iniciar sesión"); keys[i] = "out";
        choose(I18n.t("Cuentas"), names, keys, k.isEmpty() || !LoginScreen.loggedIn() ? "" : "acc:" + k.get(0), key -> {
            if ("manage".equals(key)) act.openInChrome("https://myaccount.google.com/");
            else act.openLogin();
        });
    }

    private void buildQuality() {
        TextView t = text(I18n.t("Elige la calidad de reproducción predeterminada para todos los vídeos. Puedes cambiarla en cada vídeo desde los ajustes del reproductor."), 13, Th.c(0xFFAAAAAA), false);
        t.setPadding(dp(20), dp(8), dp(20), dp(4));
        list.addView(t);
        String[] names = {I18n.t("Automática (recomendado)"), I18n.t("Mayor calidad de imagen"), I18n.t("Ahorro de datos")};
        String[] subs = {I18n.t("Se ajusta para ofrecerte la mejor experiencia según tu situación"), I18n.t("Se consumen más datos"), I18n.t("La calidad de imagen es menor")};
        String[] keys = {"auto", "high", "saver"};
        head(I18n.t("Calidad de vídeo en redes móviles"));
        radios(names, subs, keys, App.prefs.getString("qMobile", "auto"), k -> App.prefs.edit().putString("qMobile", k).apply());
        head(I18n.t("Calidad de vídeo con Wi-Fi"));
        radios(names, subs, keys, App.prefs.getString("qWifi", "auto"), k -> App.prefs.edit().putString("qWifi", k).apply());
        head(I18n.t("Avanzado"));
        row(0, I18n.t("Calidad concreta"), MainActivity.qName(App.prefs.getString("quality", "auto")) + I18n.t(" · si eliges una, manda sobre lo de arriba"), this::chooseQuality);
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
        toggle(0, I18n.t("Reproducción automática"), I18n.t("Al terminar un vídeo, empieza el siguiente"), act.autoplayOn(), act::setAutoplay);
        toggle(0, I18n.t("Seguir donde lo dejaste"), I18n.t("Los vídeos largos empiezan en el minuto en el que los cerraste"),
                App.prefs.getBoolean("resumeOn", true), v -> App.prefs.edit().putBoolean("resumeOn", v).apply());
        row(0, I18n.t("Olvidar los minutos guardados"), I18n.t("Todos los vídeos volverán a empezar desde el principio"), () -> {
            App.prefs.edit().remove("resume").remove("resumeLocal").apply();
            act.appSnack(I18n.t("Minutos guardados borrados"));
        });
        row(0, I18n.t("Reproducción en feeds"), feedDesc(App.prefs.getString("feedPlay", "on")), () ->
                choose(I18n.t("Reproducción en feeds"), new String[]{I18n.t("Siempre activada"), I18n.t("Solo con Wi-Fi"), I18n.t("Desactivada")}, new String[]{"on", "wifi", "off"},
                        App.prefs.getString("feedPlay", "on"), k -> App.prefs.edit().putString("feedPlay", k).apply()));
        toggle(0, I18n.t("Rotar Shorts"), I18n.t("Permite ver Shorts en horizontal al girar el móvil"),
                App.prefs.getBoolean("rotateShorts", false), v -> App.prefs.edit().putBoolean("rotateShorts", v).apply());
        int dt = App.prefs.getInt("dtSeek", 10);
        row(0, I18n.t("Doble toque para avanzar o retroceder"), dt + " segundos", () ->
                choose(I18n.t("Doble toque para avanzar o retroceder"), new String[]{I18n.t("5 segundos"), I18n.t("10 segundos"), I18n.t("15 segundos"), I18n.t("20 segundos"), I18n.t("30 segundos"), I18n.t("60 segundos")},
                        new String[]{"5", "10", "15", "20", "30", "60"}, String.valueOf(dt), k -> App.prefs.edit().putInt("dtSeek", Integer.parseInt(k)).apply()));
        toggle(0, I18n.t("Fila «Seguir viendo» en Inicio"), I18n.t("Los vídeos que dejaste a medias, para retomarlos"),
                App.prefs.getBoolean("resumeRow", true), v -> App.prefs.edit().putBoolean("resumeRow", v).apply());
        toggle(0, I18n.t("Resumen al mantener pulsado"), I18n.t("Mantén el dedo sobre un vídeo de una lista para ver un resumen de 10 segundos"),
                App.prefs.getBoolean("holdSummary", true), v -> App.prefs.edit().putBoolean("holdSummary", v).apply());
        toggle(0, I18n.t("Deslizar para buscar"), I18n.t("Arrastra el dedo en horizontal sobre el vídeo para avanzar o retroceder"),
                App.prefs.getBoolean("swipeSeek", true), v -> App.prefs.edit().putBoolean("swipeSeek", v).apply());
        toggle(0, I18n.t("Traducir los subtítulos al español"), I18n.t("Si el vídeo no los tiene en español, se usa la traducción automática de YouTube"),
                App.prefs.getBoolean("capTranslate", true), v -> App.prefs.edit().putBoolean("capTranslate", v).apply());
        toggle(0, I18n.t("Ampliar para ajustar a la pantalla"), I18n.t("Ampliar siempre los vídeos para que se ajusten a la pantalla completa"),
                "cover".equals(App.prefs.getString("fit", "contain")), v -> App.prefs.edit().putString("fit", v ? "cover" : "contain").apply());
        toggle(0, I18n.t("Imagen en imagen"), I18n.t("Si tocas el botón de inicio mientras ves un vídeo, este seguirá reproduciéndose en un reproductor en miniatura encima del resto de aplicaciones"),
                App.prefs.getBoolean("pipOn", true), v -> App.prefs.edit().putBoolean("pipOn", v).apply());
        row(0, I18n.t("Saltar patrocinios"), sbDesc(MainActivity.sbMode()), this::chooseSb);
    }

    private void buildAccess() {
        long h = App.prefs.getLong("ctrlHide", 3000);
        String hn = h == 0 ? I18n.t("Nunca") : (h / 1000) + " segundos";
        row(0, I18n.t("Ocultar controles del reproductor"), hn, () ->
                choose(I18n.t("Ocultar controles del reproductor"), new String[]{I18n.t("3 segundos"), I18n.t("5 segundos"), I18n.t("10 segundos"), I18n.t("30 segundos"), I18n.t("Nunca")},
                        new String[]{"3000", "5000", "10000", "30000", "0"}, String.valueOf(h), k -> App.prefs.edit().putLong("ctrlHide", Long.parseLong(k)).apply()));
        row(0, I18n.t("Ajustes de accesibilidad de Android"), I18n.t("Tamaño del texto, lector de pantalla y más"), () -> {
            try { act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Exception e) { act.appSnack(I18n.t("Este móvil no lo permite")); }
        });
    }

    private void buildTv() {
        row(0, I18n.t("Iniciar sesión en la tele"), I18n.t("Escanea el QR que sale en YouTxuf TV (o en YouTube de la tele) o escribe su código, y tu cuenta entra sola"), () -> { close(); act.openTvLogin(null); });
        row(0, I18n.t("Enviar a una tele de tu casa"), I18n.t("Usa el botón de enviar (Chromecast) del reproductor cuando la tele y el móvil estén en la misma Wi-Fi"), () -> act.appSnack(I18n.t("Abre un vídeo y toca el botón de enviar")));
        row(0, I18n.t("Vincular con código de TV"), I18n.t("Otra forma de conectar: introduce el código que aparece en la app de YouTube de la tele"), () -> act.openInChrome("https://www.youtube.com/pair"));
    }

    // ------------------------------------------------------------------ «Cambios de YouTube para YouTxuf»
    private String updateSummary() {
        return Updater.available() ? I18n.t("Hay una versión nueva: ") + Updater.latest() : I18n.t("Tienes la última versión") + " (" + Updater.current() + ")";
    }

    /** Actualizaciones: la versión instalada, la última publicada y un botón para descargarla. Nada se instala solo. */
    private void buildUpdate() {
        para(I18n.t("YouTxuf mira una vez al día si hay una versión nueva publicada. No descarga ni instala nada por su cuenta."), Th.c(0xFFCCCCCC), 14, 10);
        head(I18n.t("Tu versión"));
        statusRow("YouTxuf " + Updater.current(), Updater.available() ? I18n.t("Hay una versión nueva: ") + Updater.latest() : I18n.t("Tienes la última versión"), Updater.available() ? 0xFFFFB300 : 0xFF2BA640);
        if (Updater.available()) {
            head(I18n.t("Versión nueva") + " · " + Updater.latest());
            if (!Updater.notes().isEmpty()) para(Updater.notes(), Th.c(0xFFAAAAAA), 13.5f, 8);
            row(0, I18n.t("Descargar la versión nueva"), I18n.t("Se abre en el navegador; al terminar, toca el archivo para instalarla encima"), () -> act.openInChrome(Updater.url()));
            row(0, I18n.t("Ver la página de la versión"), null, () -> act.openInChrome(Updater.page()));
        }
        head(I18n.t("Comprobar"));
        String when = Updater.checked() == 0 ? I18n.t("Todavía no se ha comprobado") : (Updater.failed() ? I18n.t("No se pudo comprobar la última vez · ") : I18n.t("Última comprobación: ")) + Health.ago(Updater.checked());
        row(0, I18n.t("Buscar ahora"), when, () -> {
            act.appSnack(I18n.t("Buscando una versión nueva…"));
            Updater.check(true, () -> act.runOnUiThread(() -> {
                act.appSnack(Updater.failed() ? I18n.t("No se ha podido comprobar. Revisa la conexión.") : Updater.available() ? I18n.t("Hay una versión nueva: ") + Updater.latest() : I18n.t("Tienes la última versión"));
                refresh();
            }));
        });
    }

    private String healthSummary() {
        int bad = 0, ok = 0;
        for (String[] c : Health.CHECKS) { org.json.JSONObject o = Health.get(c[0]); if (o == null) continue; if (o.optBoolean("ok", true)) ok++; else bad++; }
        if (bad > 0) return bad == 1 ? I18n.t("Ahora mismo falla 1 cosa") : I18n.t("Ahora mismo fallan ") + bad + " cosas";
        return ok > 0 ? I18n.t("Todo lo comprobado funciona") : I18n.t("Todavía no se ha comprobado nada");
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
        para(I18n.t("YouTxuf funciona encima de la web de YouTube para móviles: usa sus páginas, su reproductor y sus datos, y los cambia para quitar anuncios y darles otro diseño. ")
                + I18n.t("Cuando YouTube cambia su web (lo hace a menudo y sin avisar), alguna de esas piezas puede dejar de encajar.\n\n")
                + I18n.t("Mientras usas la app, YouTxuf comprueba en silencio cada pieza al pasar por ella. Aquí ves cómo está cada una y lo que ha cambiado. ")
                + I18n.t("No hay avisos ni notificaciones: solo se consulta aquí."), Th.c(0xFFCCCCCC), 14, 10);

        head(I18n.t("Ahora mismo"));
        int bad = 0;
        for (String[] c : Health.CHECKS) {
            org.json.JSONObject o = Health.get(c[0]);
            if (o == null) { statusRow(c[1], I18n.t("Sin comprobar todavía: se comprueba al usar esa parte · ") + c[2], Th.c(0xFF717171)); continue; }
            boolean ok = o.optBoolean("ok", true);
            String det = o.optString("detail", "");
            if (ok) statusRow(c[1], I18n.t("Funciona · comprobado ") + Health.ago(o.optLong("checked")), 0xFF2BA640);
            else { bad++; statusRow(c[1], I18n.t("Falla desde ") + Health.ago(o.optLong("since")) + (det.isEmpty() ? "" : ": " + det) + " · " + c[2], 0xFFFF4E45); }
        }
        if (bad > 0) para(I18n.t("Lo que falla suele arreglarse con una versión nueva de YouTxuf. Si algo de esta lista no te funciona, cuéntalo con lo que pone aquí."), Th.c(0xFFAAAAAA), 13, 8);

        head(I18n.t("Cambios detectados en YouTube"));
        String v = Health.version();
        para(v.isEmpty() ? I18n.t("Todavía no se sabe qué versión de la web de YouTube estás usando.")
                : I18n.t("Versión de la web de YouTube: ") + v + (Health.versionAt() > 0 ? I18n.t(" (vista por primera vez ") + Health.ago(Health.versionAt()) + ")" : "")
                + I18n.t(". YouTube la cambia cada pocos días; cuando cambia, conviene probar lo de arriba."), Th.c(0xFFAAAAAA), 13, 2);
        org.json.JSONArray h = Health.history();
        if (h.length() == 0) para(I18n.t("Sin cambios todavía."), Th.c(0xFF8A8A8A), 13.5f, 6);
        for (int i = h.length() - 1; i >= 0 && i >= h.length() - 40; i--) {
            org.json.JSONObject e = h.optJSONObject(i); if (e == null) continue;
            String m = e.optString("m", "");
            int col = m.startsWith(I18n.t("Ha dejado")) ? 0xFFFF4E45 : m.startsWith(I18n.t("Vuelve")) ? 0xFF2BA640 : 0xFF3EA6FF;
            statusRow(m, Health.when(e.optLong("t")), col);
        }
        if (h.length() > 0) row(0, I18n.t("Borrar el historial"), null, () -> { Health.clearHistory(); refresh(); });

        head(I18n.t("Lo que más suele fallar"));
        String[][] often = {
                {I18n.t("Anuncios"), I18n.t("YouTube cambia a menudo cómo manda los anuncios para que no se puedan quitar. Es lo primero que conviene probar tras una actualización: si ves un anuncio, es esto.")},
                {I18n.t("Reproductor"), I18n.t("El reproductor de YouTube que usa la app cambia sus funciones internas (pausar, buscar, calidad). Si un vídeo no arranca, no deja pasar de segundo o no cambia de calidad, suele ser esto.")},
                {I18n.t("Comentarios y menús"), I18n.t("La app reconoce los comentarios y los menús por los nombres internos de la web. YouTube los renombra a veces y entonces el diseño propio deja de aplicarse o el corazón no da el «Me gusta».")},
                {I18n.t("Datos internos"), I18n.t("«Me gusta», «Guardar», el vídeo siguiente, el Mix y las fechas usan la misma conexión interna con YouTube. Si cambia la forma de sus respuestas, fallan varias cosas a la vez.")},
                {I18n.t("Diseño de las páginas"), I18n.t("Cabeceras de listas, página del vídeo e Inicio: si YouTube reorganiza la página, la app puede no encontrar dónde poner lo suyo y se ve la versión de YouTube.")},
        };
        for (String[] o : often) statusRow(o[0], o[1], Th.c(0xFF8A8A8A));
    }

    private void buildAbout() {
        row(0, I18n.t("Política de Privacidad de Google"), I18n.t("Consulta la Política de Privacidad para móviles"), () -> act.openInChrome("https://policies.google.com/privacy?hl=" + I18n.hl()));
        row(0, I18n.t("Licencias de software libre"), "NewPipe Extractor (GPLv3), listas de filtros de EasyList y uBlock, Return YouTube Dislike, SponsorBlock", () -> { });
        String ver = "";
        try { ver = act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName; } catch (Exception ignored) { }
        row(0, I18n.t("Versión de la aplicación"), ver, () -> { });
    }

    private void buildGeneral() {
        row(0, I18n.t("Aspecto"), Th.light ? I18n.t("Tema claro") : I18n.t("Tema oscuro"), () ->
                choose(I18n.t("Aspecto"), new String[]{I18n.t("Tema oscuro"), I18n.t("Tema claro")}, new String[]{"dark", "light"}, Th.light ? "light" : "dark", k -> act.setThemeChoice(k)));
        toggle(0, I18n.t("Ofrecer abrir el enlace copiado"), I18n.t("Si al entrar tienes copiado un enlace de YouTube, sale un aviso para abrirlo"),
                App.prefs.getBoolean("clipOffer", true), v -> App.prefs.edit().putBoolean("clipOffer", v).apply());
        toggle(0, I18n.t("Rotar Shorts"), I18n.t("Permite ver Shorts en horizontal al girar el móvil si no tienes el giro bloqueado"),
                App.prefs.getBoolean("rotateShorts", false), v -> App.prefs.edit().putBoolean("rotateShorts", v).apply());
        row(0, I18n.t("Reproducción en feeds"), I18n.t("Elige si quieres que los vídeos se reproduzcan mientras navegas · ") + feedDesc(App.prefs.getString("feedPlay", "on")), () ->
                choose(I18n.t("Reproducción en feeds"), new String[]{I18n.t("Siempre activada"), I18n.t("Solo con Wi-Fi"), I18n.t("Desactivada")}, new String[]{"on", "wifi", "off"},
                        App.prefs.getString("feedPlay", "on"), k -> App.prefs.edit().putString("feedPlay", k).apply()));
        row(0, I18n.t("Idioma de la búsqueda por voz"), langName(App.prefs.getString("voiceLang", "es-ES")), () -> push(I18n.t("Idiomas"), this::buildLang));
        toggle(0, I18n.t("Modo Restringido"), I18n.t("Ayuda a ocultar vídeos que pueden no ser aptos para menores. Ningún filtro es 100 % infalible. Este ajuste solo se aplica en esta aplicación"),
                act.restrictedOn(), act::setRestricted);
    }

    static String langName(String k) {
        switch (k) {
            case "eu-ES": return I18n.t("Euskera");
            case "ca-ES": return I18n.t("Catalán");
            case "gl-ES": return I18n.t("Gallego");
            case "en-US": return I18n.t("Inglés (Estados Unidos)");
            case "en-GB": return I18n.t("Inglés (Reino Unido)");
            case "fr-FR": return I18n.t("Francés");
            case "pt-PT": return I18n.t("Portugués");
            case "it-IT": return I18n.t("Italiano");
            case "de-DE": return I18n.t("Alemán");
            default: return I18n.t("Español (España)");
        }
    }

    static String feedDesc(String k) {
        switch (k) {
            case "wifi": return I18n.t("Solo con Wi-Fi");
            case "off": return I18n.t("Desactivada");
            default: return I18n.t("Siempre activada");
        }
    }

    private void buildLang() {
        String[] keys = {"es-ES", "eu-ES", "ca-ES", "gl-ES", "en-US", "en-GB", "fr-FR", "pt-PT", "it-IT", "de-DE"};
        String[] names = {I18n.t("Español (España)"), I18n.t("Euskera"), I18n.t("Catalán"), I18n.t("Gallego"), I18n.t("Inglés (Estados Unidos)"), I18n.t("Inglés (Reino Unido)"), I18n.t("Francés"), I18n.t("Portugués"), I18n.t("Italiano"), I18n.t("Alemán")};
        String cur = App.prefs.getString("voiceLang", "es-ES");
        String curN = names[0];
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) curN = names[i];
        String appL = I18n.NAMES[java.util.Arrays.asList(I18n.CODES).indexOf(I18n.lang())];
        row(0, I18n.t("Idioma de la app"), appL + " · " + I18n.t("Idioma de la app y de YouTube"), () -> choose(I18n.t("Idioma de la app"), I18n.NAMES, I18n.CODES, I18n.lang(), k -> act.setAppLang(k)));
        row(0, I18n.t("Idioma de la búsqueda por voz"), curN, () -> choose(I18n.t("Idioma de la búsqueda por voz"), names, keys, cur, k -> App.prefs.edit().putString("voiceLang", k).apply()));
    }

    private void buildTime() {
        // gráfico de los últimos 7 días, como en la app
        long[] mins = new long[7];
        String[] labels = new String[7];
        String[] dn = {I18n.t("Dom"), I18n.t("Lun"), I18n.t("Mar"), I18n.t("Mié"), I18n.t("Jue"), I18n.t("Vie"), I18n.t("Sáb")};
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
            labels[i] = i == 6 ? I18n.t("Hoy") : dn[c.get(java.util.Calendar.DAY_OF_WEEK) - 1];
            c.add(java.util.Calendar.DAY_OF_YEAR, 1);
        }
        long avg = withData == 0 ? 0 : total / withData / 60000;
        TextView a = text(fmtMin(avg) + I18n.t(" de media al día"), 20, Th.c(0xFFF1F1F1), true);
        a.setPadding(dp(20), dp(12), dp(20), dp(4));
        list.addView(a);
        UsageChart ch = new UsageChart(act, mins, labels);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, dp(180));
        cl.setMargins(dp(20), dp(8), dp(20), dp(8));
        list.addView(ch, cl);
        pair(I18n.t("Hoy"), fmtMin(mins[6]));
        pair(I18n.t("Los últimos 7 días"), fmtMin(total / 60000));
        TextView n = text(I18n.t("Las estadísticas cuentan el tiempo que has tenido abierta esta app en este móvil."), 12, Th.c(0xFF717171), false);
        n.setPadding(dp(20), dp(8), dp(20), 0);
        list.addView(n);
        head(I18n.t("Recordatorios"));
        String bed = App.prefs.getString("bedtime", "");
        row(0, I18n.t("Recibir recordatorio de la hora de dormir"), bed.isEmpty() ? I18n.t("Desactivado") : I18n.t("A las ") + bed, () ->
                choose(I18n.t("Hora de dormir"), new String[]{I18n.t("Desactivado"), "22:00", "22:30", "23:00", "23:30", "00:00", "00:30", "01:00"},
                        new String[]{"", "22:00", "22:30", "23:00", "23:30", "00:00", "00:30", "01:00"}, bed, k -> App.prefs.edit().putString("bedtime", k).remove("bedShown").apply()));
        int b = App.prefs.getInt("breakMin", 0);
        row(0, I18n.t("Recordarme descansar"), b == 0 ? I18n.t("Desactivado") : I18n.t("Cada ") + b + " minutos", () ->
                choose(I18n.t("Recordarme descansar"), new String[]{I18n.t("Desactivado"), I18n.t("Cada 15 minutos"), I18n.t("Cada 30 minutos"), I18n.t("Cada 45 minutos"), I18n.t("Cada hora"), I18n.t("Cada hora y media"), I18n.t("Cada 2 horas")},
                        new String[]{"0", "15", "30", "45", "60", "90", "120"}, String.valueOf(b), k -> { App.prefs.edit().putInt("breakMin", Integer.parseInt(k)).putLong("useMs", 0).apply(); }));
        head(I18n.t("Límites diarios"));
        int sl = App.prefs.getInt("shortsLimit", 0);
        row(0, I18n.t("Límite del feed de Shorts"), sl == 0 ? I18n.t("Define durante cuánto tiempo puedes desplazarte por Shorts cada día") : sl + I18n.t(" minutos al día"), () ->
                choose(I18n.t("Límite del feed de Shorts"), new String[]{I18n.t("Sin límite"), I18n.t("15 minutos"), I18n.t("30 minutos"), I18n.t("45 minutos"), I18n.t("1 hora"), I18n.t("2 horas")},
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
        head(I18n.t("Controles"));
        toggle(0, I18n.t("Avisos de YouTxuf"), I18n.t("Notificaciones nuevas en el móvil, aunque la app esté cerrada"),
                App.prefs.getBoolean("notifOn", true), v -> App.prefs.edit().putBoolean("notifOn", v).apply());
        toggle(0, I18n.t("Desactivar sonidos y vibraciones"), I18n.t("Silenciar las notificaciones de 22:00 a 8:00"),
                App.prefs.getBoolean("nQuiet", false), v -> App.prefs.edit().putBoolean("nQuiet", v).apply());
        head(I18n.t("Actualizaciones"));
        toggle(0, I18n.t("Suscripciones"), I18n.t("Notificarme sobre actividad relacionada con los canales a los que me he suscrito"),
                App.prefs.getBoolean("nSubs", true), v -> App.prefs.edit().putBoolean("nSubs", v).apply());
        head(I18n.t("Recomendaciones para ti"));
        toggle(0, I18n.t("Vídeos recomendados"), I18n.t("Notificarme sobre vídeos que podrían gustarme según lo que he visto"),
                App.prefs.getBoolean("nRecos", true), v -> App.prefs.edit().putBoolean("nRecos", v).apply());
        head(I18n.t("Social"));
        toggle(0, I18n.t("Actividad en mis comentarios"), I18n.t("Notificarme sobre respuestas, Me gusta y otro tipo de actividad en mis comentarios"),
                App.prefs.getBoolean("nComments", true), v -> App.prefs.edit().putBoolean("nComments", v).apply());
        toggle(0, I18n.t("Menciones"), I18n.t("Notificarme cuando alguien mencione mi canal"),
                App.prefs.getBoolean("nMentions", true), v -> App.prefs.edit().putBoolean("nMentions", v).apply());
        head("Android");
        row(0, I18n.t("Ajustes de notificaciones de Android"), I18n.t("Sonido, vibración y estilo de los avisos"), () -> {
            try {
                act.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, act.getPackageName()));
            } catch (Exception ignored) { }
        });
    }

    private void buildData() {
        toggle(0, I18n.t("Modo de ahorro de datos"), I18n.t("Con datos móviles, los vídeos se ven como mucho a 480p"),
                App.prefs.getBoolean("dataSaver", false), v -> App.prefs.edit().putBoolean("dataSaver", v).apply());
        toggle(0, I18n.t("Menos datos cuando no hay imagen"), I18n.t("En «Solo audio», con la app en segundo plano o con la pantalla apagada, los vídeos siguientes se piden a la calidad mínima (144p)"),
                App.prefs.getBoolean("audioSaver", true), v -> App.prefs.edit().putBoolean("audioSaver", v).apply());
        toggle(0, I18n.t("Bajar también el vídeo que está sonando"), I18n.t("Ahorra desde el primer momento, pero el sonido se corta un instante al quitar y al volver a poner la imagen"),
                App.prefs.getBoolean("audioSaverNow", false), v -> App.prefs.edit().putBoolean("audioSaverNow", v).apply());
        head(I18n.t("Configuración predeterminada"));
        toggle(0, I18n.t("Reproducción en feeds solo con Wi-Fi"), I18n.t("Los vídeos de Inicio no empiezan solos con datos móviles"),
                "wifi".equals(App.prefs.getString("feedPlay", "on")), v -> App.prefs.edit().putString("feedPlay", v ? "wifi" : "on").apply());
        toggle(0, I18n.t("Descargar solo con Wi-Fi"), I18n.t("Las descargas esperan a tener Wi-Fi"),
                App.prefs.getBoolean("dlWifi", false), v -> App.prefs.edit().putBoolean("dlWifi", v).apply());
    }

    private void buildPrivacy() {
        row(0, I18n.t("Borrar el historial de búsquedas"), I18n.t("Las búsquedas guardadas en la app"), () -> {
            App.prefs.edit().remove("searchHist").apply();
            act.appSnack(I18n.t("Historial de búsquedas borrado"));
        });
        if (LoginScreen.loggedIn()) row(0, I18n.t("Historial de YouTxuf"), I18n.t("Lo que has visto, en tu cuenta"), () -> { closeAll(); act.loadInBrowse("https://m.youtube.com/feed/history"); });
    }

    static String sbDesc(String m) {
        switch (m) {
            case "auto": return I18n.t("Automático: se saltan solos");
            case "off": return I18n.t("Desactivado");
            default: return I18n.t("Con botón: tú decides si lo saltas");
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
        choose(I18n.t("Calidad predeterminada"), names, keys, App.prefs.getString("quality", "auto"),
                k -> App.prefs.edit().putString("quality", k).apply());
    }

    private void chooseSb() {
        String[] keys = {"btn", "auto", "off"};
        String[] names = {I18n.t("Con botón (tú decides)"), I18n.t("Automático"), I18n.t("Desactivado")};
        choose(I18n.t("Saltar patrocinios"), names, keys, MainActivity.sbMode(), k -> App.prefs.edit().putString("sbMode", k).apply());
    }
}
