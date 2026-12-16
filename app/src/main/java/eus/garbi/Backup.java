package eus.garbi;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** Copia de seguridad de los ajustes: todo lo guardado en la app, a un archivo de texto (JSON) y de vuelta. */
final class Backup {
    /** Cosas del momento o de este móvil, que no tiene sentido llevarse a otro. */
    private static final Set<String> SKIP = new HashSet<>(Arrays.asList(
            "ytcfg", "visitorData", "nid", "notifSeen", "lastUpdate", "todayDay", "todayMs", "shortsDay", "shortsMs",
            "askLinksAt", "splashLast", "dbgWH", "dbgWW", "dbgWX", "dbgWY", "dbgX", "dbgY"));

    static String export(SharedPreferences p, String version) throws Exception {
        JSONObject prefs = new JSONObject();
        for (Map.Entry<String, ?> e : p.getAll().entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (v == null || SKIP.contains(k)) continue;
            JSONObject o = new JSONObject();
            if (v instanceof Boolean) o.put("t", "b").put("v", (Boolean) v);
            else if (v instanceof Integer) o.put("t", "i").put("v", (Integer) v);
            else if (v instanceof Long) o.put("t", "l").put("v", (Long) v);
            else if (v instanceof Float) o.put("t", "f").put("v", (double) (Float) v);
            else if (v instanceof String) o.put("t", "s").put("v", (String) v);
            else if (v instanceof Set) { JSONArray a = new JSONArray(); for (Object x : (Set<?>) v) a.put(String.valueOf(x)); o.put("t", "ss").put("v", a); }
            else continue;
            prefs.put(k, o);
        }
        return new JSONObject().put("app", "YouTxuf").put("formato", 1).put("version", version).put("fecha", System.currentTimeMillis()).put("ajustes", prefs).toString(1);
    }

    /** Devuelve cuántos ajustes se han restaurado; lanza una excepción si el archivo no es una copia de YouTxuf. */
    static int restore(String json, SharedPreferences p) throws Exception {
        JSONObject root = new JSONObject(json);
        if (!"YouTxuf".equals(root.optString("app")) || root.optJSONObject("ajustes") == null) throw new IllegalArgumentException("no es una copia de YouTxuf");
        JSONObject prefs = root.getJSONObject("ajustes");
        SharedPreferences.Editor ed = p.edit();
        int n = 0;
        for (Iterator<String> it = prefs.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONObject o = prefs.optJSONObject(k);
            if (o == null || SKIP.contains(k)) continue;
            String t = o.optString("t");
            if ("b".equals(t)) ed.putBoolean(k, o.getBoolean("v"));
            else if ("i".equals(t)) ed.putInt(k, o.getInt("v"));
            else if ("l".equals(t)) ed.putLong(k, o.getLong("v"));
            else if ("f".equals(t)) ed.putFloat(k, (float) o.getDouble("v"));
            else if ("s".equals(t)) ed.putString(k, o.getString("v"));
            else if ("ss".equals(t)) { JSONArray a = o.getJSONArray("v"); Set<String> s = new HashSet<>(); for (int i = 0; i < a.length(); i++) s.add(a.getString(i)); ed.putStringSet(k, s); }
            else continue;
            n++;
        }
        if (!ed.commit()) throw new java.io.IOException("no se pudo guardar");
        return n;
    }

    private Backup() {}
}
