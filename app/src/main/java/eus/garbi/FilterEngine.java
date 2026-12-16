package eus.garbi;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Motor de filtros compatible con la sintaxis Adblock Plus / EasyList y ficheros hosts.
 * Java puro (sin dependencias de Android) para poder probarlo fuera del móvil.
 */
public final class FilterEngine {

    // Tipos de petición
    public static final int SCRIPT = 1, IMAGE = 2, STYLESHEET = 4, XHR = 8, SUBDOC = 16, MEDIA = 32,
            FONT = 64, OTHER = 128, DOCUMENT = 256, PING = 512, WEBSOCKET = 1024, POPUP = 2048, OBJECT = 4096;
    public static final int UNKNOWN = 0;
    static final int ALL = 0x1FFF;
    static final int DEFAULT_TYPES = ALL & ~(DOCUMENT | POPUP);

    // ---------------------------------------------------------------- reglas de red

    static final class Rule {
        final String pattern;
        int types = DEFAULT_TYPES;
        int party; // 0 cualquiera, 1 solo terceros, 2 solo propios
        String[] inc, exc;
        private Pattern re;
        private boolean bad;

        Rule(String pattern) { this.pattern = pattern; }

        boolean matches(String url, int type, boolean third, String pageHost) {
            if (type == UNKNOWN) { if ((types & DEFAULT_TYPES) == 0) return false; }
            else if ((types & type) == 0) return false;
            if (party == 1 && !third) return false;
            if (party == 2 && third) return false;
            if (inc != null || exc != null) {
                if (pageHost == null) return false;
                if (exc != null && domainIn(pageHost, exc)) return false;
                if (inc != null && !domainIn(pageHost, inc)) return false;
            }
            if (bad) return false;
            if (re == null) {
                try { re = Pattern.compile(toRegex(pattern)); }
                catch (Exception e) { bad = true; return false; }
            }
            return re.matcher(url).find();
        }
    }

    static boolean domainIn(String host, String[] list) {
        for (String d : list) {
            if (d.endsWith(".*")) {
                String ent = d.substring(0, d.length() - 2);
                for (String e : entities(host)) if (e.equals(ent) || e.endsWith("." + ent)) return true;
            } else if (host.equals(d) || host.endsWith("." + d)) return true;
        }
        return false;
    }

    static String toRegex(String p) {
        StringBuilder sb = new StringBuilder();
        int i = 0, n = p.length();
        boolean endAnchor = false;
        if (p.startsWith("||")) { sb.append("^[a-z][a-z0-9+.\\-]*://(?:[^/?#]*\\.)?"); i = 2; }
        else if (p.startsWith("|")) { sb.append('^'); i = 1; }
        if (n > i && p.endsWith("|")) { endAnchor = true; n--; }
        for (; i < n; i++) {
            char c = p.charAt(i);
            if (c == '*') sb.append(".*");
            else if (c == '^') sb.append("(?:[^a-z0-9_.%\\-]|$)");
            else if (Character.isLetterOrDigit(c)) sb.append(c);
            else sb.append('\\').append(c);
        }
        if (endAnchor) sb.append('$');
        return sb.toString();
    }

    static final Set<String> COMMON_TOKENS = new HashSet<>(Arrays.asList(
            "http", "https", "www", "com", "net", "org", "js", "html", "php", "jpg", "png", "gif", "css"));

    static boolean isTok(char c) { return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '%'; }

    /** Escoge el mejor "token" completo del patrón para indexarlo. */
    static String bestToken(String p) {
        int start = 0, end = p.length();
        boolean anchoredStart = false, anchoredEnd = false;
        if (p.startsWith("||")) { start = 2; anchoredStart = true; }
        else if (p.startsWith("|")) { start = 1; anchoredStart = true; }
        if (end > start && p.endsWith("|")) { end--; anchoredEnd = true; }
        String best = null;
        int i = start;
        while (i < end) {
            if (!isTok(p.charAt(i))) { i++; continue; }
            int j = i;
            while (j < end && isTok(p.charAt(j))) j++;
            boolean okL = (i == start) ? anchoredStart : p.charAt(i - 1) != '*';
            boolean okR = (j == end) ? anchoredEnd : p.charAt(j) != '*';
            if (okL && okR && j - i >= 2) {
                String t = p.substring(i, j);
                if (!COMMON_TOKENS.contains(t) && (best == null || t.length() > best.length())) best = t;
            }
            i = j;
        }
        return best;
    }

