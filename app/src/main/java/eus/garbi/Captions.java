package eus.garbi;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Subtítulos de un vídeo convertidos en texto con tiempos (para la transcripción), y capítulos sacados de la descripción. */
final class Captions {
    static final class Cue {
        final double t; final String text;
        Cue(double t, String text) { this.t = t; this.text = text; }
    }

    private Captions() { }

    /** Acepta el formato JSON de YouTube («json3») o WebVTT. */
    static List<Cue> parse(String body) {
        if (body == null) return new ArrayList<>();
        String b = body.trim();
        if (b.startsWith("{")) { try { return json3(b); } catch (Exception e) { return new ArrayList<>(); } }
        return vtt(b);
    }

    private static List<Cue> json3(String b) throws Exception {
        List<Cue> out = new ArrayList<>();
        JsonObject root = JsonParser.object().from(b);
        JsonArray ev = root.getArray("events");
        if (ev == null) return out;
        String last = "";
        for (Object o : ev) {
            if (!(o instanceof JsonObject)) continue;
            JsonObject e = (JsonObject) o;
            JsonArray segs = e.getArray("segs");
            if (segs == null) continue;
            StringBuilder sb = new StringBuilder();
            for (Object s : segs) if (s instanceof JsonObject) { String u = ((JsonObject) s).getString("utf8"); if (u != null) sb.append(u); }
            String t = clean(sb.toString());
            if (t.isEmpty() || t.equals(last)) continue;
            last = t;
            out.add(new Cue(e.getDouble("tStartMs", 0) / 1000.0, t));
        }
        return out;
    }

    private static final Pattern TIME = Pattern.compile("(?:(\\d+):)?(\\d{1,2}):(\\d{2})[.,](\\d{3})\\s*-->");

    private static List<Cue> vtt(String b) {
        List<Cue> out = new ArrayList<>();
        String[] lines = b.split("\\r?\\n");
        String last = "";
        for (int i = 0; i < lines.length; i++) {
            Matcher m = TIME.matcher(lines[i]);
            if (!m.find()) continue;
            double t = (m.group(1) == null ? 0 : Integer.parseInt(m.group(1))) * 3600 + Integer.parseInt(m.group(2)) * 60 + Integer.parseInt(m.group(3)) + Integer.parseInt(m.group(4)) / 1000.0;
            // los subtítulos automáticos repiten la línea anterior en cada bloque: solo se guarda lo nuevo
            for (i++; i < lines.length && !lines[i].trim().isEmpty(); i++) {
                String x = clean(lines[i].replaceAll("<[^>]*>", ""));
                if (x.isEmpty() || x.equals(last)) continue;
                last = x;
                out.add(new Cue(t, x));
            }
        }
        return out;
    }

    private static String clean(String s) {
        return s.replace('\n', ' ').replace("​", "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
                .replace("&#39;", "'").replace("&quot;", "\"").replaceAll("\\s+", " ").trim();
    }

    /** Junta las frases cortas en párrafos de unos segundos, para que la lista no sea eterna. */
    static List<Cue> group(List<Cue> in, int maxChars, double maxSecs) {
        List<Cue> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        double start = 0;
        for (Cue c : in) {
            if (sb.length() > 0 && (sb.length() + c.text.length() > maxChars || c.t - start > maxSecs)) { out.add(new Cue(start, sb.toString())); sb.setLength(0); }
            if (sb.length() == 0) start = c.t; else sb.append(' ');
            sb.append(c.text);
        }
        if (sb.length() > 0) out.add(new Cue(start, sb.toString()));
        return out;
    }

    /** Minúsculas y sin acentos, para buscar («cancion» encuentra «canción»). */
    static String norm(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(java.util.Locale.ROOT);
    }

    private static final Pattern STAMP = Pattern.compile("^\\s*[\\[(]?((?:\\d{1,2}:)?\\d{1,2}:\\d{2})[\\])]?\\s*[-–—:|·]*\\s*(.+?)\\s*$");

    /** Capítulos escritos en la descripción («0:00 Intro»); solo valen si hay al menos tres y el primero empieza en 0. */
    static List<Cue> chaptersFromText(String desc) {
        List<Cue> out = new ArrayList<>();
        if (desc == null) return out;
        for (String line : desc.split("\\r?\\n")) {
            Matcher m = STAMP.matcher(line);
            if (!m.find()) continue;
            String[] p = m.group(1).split(":");
            double t = 0;
            for (String x : p) t = t * 60 + Integer.parseInt(x);
            String title = m.group(2).replaceAll("^[-–—:|·\\s]+", "").trim();
            if (title.isEmpty() || title.length() > 120) continue;
            if (!out.isEmpty() && t <= out.get(out.size() - 1).t) continue;
            out.add(new Cue(t, title));
        }
        if (out.size() < 3 || out.get(0).t > 1) out.clear();
        return out;
    }
}
