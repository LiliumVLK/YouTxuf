package eus.garbi;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * «Cambios de YouTube para YouTxuf»: la app va comprobando, mientras se usa, las piezas de la web de YouTube de las
 * que depende. Aquí se guarda cómo está cada una (funciona / falla / sin comprobar) y un historial de cambios:
 * nuevas versiones de la web de YouTube y piezas que dejan de funcionar o vuelven a hacerlo.
 * No avisa de nada: solo se consulta en Ajustes.
 */
final class Health {
    private Health() { }

    /** Clave, nombre, para qué sirve. En el orden en que se enseñan. */
    static final String[][] CHECKS = {
            {"ads", I18n.t("Bloqueo de anuncios"), I18n.t("Quitar los anuncios de los vídeos y los Shorts.")},
            {"player", I18n.t("Reproductor de vídeo"), I18n.t("El reproductor propio de YouTxuf (el de YouTube incrustado, manejado por la app).")},
            {"api", I18n.t("Conexión interna con YouTube"), I18n.t("La usan «Me gusta», «Guardar», el vídeo siguiente, el Mix de música y la fecha de subida.")},
            {"nextVideo", I18n.t("Vídeo siguiente, listas y Mix"), I18n.t("Saber qué vídeo viene después (de una lista, del Mix o de la reproducción automática).")},
            {"quality", I18n.t("Elección de calidad"), I18n.t("Poner la calidad más alta posible y cambiarla.")},
            {"feed", I18n.t("Inicio"), I18n.t("La lista de vídeos de Inicio.")},
            {"watchHead", I18n.t("Página del vídeo"), I18n.t("El título, el canal y los botones propios bajo el reproductor.")},
            {"dates", I18n.t("Fecha de subida"), I18n.t("El «hace 2 días» bajo el título del vídeo.")},
            {"comments", I18n.t("Diseño de los comentarios"), I18n.t("El diseño propio (corazón al lado, «Responder», respuestas al tocar).")},
            {"commentMenu", I18n.t("Corazón y «Responder» en los comentarios"), I18n.t("La app pulsa por ti la opción del menú de YouTube de cada comentario.")},
            {"commentEdit", I18n.t("Editar tus comentarios"), I18n.t("La opción «Editar» que la app añade al menú de tus comentarios.")},
            {"commentGif", I18n.t("GIF en los comentarios"), I18n.t("Los GIF de los comentarios, que la web del móvil no enseña y la app pide aparte.")},
            {"playlistHead", I18n.t("Cabecera de las listas"), I18n.t("La cabecera propia de «Ver más tarde», «Vídeos que me gustan» y tus listas.")},
            {"shortsMenu", I18n.t("Menú de los Shorts"), I18n.t("Las filas «Descargar» y «Calidad» que la app añade al menú de un Short.")},
    };

    static String name(String key) {
        for (String[] c : CHECKS) if (c[0].equals(key)) return c[1];
        return key;
    }

    private static JSONObject state() {
        try { return new JSONObject(App.prefs.getString("healthState", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    static JSONArray history() {
        try { return new JSONArray(App.prefs.getString("healthLog", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private static void log(JSONArray h, String text) {
        try {
            h.put(new JSONObject().put("t", System.currentTimeMillis()).put("m", text));
            while (h.length() > 60) h.remove(0);
        } catch (Exception ignored) { }
    }

    /** Lo que manda la página. «version» es la versión de la web de YouTube (no es una comprobación). */
    static synchronized void report(String key, boolean ok, String detail) {
        if (key == null || key.length() > 40) return;
        if (detail == null) detail = "";
        if (detail.length() > 200) detail = detail.substring(0, 200);
        long now = System.currentTimeMillis();
        JSONObject st = state();
        JSONArray h = history();
        boolean logChanged = false;
        try {
            if ("version".equals(key)) {
                String old = st.optString("_version", "");
                if (!detail.isEmpty() && !detail.equals(old)) {
                    if (!old.isEmpty()) { log(h, I18n.t("YouTube ha actualizado su web: versión ") + old + " → " + detail); logChanged = true; }
                    st.put("_version", detail);
                    st.put("_versionAt", now);
                }
            } else {
                JSONObject o = st.optJSONObject(key);
                if (o == null) o = new JSONObject();
                boolean had = o.has("ok"), was = o.optBoolean("ok", true);
                o.put("checked", now);
                o.put("detail", detail);
                if (!had || was != ok) {
                    o.put("ok", ok);
                    o.put("since", now);
                    // al historial solo los cambios de verdad (no la primera comprobación si todo va bien)
                    if (had || !ok) {
                        log(h, (ok ? I18n.t("Vuelve a funcionar: ") : I18n.t("Ha dejado de funcionar: ")) + name(key) + (ok || detail.isEmpty() ? "" : " (" + detail + ")"));
                        logChanged = true;
                    }
                }
                st.put(key, o);
            }
        } catch (Exception ignored) { }
        android.content.SharedPreferences.Editor ed = App.prefs.edit().putString("healthState", st.toString());
        if (logChanged) ed.putString("healthLog", h.toString());
        ed.apply();
    }

    static JSONObject get(String key) { return state().optJSONObject(key); }

    static String version() { return state().optString("_version", ""); }

    static long versionAt() { return state().optLong("_versionAt", 0); }

    static void clearHistory() { App.prefs.edit().putString("healthLog", "[]").apply(); }

    static String ago(long t) {
        if (t <= 0) return "";
        long s = (System.currentTimeMillis() - t) / 1000;
        if (s < 60) return I18n.t("hace un momento");
        if (s < 3600) return "hace " + (s / 60) + " min";
        if (s < 86400) return "hace " + (s / 3600) + " h";
        long d = s / 86400;
        return "hace " + d + (d == 1 ? I18n.t(" día") : I18n.t(" días"));
    }

    static String when(long t) { return new SimpleDateFormat("d MMM, HH:mm", I18n.locale()).format(new Date(t)); }
}
