package eus.garbi.dl;

import android.net.Uri;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enlaces de vídeo que pide la propia página de YouTube mientras reproduce (ya firmados y válidos, con tu sesión).
 * Sirven para descargar los vídeos que YouTube no da por otras vías (mayores de edad…).
 */
public final class Sniff {
    private Sniff() { }

    /** id del vídeo → (itag → enlace sin el trozo pedido) */
    private static final Map<String, Map<Integer, String>> BY_ID = new ConcurrentHashMap<>();

    public static void seen(String videoId, String url) {
        if (videoId == null || videoId.isEmpty() || url == null || !url.contains("/videoplayback")) return;
        try {
            Uri u = Uri.parse(url);
            String it = u.getQueryParameter("itag");
            if (it == null || "1".equals(u.getQueryParameter("sabr"))) return;
            Uri.Builder b = u.buildUpon().clearQuery();
            for (String k : u.getQueryParameterNames()) {
                if (k.equals("range") || k.equals("rn") || k.equals("rbuf") || k.equals("ump") || k.equals("srfvp") || k.equals("alr")) continue;
                for (String v : u.getQueryParameters(k)) b.appendQueryParameter(k, v);
            }
            Map<Integer, String> m = BY_ID.get(videoId);
            if (m == null) { m = new ConcurrentHashMap<>(); BY_ID.put(videoId, m); if (BY_ID.size() > 20) BY_ID.keySet().iterator().remove(); }
            m.put(Integer.parseInt(it), b.build().toString());
        } catch (Exception ignored) { }
    }

    public static Map<Integer, String> get(String videoId) {
        Map<Integer, String> m = BY_ID.get(videoId);
        return m == null ? new LinkedHashMap<>() : new LinkedHashMap<>(m);
    }
}