    static final class RuleSet {
        final Map<String, List<Rule>> byHost = new HashMap<>();
        final Map<String, List<Rule>> byToken = new HashMap<>();
        final List<Rule> generic = new ArrayList<>();
        int count;

        void add(Rule r) {
            count++;
            String p = r.pattern;
            if (p.startsWith("||")) {
                int k = 2;
                while (k < p.length() && "/^*|:?$".indexOf(p.charAt(k)) < 0) k++;
                String host = p.substring(2, k);
                if (host.length() > 0 && host.indexOf('*') < 0) {
                    put(byHost, host, r);
                    return;
                }
            }
            String t = bestToken(p);
            if (t != null) put(byToken, t, r); else generic.add(r);
        }

        static void put(Map<String, List<Rule>> m, String k, Rule r) {
            List<Rule> l = m.get(k);
            if (l == null) { l = new ArrayList<>(2); m.put(k, l); }
            l.add(r);
        }

        boolean match(String url, String host, int type, boolean third, String pageHost) {
            if (!byHost.isEmpty()) {
                String h = host;
                while (h != null) {
                    List<Rule> l = byHost.get(h);
                    if (l != null) for (Rule r : l) if (r.matches(url, type, third, pageHost)) return true;
                    int d = h.indexOf('.');
                    h = d < 0 ? null : h.substring(d + 1);
                }
            }
            if (!byToken.isEmpty()) {
                int i = 0, n = url.length();
                while (i < n) {
                    if (!isTok(url.charAt(i))) { i++; continue; }
                    int j = i;
                    while (j < n && isTok(url.charAt(j))) j++;
                    List<Rule> l = byToken.get(url.substring(i, j));
                    if (l != null) for (Rule r : l) if (r.matches(url, type, third, pageHost)) return true;
                    i = j;
                }
            }
            for (Rule r : generic) if (r.matches(url, type, third, pageHost)) return true;
            return false;
        }
    }

    // ---------------------------------------------------------------- estado

    private final Set<String> blockedHosts = new HashSet<>(200000);
    private final RuleSet block = new RuleSet();
    private final RuleSet allow = new RuleSet();
    private final Set<String> docAllow = new HashSet<>();
    private final Set<String> genericHide = new HashSet<>();
    private final Set<String> elemHide = new HashSet<>();

