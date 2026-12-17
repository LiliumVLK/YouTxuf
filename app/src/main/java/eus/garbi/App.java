package eus.garbi;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class App extends Application {

    static final String[][] LISTS = {
            {"easylist", "https://easylist.to/easylist/easylist.txt"},
            {"easyprivacy", "https://easylist.to/easylist/easyprivacy.txt"},
            {"easylistspanish", "https://easylist-downloads.adblockplus.org/easylistspanish.txt"},
            {"hosts", "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"},
            {"pgl", "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext"},
    };
    static final long WEEK = 7L * 24 * 3600 * 1000;

    private static volatile FilterEngine engine;
    private static final CountDownLatch firstLoad = new CountDownLatch(1);
    static final AtomicLong total = new AtomicLong();
    public static SharedPreferences prefs;
    public static android.content.Context appCtx;

    @Override
    public void onCreate() {
        super.onCreate();
        appCtx = this;
        prefs = getSharedPreferences("garbi", MODE_PRIVATE);
        // proceso auxiliar del reinicio (RestartActivity): no carga nada más
        try {
            String pn = android.os.Build.VERSION.SDK_INT >= 28 ? getProcessName() : "";
            if (pn != null && pn.endsWith(":restart")) return;
        } catch (Throwable ignored) { }
        I18n.load();
        Th.init();
        total.set(prefs.getLong("total", 0));
        if (prefs.getLong("lastUpdate", 0) == 0) prefs.edit().putLong("lastUpdate", System.currentTimeMillis()).apply();
        final Context ctx = this;
        new Thread(() -> {
            engine = build(ctx);
            firstLoad.countDown();
            if (System.currentTimeMillis() - prefs.getLong("lastUpdate", 0) > WEEK) updateLists(ctx);
        }, "garbi-filters").start();
    }

    static FilterEngine engine() { return engine; }

    static FilterEngine engine(long waitMs) {
        FilterEngine e = engine;
        if (e != null) return e;
        try { firstLoad.await(waitMs, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) { }
        return engine;
    }

    static FilterEngine build(Context c) {
        FilterEngine e = new FilterEngine();
        for (String[] l : LISTS) {
            File f = new File(c.getFilesDir(), "lists/" + l[0] + ".txt");
            try (InputStream in = f.exists() && f.length() > 1000 ? new FileInputStream(f) : c.getAssets().open("lists/" + l[0] + ".txt");
                 BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8), 1 << 16)) {
                e.addList(r);
            } catch (Exception ignored) { }
        }
        for (String rule : prefs.getStringSet("userRules", new HashSet<>())) {
            int k = rule.indexOf("##");
            if (k > 0) e.addUserSelector(rule.substring(0, k), rule.substring(k + 2));
        }
        e.finish();
        return e;
    }

    /** Descarga las listas más recientes y recarga el motor. Devuelve cuántas listas se actualizaron. */
    static int updateLists(Context c) {
        int ok = 0;
        File dir = new File(c.getFilesDir(), "lists");
        dir.mkdirs();
        for (String[] l : LISTS) {
            File tmp = new File(dir, l[0] + ".tmp");
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(l[1]).openConnection();
                con.setConnectTimeout(15000);
                con.setReadTimeout(30000);
                con.setRequestProperty("User-Agent", "Garbi/1.0");
                if (con.getResponseCode() != 200) continue;
                try (InputStream in = con.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[1 << 16];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                if (tmp.length() > 10000 && tmp.renameTo(new File(dir, l[0] + ".txt"))) ok++;
            } catch (Exception ignored) {
            } finally {
                tmp.delete();
            }
        }
        if (ok > 0) {
            engine = build(c);
            prefs.edit().putLong("lastUpdate", System.currentTimeMillis()).apply();
        }
        return ok;
    }

    static void addUserRule(String host, String sel) {
        Set<String> s = new HashSet<>(prefs.getStringSet("userRules", new HashSet<>()));
        s.add(host + "##" + sel);
        prefs.edit().putStringSet("userRules", s).apply();
        FilterEngine e = engine;
        if (e != null) e.addUserSelector(host, sel);
    }

    static int clearUserRules(String host) {
        Set<String> s = new HashSet<>(prefs.getStringSet("userRules", new HashSet<>()));
        int before = s.size();
        s.removeIf(r -> r.startsWith(host + "##"));
        prefs.edit().putStringSet("userRules", s).apply();
        FilterEngine e = engine;
        if (e != null) e.clearUserSelectors(host);
        return before - s.size();
    }

    static int userRuleCount(String host) {
        int n = 0;
        for (String r : prefs.getStringSet("userRules", new HashSet<>())) if (r.startsWith(host + "##")) n++;
        return n;
    }

    static boolean siteDisabled(String host) {
        if (host == null || host.isEmpty()) return false;
        Set<String> s = prefs.getStringSet("disabled", new HashSet<>());
        String h = host;
        while (h != null) {
            if (s.contains(h)) return true;
            int d = h.indexOf('.');
            h = d < 0 ? null : h.substring(d + 1);
        }
        return false;
    }

    static void setSiteDisabled(String host, boolean off) {
        Set<String> s = new HashSet<>(prefs.getStringSet("disabled", new HashSet<>()));
        String base = host.startsWith("www.") ? host.substring(4) : host;
        if (off) s.add(base); else { s.remove(base); s.remove(host); s.remove(FilterEngine.baseDomain(host)); }
        prefs.edit().putStringSet("disabled", s).apply();
    }

    static void saveTotal() { prefs.edit().putLong("total", total.get()).apply(); }
}
