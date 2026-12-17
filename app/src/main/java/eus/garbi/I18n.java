package eus.garbi;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;

import org.json.JSONObject;

/** Idioma de la app. Los textos están escritos en español en el código; t() los cambia por el del idioma elegido. */
final class I18n {
    static final String[] CODES = {"es", "en", "zh", "hi", "fr", "eu"};
    static final String[] NAMES = {"Español", "English", "中文（简体）", "हिन्दी", "Français", "Euskara"};

    static volatile String lang;                 // idioma en uso
    private static HashMap<String, String> map;  // español → idioma en uso (null con español)
    private static String jsMap = "{}";          // lo mismo, solo los textos de la página, en JSON

    private I18n() { }

    /** Idioma guardado, o el del móvil si es uno de los cinco; si no, inglés. */
    static String pick() {
        String p = null;
        try { p = App.prefs.getString("appLang", null); } catch (Exception ignored) { }
        if (p != null) for (String c : CODES) if (c.equals(p)) return p;
        String d = Locale.getDefault().getLanguage();
        for (String c : CODES) if (c.equals(d)) return c;
        return "en";
    }

    static synchronized void load() {
        if (lang != null) return;
        String l = pick();
        HashMap<String, String> m = null;
        String js = "{}";
        if (!"es".equals(l)) {
            try {
                m = new HashMap<>();
                JSONObject o = new JSONObject(read("i18n/" + l + ".json"));
                for (Iterator<String> it = o.keys(); it.hasNext(); ) { String k = it.next(); m.put(k, o.getString(k)); }
                js = read("i18n/" + l + ".js.json");
            } catch (Exception e) { m = null; js = "{}"; }
        }
        map = m; jsMap = js; lang = l;
    }

    private static String read(String name) throws Exception {
        android.content.Context c = App.appCtx;
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        }
    }

    /** Texto en el idioma elegido (el mismo si no hay traducción). */
    static String t(String es) {
        if (es == null) return null;
        if (lang == null) { try { load(); } catch (Exception e) { return es; } }
        HashMap<String, String> m = map;
        if (m == null) return es;
        String r = m.get(es);
        return r != null ? r : es;
    }

    /** Traduce los textos puestos en los diseños (XML) de una vista y de las que tiene dentro. */
    static void apply(android.view.View v) {
        if (v == null || "es".equals(lang())) return;
        if (v instanceof android.widget.TextView) {
            android.widget.TextView tv = (android.widget.TextView) v;
            CharSequence c = tv.getText();
            if (c != null && c.length() > 0) { String r = t(c.toString()); if (!r.contentEquals(c)) tv.setText(r); }
            CharSequence h = tv.getHint();
            if (h != null && h.length() > 0) { String r = t(h.toString()); if (!r.contentEquals(h)) tv.setHint(r); }
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) apply(g.getChildAt(i));
        }
    }

    static String jsMap() { if (lang == null) load(); return jsMap; }
    static String lang() { if (lang == null) load(); return lang; }
    /** Código de idioma para YouTube y Google. */
    static String hl() { String l = lang(); return "zh".equals(l) ? "zh-CN" : l; }
    /** País para las consultas (solo se fuerza España con el español). */
    static String gl() { String l = lang(); return "es".equals(l) || "eu".equals(l) ? "ES" : "fr".equals(l) ? "FR" : "hi".equals(l) ? "IN" : "US"; }
    static Locale locale() { String l = lang(); return "zh".equals(l) ? Locale.SIMPLIFIED_CHINESE : new Locale(l); }
}