    private final List<String> genericSel = new ArrayList<>();
    private final Map<String, List<String>> siteSel = new HashMap<>();
    private final Map<String, Set<String>> siteExc = new HashMap<>();
    private final Map<String, List<String[]>> siteProc = new HashMap<>();
    private final Map<String, Set<String>> userSel = new HashMap<>();
    private String genericCss;
    private final Map<String, String> cssCache = Collections.synchronizedMap(
            new LinkedHashMap<String, String>(64, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 40; }
            });

    public int networkRules() { return blockedHosts.size() + block.count; }
    public int cosmeticRules() { int n = genericSel.size(); for (List<String> l : siteSel.values()) n += l.size(); return n; }

    // ---------------------------------------------------------------- análisis de listas

    public void addList(BufferedReader r) throws IOException {
        String line;
        while ((line = r.readLine()) != null) {
            try { parseLine(line); } catch (RuntimeException ignored) { }
        }
    }

    static final Pattern COSMETIC = Pattern.compile("^([A-Za-z0-9.,~*_\\-]*)(#@?[?$]?#)(.+)$");

    void parseLine(String raw) {
        String l = raw.trim();
        if (l.isEmpty() || l.charAt(0) == '!' || l.charAt(0) == '[') return;
        if (l.startsWith("0.0.0.0 ") || l.startsWith("127.0.0.1 ") || l.startsWith("0.0.0.0\t") || l.startsWith("127.0.0.1\t")) {
            String[] parts = l.split("\\s+");
            if (parts.length < 2) return;
            String h = parts[1].toLowerCase(Locale.ROOT);
            if (h.equals("0.0.0.0") || h.equals("localhost") || h.equals("localhost.localdomain")
                    || h.equals("local") || h.equals("broadcasthost") || h.startsWith("#") || h.indexOf('.') < 0) return;
            blockedHosts.add(h);
            return;
        }
        if (l.charAt(0) == '#' && !(l.startsWith("##") || l.startsWith("#@#") || l.startsWith("#?#") || l.startsWith("#$#") || l.startsWith("#@?#")))
            return; // comentario de fichero hosts
        java.util.regex.Matcher m = COSMETIC.matcher(l);
        if (m.matches()) { parseCosmetic(m.group(1), m.group(2), m.group(3)); return; }
        parseNetwork(l);
    }

    private void parseCosmetic(String domains, String marker, String sel) {
        if (marker.indexOf('$') >= 0) return;               // snippets: no soportados
        if (sel.startsWith("+js(") || sel.startsWith("^")) return;
        if (sel.indexOf('{') >= 0 || sel.indexOf('}') >= 0) return;
        boolean exception = marker.indexOf('@') >= 0;
        boolean proc = marker.indexOf('?') >= 0;
        String[] procRule = null;
        if (proc || sel.contains(":-abp-") || sel.contains(":has-text(")) {
            sel = sel.replace(":-abp-has(", ":has(");
            String[] marks = {":-abp-contains(", ":has-text("};
            for (String mk : marks) {
                int k = sel.indexOf(mk);
                if (k >= 0) {
                    int close = sel.lastIndexOf(')');
                    if (close != sel.length() - 1 || close < k) return;
                    String base = sel.substring(0, k).trim();
                    String arg = sel.substring(k + mk.length(), close);
                    if (base.isEmpty() || base.contains(":-abp-") || arg.contains(":-abp-")) return;
                    procRule = new String[]{base, arg};
                    break;
                }
            }
            if (procRule == null && (sel.contains(":-abp-") || sel.contains(":xpath(") || sel.contains(":matches-css")
                    || sel.contains(":min-text-length") || sel.contains(":upward(") || sel.contains(":remove(")
                    || sel.contains(":style(") || sel.contains(":watch-attr"))) return;
        }
        List<String> pos = new ArrayList<>(), neg = new ArrayList<>();
        if (!domains.isEmpty()) for (String d : domains.toLowerCase(Locale.ROOT).split(",")) {
            if (d.isEmpty()) continue;
            if (d.charAt(0) == '~') neg.add(d.substring(1)); else pos.add(d);
        }
        if (exception) {
            for (String d : pos) addTo(siteExc, d, sel);
            return;
        }
        if (procRule != null) {
            for (String d : pos) {
                List<String[]> list = siteProc.get(d);
                if (list == null) { list = new ArrayList<>(); siteProc.put(d, list); }
                list.add(procRule);
            }
            return;
        }
        if (pos.isEmpty()) {
            genericSel.add(sel);
            for (String d : neg) addTo(siteExc, d, sel);
        } else {
            for (String d : pos) {
                List<String> list = siteSel.get(d);
                if (list == null) { list = new ArrayList<>(); siteSel.put(d, list); }
                list.add(sel);
            }
        }
    }

    static void addTo(Map<String, Set<String>> m, String k, String v) {
        Set<String> s = m.get(k);
        if (s == null) { s = new HashSet<>(); m.put(k, s); }
        s.add(v);
    }

    static final Pattern PURE_HOST = Pattern.compile("^\\|\\|[a-z0-9.\\-]+\\^?\\|?$");

    private void parseNetwork(String l) {
        boolean exception = l.startsWith("@@");
        if (exception) l = l.substring(2);
        String opts = null;
        int dollar = l.lastIndexOf('$');
        if (dollar > 0 && !(l.startsWith("/") && l.indexOf('/', 1) > dollar)) {
            opts = l.substring(dollar + 1);
            l = l.substring(0, dollar);
        }
        if (l.length() > 1 && l.startsWith("/") && l.endsWith("/")) return; // regex: omitidas
        String pattern = l.toLowerCase(Locale.ROOT);
        if (pattern.startsWith("*")) pattern = pattern.replaceFirst("^\\*+", "");
        if (pattern.endsWith("*")) pattern = pattern.replaceFirst("\\*+$", "");
        Rule r = new Rule(pattern);
        boolean popupOnly = false, docOpt = false, ehide = false, ghide = false;
        if (opts != null) {
            int pos = 0, neg = ALL;
            boolean hasPos = false;
            for (String o : opts.split(",")) {
                String op = o.trim().toLowerCase(Locale.ROOT);
                if (op.isEmpty()) continue;
                boolean not = op.startsWith("~");
                if (not) op = op.substring(1);
                int t = typeOf(op);
                if (t != 0) {
                    if (not) neg &= ~t; else { pos |= t; hasPos = true; }
                    continue;
                }
                switch (op) {
                    case "third-party": case "3p": r.party = not ? 2 : 1; break;
                    case "first-party": case "1p": r.party = not ? 1 : 2; break;
                    case "match-case": case "important": case "redirect": case "empty": case "mp4": break;
                    case "all": pos |= ALL; hasPos = true; break;
                    case "elemhide": case "ehide": ehide = true; break;
                    case "generichide": case "ghide": ghide = true; break;
                    default:
                        if (op.startsWith("domain=") || op.startsWith("from=")) {
                            List<String> inc = new ArrayList<>(), exc = new ArrayList<>();
                            for (String d : op.substring(op.indexOf('=') + 1).split("\\|")) {
                                if (d.isEmpty()) continue;
                                if (d.startsWith("~")) exc.add(d.substring(1)); else inc.add(d);
                            }
                            if (!inc.isEmpty()) r.inc = inc.toArray(new String[0]);
                            if (!exc.isEmpty()) r.exc = exc.toArray(new String[0]);
                        } else if (op.startsWith("redirect=")) {
                            // se bloquea igualmente
                        } else {
                            return; // opción no soportada: mejor no aplicar la regla
                        }
                }
            }
            int types = hasPos ? pos : DEFAULT_TYPES;
            types &= neg;
            if (hasPos && (types & ~POPUP) == 0 && (pos & POPUP) != 0) popupOnly = true;
            docOpt = (pos & DOCUMENT) != 0;
            r.types = types & ~POPUP;
        }
        if (popupOnly) return;

        if (exception) {
            if ((docOpt || ehide || ghide) && pattern.startsWith("||")) {
                String host = pattern.substring(2).replaceAll("[\\^|/].*$", "");
                if (r.inc == null) {
                    if (docOpt) docAllow.add(host);
                    if (ehide) elemHide.add(host);
                    if (ghide) genericHide.add(host);
                }
                if (!docOpt) return;
            } else if (ehide || ghide) return;
            if (pattern.isEmpty()) return;
            allow.add(r);
            return;
        }
        if (ehide || ghide || pattern.isEmpty()) return;
        if (opts == null && PURE_HOST.matcher(pattern).matches()) {
            blockedHosts.add(pattern.substring(2).replaceAll("[\\^|]+$", ""));
            return;
        }
        if (pattern.length() < 3) return;
        block.add(r);
    }

    static int typeOf(String op) {
        switch (op) {
            case "script": return SCRIPT;
            case "image": return IMAGE;
            case "stylesheet": case "css": return STYLESHEET;
            case "xmlhttprequest": case "xhr": return XHR;
            case "subdocument": case "frame": return SUBDOC;
            case "media": return MEDIA;
            case "font": return FONT;
            case "other": return OTHER;
            case "ping": case "beacon": return PING;
            case "websocket": return WEBSOCKET;
            case "object": case "object-subrequest": return OBJECT;
            case "document": case "doc": return DOCUMENT;
            case "popup": return POPUP;
            default: return 0;
        }
    }

    // ---------------------------------------------------------------- consultas

    public static String hostOf(String url) {
        int s = url.indexOf("://");
        if (s < 0) return "";
        s += 3;
        int e = s;
        while (e < url.length() && "/?#".indexOf(url.charAt(e)) < 0) e++;
        String h = url.substring(s, e);
        int at = h.lastIndexOf('@');
        if (at >= 0) h = h.substring(at + 1);
        if (h.startsWith("[")) return h;
        int c = h.indexOf(':');
        if (c >= 0) h = h.substring(0, c);
        return h.toLowerCase(Locale.ROOT);
    }

    static final Set<String> SLD = new HashSet<>(Arrays.asList(
            "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk", "com.es", "org.es", "nom.es", "gob.es", "edu.es",
            "com.ar", "com.br", "com.mx", "com.co", "com.pe", "com.ve", "com.uy", "com.ec", "com.bo", "com.py",
            "co.jp", "ne.jp", "com.au", "net.au", "co.nz", "co.in", "com.tr", "co.za", "com.cn", "com.tw",
            "com.hk", "com.sg", "co.kr", "com.pl", "com.ua", "co.il", "com.my", "co.id", "com.ph", "github.io",
            "blogspot.com", "cloudfront.net", "herokuapp.com", "appspot.com", "netlify.app", "vercel.app"));

    public static String baseDomain(String host) {
        if (host.isEmpty() || Character.isDigit(host.charAt(host.length() - 1)) || host.startsWith("[")) return host;
        int last = host.lastIndexOf('.');
        if (last < 0) return host;
        int prev = host.lastIndexOf('.', last - 1);
        if (prev < 0) return host;
        if (SLD.contains(host.substring(prev + 1))) {
            int p2 = host.lastIndexOf('.', prev - 1);
            return p2 < 0 ? host : host.substring(p2 + 1);
        }
        return host.substring(prev + 1);
    }

    /** Formas "entidad" de un host: www.google.es -> www.google, google */
    static List<String> entities(String host) {
        List<String> out = new ArrayList<>();
        String base = baseDomain(host);
        String tld = base.substring(base.indexOf('.') + 1);
        if (!host.endsWith("." + tld)) return out;
        String noTld = host.substring(0, host.length() - tld.length() - 1);
        String h = noTld;
        while (h != null) {
            out.add(h);
            int d = h.indexOf('.');
            h = d < 0 ? null : h.substring(d + 1);
        }
        return out;
    }

    static boolean suffixIn(Set<String> set, String host) {
        String h = host;
        while (h != null) {
            if (set.contains(h)) return true;
            int d = h.indexOf('.');
            h = d < 0 ? null : h.substring(d + 1);
        }
        return false;
    }

    public boolean hostListed(String host) {
        String h = host;
        while (h != null) {
            if (blockedHosts.contains(h)) return true;
            int d = h.indexOf('.');
            h = d < 0 ? null : h.substring(d + 1);
        }
        return false;
    }

    public boolean pageAllowed(String pageHost) {
        return pageHost != null && !pageHost.isEmpty() && suffixIn(docAllow, pageHost);
    }

    /** ¿Hay que bloquear esta URL? type = uno de los tipos o UNKNOWN. */
    public boolean shouldBlock(String url, String pageHost, int type) {
        if (!url.startsWith("http") && !url.startsWith("ws")) return false;
        String lower = url.toLowerCase(Locale.ROOT);
        String host = hostOf(lower);
        if (host.isEmpty()) return false;
        boolean third = pageHost == null || pageHost.isEmpty() || !baseDomain(host).equals(baseDomain(pageHost));
        boolean blocked = hostListed(host);
        if (!blocked) blocked = block.match(lower, host, type, third, pageHost);
        if (!blocked) return false;
        return !allow.match(lower, host, type, third, pageHost);
    }

    // ---------------------------------------------------------------- cosmética

    public synchronized void addUserSelector(String host, String sel) {
        addTo(userSel, host, sel);
        cssCache.clear();
    }

    public synchronized void clearUserSelectors(String host) {
        userSel.remove(host);
        cssCache.clear();
    }

    public void finish() {
        StringBuilder sb = new StringBuilder(genericSel.size() * 40);
        for (String s : genericSel) sb.append(s).append("{display:none!important}\n");
        genericCss = sb.toString();
    }

    private static void collect(Map<String, ? extends Iterable<?>> m, String host, List<Object> out) {
        List<String> keys = new ArrayList<>();
        String h = host;
        while (h != null) { keys.add(h); int d = h.indexOf('.'); h = d < 0 ? null : h.substring(d + 1); }
        for (String e : entities(host)) keys.add(e + ".*");
        for (String k : keys) {
            Iterable<?> v = m.get(k);
            if (v != null) for (Object o : v) out.add(o);
        }
    }

    public String cssFor(String host) {
        if (host == null) host = "";
        String cached = cssCache.get(host);
        if (cached != null) return cached;
        boolean noAll = !host.isEmpty() && suffixIn(elemHide, host);
        boolean noGeneric = noAll || (!host.isEmpty() && suffixIn(genericHide, host));
        List<Object> exc = new ArrayList<>();
        collect(siteExc, host, exc);
        Set<Object> excSet = new HashSet<>(exc);
        StringBuilder sb = new StringBuilder();
        if (!noGeneric) {
            if (excSet.isEmpty()) sb.append(genericCss);
            else for (String s : genericSel) if (!excSet.contains(s)) sb.append(s).append("{display:none!important}\n");
        }
        List<Object> site = new ArrayList<>();
        if (!noAll) collect(siteSel, host, site);
        synchronized (this) { collect(userSel, host, site); }
        for (Object o : site) if (!excSet.contains(o)) sb.append(o).append("{display:none!important}\n");
        String css = sb.toString();
        cssCache.put(host, css);
        return css;
    }

    /** Reglas procedimentales (texto contenido) como JSON: [[selector, texto], ...] */
    public String procFor(String host) {
        List<Object> list = new ArrayList<>();
        if (host != null) collect(siteProc, host, list);
        StringBuilder sb = new StringBuilder("[");
        for (Object o : list) {
            String[] p = (String[]) o;
            if (sb.length() > 1) sb.append(',');
            sb.append('[').append(json(p[0])).append(',').append(json(p[1])).append(']');
        }
        return sb.append(']').toString();
    }

    public static String json(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20 || c == 0x2028 || c == 0x2029) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }
}
