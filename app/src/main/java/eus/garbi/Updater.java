package eus.garbi;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Versiones nuevas: mira la última versión publicada en GitHub (como mucho una vez al día) y la guarda.
 * No descarga ni instala nada por su cuenta: solo lo enseña en Configuración › Actualizaciones.
 */
final class Updater {
    static final String REPO = "LiliumVLK/YouTxuf";
    static final String PAGE = "https://github.com/" + REPO + "/releases/latest";
    private static final long DAY = 20L * 3600 * 1000;
    private static volatile boolean busy;

    private Updater() { }

    static String current() {
        try { return App.appCtx.getPackageManager().getPackageInfo(App.appCtx.getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
    }
    static String latest() { return App.prefs.getString("updTag", ""); }
    static String url() { String u = App.prefs.getString("updUrl", ""); return u.isEmpty() ? PAGE : u; }
    static String page() { String u = App.prefs.getString("updPage", ""); return u.isEmpty() ? PAGE : u; }
    static String notes() { return App.prefs.getString("updNotes", ""); }
    static long checked() { return App.prefs.getLong("updChecked", 0); }
    static boolean failed() { return App.prefs.getBoolean("updErr", false); }

    /** ¿a es una versión posterior a b? (1.10.0 > 1.9.3) */
    static boolean after(String a, String b) {
        String[] x = a.replaceAll("[^0-9.]", "").split("\\."), y = b.replaceAll("[^0-9.]", "").split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = 0, q = 0;
            try { if (i < x.length && !x[i].isEmpty()) p = Integer.parseInt(x[i]); } catch (Exception ignored) { }
            try { if (i < y.length && !y[i].isEmpty()) q = Integer.parseInt(y[i]); } catch (Exception ignored) { }
            if (p != q) return p > q;
        }
        return false;
    }
    static boolean available() { String l = latest(); return !l.isEmpty() && after(l, current()); }

    /** Consulta GitHub en segundo plano. force: aunque se haya mirado hace poco. done: al acabar (en el mismo hilo de la consulta). */
    static void check(boolean force, Runnable done) {
        if (busy) { if (done != null) done.run(); return; }
        if (!force && System.currentTimeMillis() - checked() < DAY) { if (done != null) done.run(); return; }
        busy = true;
        new Thread(() -> {
            boolean ok = false;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPO + "/releases/latest").openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "YouTxuf/" + current());
                if (c.getResponseCode() == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) { char[] b = new char[8192]; int n; while ((n = r.read(b)) > 0) sb.append(b, 0, n); }
                    JSONObject o = new JSONObject(sb.toString());
                    String tag = o.optString("tag_name", "").replaceFirst("^[vV]", ""), apk = "";
                    JSONArray as = o.optJSONArray("assets");
                    if (as != null) for (int i = 0; i < as.length(); i++) {
                        JSONObject a = as.optJSONObject(i);
                        if (a != null && a.optString("name", "").toLowerCase().endsWith(".apk")) { apk = a.optString("browser_download_url", ""); break; }
                    }
                    String notes = o.optString("body", "").trim();
                    if (notes.length() > 1500) notes = notes.substring(0, 1500) + "…";
                    if (!tag.isEmpty()) {
                        App.prefs.edit().putString("updTag", tag).putString("updUrl", apk).putString("updPage", o.optString("html_url", "")).putString("updNotes", notes).apply();
                        ok = true;
                    }
                }
                c.disconnect();
            } catch (Exception ignored) { }
            App.prefs.edit().putLong("updChecked", System.currentTimeMillis()).putBoolean("updErr", !ok).apply();
            busy = false;
            if (done != null) done.run();
        }, "garbi-update").start();
    }
}
