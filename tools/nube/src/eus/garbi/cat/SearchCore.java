package eus.garbi.cat;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** El buscador de discos: cómo se entiende lo que escribe el usuario, cómo se ordenan los resultados y, con el catálogo
 *  del móvil, cómo se consulta y cómo se corrigen las erratas. No depende de Android (se prueba en un ordenador). */
public final class SearchCore {

    /** Consulta a la base del catálogo: cada fila es Long, String, byte[] o null por columna. */
    public interface Q { List<Object[]> rows(String sql, String... args) throws Exception; }

    public static final int T_ALL = 0, T_ALBUM = 1, T_EP = 2, T_SINGLE = 3, T_LIVE = 4, T_COMP = 5;
    public static final int S_RELEVANCE = 0, S_KNOWN = 1, S_NEW = 2, S_OLD = 3;

    public static final class Item {
        public String gid, title, artist;
        public int type, sec, year, n;
        public double score;
        public Object ref;      // quien llama puede colgar aquí el dato original
    }

    public static final class Result {
        public final List<Item> items = new ArrayList<>();
        /** {nombre, número de discos} */
        public final List<String[]> artists = new ArrayList<>();
        /** Lo que se ha buscado en realidad, si se ha corregido una errata (si no, null). */
        public String corrected;
    }

    private SearchCore() { }

    public static String norm(String s) {
        if (s == null) return "";
        String t = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return t.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    /** Sin el artículo del principio, para que «Dark Side of the Moon» encuentre «The Dark Side of the Moon». */
    public static String bare(String s) { return s.replaceFirst("^(the|el|la|los|las|les|le|a|an) (?=.)", ""); }

    public static List<String> tokens(String q) {
        List<String> out = new ArrayList<>();
        for (String w : norm(q).split(" ")) if (!w.isEmpty()) out.add(w);
        return out;
    }

    private static String join(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) { if (sb.length() > 0) sb.append(' '); sb.append(s); }
        return sb.toString();
    }

    private static boolean isYear(String t) { return t.length() == 4 && t.compareTo("1900") >= 0 && t.compareTo("2099") <= 0 && t.chars().allMatch(Character::isDigit); }

    // ------------------------------------------------------------------ orden

    /** Puntúa y ordena. {@code prefix}: la última palabra puede estar a medio escribir. */
    public static void rank(List<Item> l, String text, int sort, boolean prefix) {
        List<String> qt = tokens(text);
        String qn = bare(join(qt));
        // quitar repetidos (mismo título, artista y tipo): se queda el que tiene más ediciones
        Map<String, Item> seen = new LinkedHashMap<>();
        for (Item o : l) {
            String k = norm(o.title) + "|" + norm(o.artist) + "|" + o.type + "|" + o.sec;
            Item p = seen.get(k);
            if (p == null || o.n > p.n) seen.put(k, o);
        }
        l.clear();
        l.addAll(seen.values());
        for (Item o : l) {
            String nt = norm(o.title), bt = bare(nt), na = norm(o.artist), ba = bare(na);
            Set<String> at = new HashSet<>(), tt = new HashSet<>();
            Collections.addAll(at, na.split(" "));
            Collections.addAll(tt, nt.split(" "));
            double s = o.score + 30 * Math.log10(Math.max(1, o.n));
            List<String> rest = new ArrayList<>();
            for (String t : qt) if (!at.contains(t)) rest.add(t);
            String restN = bare(join(rest));
            if (bt.equals(qn)) s += 40;                                                         // el título, tal cual
            else if (!rest.isEmpty() && rest.size() < qt.size() && bt.equals(restN)) s += 75;      // «título artista» o «artista título»
            else if (prefix && !rest.isEmpty() && rest.size() < qt.size() && bt.startsWith(restN)) s += 45;
            else if (bt.startsWith(qn)) s += prefix ? 25 : 18;
            else { boolean all = true; for (String t : qt) if (!tt.contains(t)) { all = false; break; } if (all) s += 8; }
            if (ba.equals(qn)) s += 25;                                                         // el artista, tal cual
            if (o.type == 1) s += 12; else if (o.type == 2) s -= 20; else if (o.type != 3) s -= 8;
            if (o.sec != 0) s -= 12;
            o.score = s;
        }
        Collections.sort(l, (x, y) -> {
            if (sort == S_KNOWN && x.n != y.n) return y.n - x.n;
            if (sort == S_NEW || sort == S_OLD) {
                if ((x.year == 0) != (y.year == 0)) return x.year == 0 ? 1 : -1;
                if (x.year != y.year) return sort == S_NEW ? y.year - x.year : x.year - y.year;
            }
            return Double.compare(y.score, x.score);
        });
    }

    /** Distancia entre dos palabras: letras cambiadas, de más, de menos o dos seguidas cruzadas. */
    public static int distance(String a, String b) {
        int n = a.length(), m = b.length();
        if (Math.abs(n - m) > 2) return 3;
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) for (int j = 1; j <= m; j++) {
            int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
            d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + c);
            if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
        }
        return d[n][m];
    }

    // ------------------------------------------------------------------ catálogo del móvil

    private static final String COLS = "a.gid,a.title,a.artist,a.type,a.sec,a.year,a.n";

    private static String typeSql(int type) {
        switch (type) {
            case T_ALBUM: return " AND a.type=1 AND a.sec=0";
            case T_EP: return " AND a.type=3";
            case T_SINGLE: return " AND a.type=2";
            case T_LIVE: return " AND (a.sec & 64)<>0";
            case T_COMP: return " AND (a.sec & 2)<>0";
            default: return "";
        }
    }

    private static String match(List<String> toks, boolean prefix, String col) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < toks.size(); i++) {
            if (sb.length() > 0) sb.append(' ');
            if (col != null) sb.append(col).append(':');
            sb.append(toks.get(i));
            if (prefix && i == toks.size() - 1) sb.append('*');
        }
        return sb.toString();
    }

    private static int num(Object o) { return o instanceof Number ? ((Number) o).intValue() : 0; }

    private static List<Item> fetch(Q q, List<String> toks, int type, boolean prefix, String extra) throws Exception { return fetch(q, toks, type, prefix, extra, false); }

    /** @param top solo entre los discos conocidos (el índice pequeño) */
    private static List<Item> fetch(Q q, List<String> toks, int type, boolean prefix, String extra, boolean top) throws Exception {
        List<Item> out = new ArrayList<>();
        if (toks.isEmpty()) return out;
        String tb = top ? "top" : "album";
        for (Object[] r : q.rows("SELECT " + COLS + " FROM " + tb + " a WHERE a.id IN (SELECT docid FROM " + tb + "_fts WHERE " + tb + "_fts MATCH ?)" + typeSql(type) + extra + " ORDER BY a.n DESC LIMIT 400", match(toks, prefix, null))) {
            Item o = new Item();
            o.gid = CatalogBuilder.uuid((byte[]) r[0]);
            o.title = r[1] == null ? "" : (String) r[1];
            o.artist = r[2] == null ? "" : (String) r[2];
            o.type = num(r[3]); o.sec = num(r[4]); o.year = num(r[5]); o.n = num(r[6]);
            out.add(o);
        }
        return out;
    }

    /** Cuántos discos contienen esa palabra (0 si ninguno; -1 si el catálogo no permite saberlo). */
    private static int docs(Q q, String term) {
        try {
            List<Object[]> r = q.rows("SELECT documents FROM album_terms WHERE col='*' AND term=?", term);
            return r.isEmpty() ? 0 : num(r.get(0)[0]);
        } catch (Exception e) { return -1; }
    }

    /** La palabra del catálogo que más se parece a una mal escrita (o null). */
    private static String closest(Q q, String tok, int own) throws Exception {
        if (tok.length() < 4) return null;
        int max = tok.length() <= 5 ? 1 : 2;
        String best = null;
        int bd = 99, bn = 0;
        // se miran las palabras que empiezan igual; si no sale nada, las que empiezan por la misma letra
        for (int plen = 2; plen >= 1 && best == null; plen--) {
            String p = tok.substring(0, plen), hi = p.substring(0, plen - 1) + (char) (p.charAt(plen - 1) + 1);
            for (Object[] r : q.rows("SELECT term, documents FROM album_terms WHERE col='*' AND term >= ? AND term < ? AND documents >= 3", p, hi)) {
                String t = (String) r[0];
                int n = num(r[1]);
                if (Math.abs(t.length() - tok.length()) > max || n <= own * 20) continue;
                int d = distance(tok, t);
                if (d == 0 || d > max) continue;
                if (d < bd || (d == bd && n > bn)) { best = t; bd = d; bn = n; }
            }
        }
        return best;
    }

    /** Búsqueda en el catálogo del móvil.
     *  @param prefix la última palabra puede estar a medio escribir (búsqueda mientras se teclea) */
    public static Result local(Q q, String text, int type, int sort, boolean prefix) throws Exception { return local(q, text, type, sort, prefix, false); }

    /** @param hasTop el catálogo trae el índice pequeño de discos conocidos */
    public static Result local(Q q, String text, int type, int sort, boolean prefix, boolean hasTop) throws Exception {
        Result r = new Result();
        List<String> toks = tokens(text);
        if (toks.isEmpty()) return r;
        /* mientras se teclea: primero entre los discos conocidos, que es inmediato. Si ya salen bastantes (o solo hay una
           o dos letras, que en el catálogo entero serían cientos de miles), con eso basta */
        if (hasTop && prefix) {
            boolean tiny = toks.size() == 1 && toks.get(0).length() <= 2;
            List<Item> quick = fetch(q, toks, type, true, "", true);
            if (quick.size() >= 20 || tiny) {
                rank(quick, text, sort, true);
                r.items.addAll(quick);
                artists(q, r, toks, true, true);
                return r;
            }
        }
        List<Item> items = fetch(q, toks, type, prefix, "");
        /* nada: puede haber una errata. Se cambia la palabra más rara por la que más se le parece, una a una */
        if (items.isEmpty() && !(prefix && toks.size() == 1)) {
            List<String> fixed = new ArrayList<>(toks);
            int limit = prefix ? toks.size() - 1 : toks.size();      // la que se está escribiendo no se toca
            boolean any = false;
            for (int round = 0; round < 2 && items.isEmpty(); round++) {
                int worst = -1, wn = Integer.MAX_VALUE;
                for (int i = 0; i < limit; i++) {
                    if (!fixed.get(i).equals(toks.get(i))) continue;
                    int n = docs(q, fixed.get(i));
                    if (n < 0) { worst = -1; break; }
                    if (n < wn) { wn = n; worst = i; }
                }
                if (worst < 0) break;
                String c = closest(q, fixed.get(worst), wn);
                if (c == null) break;
                fixed.set(worst, c);
                any = true;
                items = fetch(q, fixed, type, prefix, "");
            }
            if (any && !items.isEmpty()) { r.corrected = join(fixed); toks = fixed; text = r.corrected; }
        }
        /* un año entre las palabras («thriller 1982»): también vale como año del disco */
        if (toks.size() > 1) {
            for (int i = 0; i < toks.size(); i++) {
                if (!isYear(toks.get(i))) continue;
                List<String> rest = new ArrayList<>(toks);
                rest.remove(i);
                Set<String> have = new HashSet<>();
                for (Item o : items) have.add(o.gid);
                for (Item o : fetch(q, rest, type, prefix && i != toks.size() - 1, " AND a.year=" + toks.get(i))) {
                    if (have.add(o.gid)) { o.score = 45; items.add(o); }
                }
                String t2 = join(rest);
                List<Item> withYear = new ArrayList<>();
                for (Item o : items) if (o.score > 0) withYear.add(o);
                rank(withYear, t2, S_RELEVANCE, prefix && i != toks.size() - 1);      // esos se puntúan sin el año
                Map<String, Double> sc = new HashMap<>();
                for (Item o : withYear) sc.put(o.gid, o.score);
                List<Item> others = new ArrayList<>();
                for (Item o : items) if (!sc.containsKey(o.gid)) others.add(o);
                rank(others, text, S_RELEVANCE, prefix);
                items = new ArrayList<>(withYear);
                items.addAll(others);
                if (sort == S_RELEVANCE) Collections.sort(items, (x, y) -> Double.compare(y.score, x.score));
                else resort(items, sort);
                r.items.addAll(items);
                artists(q, r, rest, prefix && i != toks.size() - 1);
                return r;
            }
        }
        rank(items, text, sort, prefix);
        r.items.addAll(items);
        artists(q, r, toks, prefix);
        return r;
    }

    private static void resort(List<Item> l, int sort) {
        Collections.sort(l, (x, y) -> {
            if (sort == S_KNOWN) return y.n - x.n;
            if ((x.year == 0) != (y.year == 0)) return x.year == 0 ? 1 : -1;
            if (x.year != y.year) return sort == S_NEW ? y.year - x.year : x.year - y.year;
            return Double.compare(y.score, x.score);
        });
    }

    /** Los artistas cuyo nombre contiene todas las palabras, primero los que más discos (y ediciones) tienen. */
    private static void artists(Q q, Result r, List<String> toks, boolean prefix) { artists(q, r, toks, prefix, false); }

    private static void artists(Q q, Result r, List<String> toks, boolean prefix, boolean top) {
        try {
            String tb = top ? "top" : "album";
            if (toks.isEmpty() || (!top && prefix && toks.size() == 1 && toks.get(0).length() < 3)) return;      // con una o dos letras no dice nada y tarda
            String full = join(toks);
            List<String[]> l = new ArrayList<>();
            for (Object[] row : q.rows("SELECT a.artist, SUM(a.n), COUNT(*) FROM " + tb + " a WHERE a.id IN (SELECT docid FROM " + tb + "_fts WHERE " + tb + "_fts MATCH ?) GROUP BY a.artist ORDER BY SUM(a.n) DESC LIMIT 40", match(toks, prefix, "artist"))) {
                if (row[0] == null) continue;
                l.add(new String[]{(String) row[0], String.valueOf(num(row[2])), String.valueOf(num(row[1]))});
            }
            // por delante el que se llama exactamente así; después, por lo conocidos que son
            final Map<String[], Double> sc = new HashMap<>();
            for (String[] a : l) {
                String na = norm(a[0]);
                double s = Math.log10(Math.max(1, Integer.parseInt(a[2])));
                if (bare(na).equals(bare(full))) s += 3; else if (na.startsWith(full)) s += 1;
                if (na.split(" ").length > toks.size() + 3) s -= 1;      // colaboraciones larguísimas, al fondo
                sc.put(a, s);
            }
            Collections.sort(l, (x, y) -> Double.compare(sc.get(y), sc.get(x)));
            // solo los que se llaman así o empiezan así; si ninguno, como mucho dos de los conocidos
            String bf = bare(full);
            int loose = 0;
            for (String[] a : l) {
                if (r.artists.size() >= 4) break;
                String ba = bare(norm(a[0]));
                boolean close = ba.equals(bf) || ba.startsWith(bf + " ") || (prefix && ba.startsWith(bf));
                if (!close) { if (!r.artists.isEmpty() || loose >= 2 || Integer.parseInt(a[2]) < 30) continue; loose++; }
                r.artists.add(new String[]{a[0], top ? "" : a[1]});      // entre los conocidos solo, la cuenta de discos no sería la real
            }
        } catch (Exception ignored) { }
    }
}
