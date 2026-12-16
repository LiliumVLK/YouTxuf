package eus.garbi.dl;

import android.webkit.CookieManager;

import org.json.JSONArray;
import org.json.JSONObject;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.services.youtube.ItagItem;
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.AudioTrackType;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Formatos de vídeos que YouTube solo da con la sesión iniciada (para mayores de edad…):
 * se piden a YouTube con tu sesión de la app, como hace su propia página, y las firmas se resuelven con NewPipe.
 */
public final class AuthExtract {
    private AuthExtract() { }

    /** ¿El error de NewPipe es de «inicia sesión / confirma tu edad»? */
    public static boolean needsLogin(Throwable e) {
        String m = String.valueOf(e.getMessage()) + " " + e.getClass().getSimpleName();
        String l = m.toLowerCase(Locale.ROOT);
        return m.contains("LOGIN_REQUIRED") || m.contains("AgeRestricted") || l.contains("confirm your age") || l.contains("age-restricted")
                || l.contains("age restricted") || l.contains("edad") || l.contains("sign in");
    }

    private static String cookie(String ck, String name) {
        if (ck == null) return "";
        for (String p : ck.split(";")) {
            String t = p.trim();
            if (t.startsWith(name + "=")) return t.substring(name.length() + 1);
        }
        return "";
    }

    private static String sha1(String s) throws Exception {
        byte[] h = MessageDigest.getInstance("SHA-1").digest(s.getBytes("UTF-8"));
        StringBuilder b = new StringBuilder();
        for (byte x : h) b.append(String.format("%02x", x));
        return b.toString();
    }

    private static String auth(String ck, String origin) throws Exception {
        long ts = System.currentTimeMillis() / 1000;
        String sap = cookie(ck, "SAPISID");
        if (sap.isEmpty()) sap = cookie(ck, "__Secure-3PAPISID");
        String[][] ids = {{"SAPISIDHASH", sap}, {"SAPISID1PHASH", cookie(ck, "__Secure-1PAPISID")}, {"SAPISID3PHASH", cookie(ck, "__Secure-3PAPISID")}};
        StringBuilder a = new StringBuilder();
        for (String[] d : ids) {
            if (d[1].isEmpty()) continue;
            if (a.length() > 0) a.append(' ');
            a.append(d[0]).append(' ').append(ts).append('_').append(sha1(ts + " " + d[1] + " " + origin));
        }
        return a.toString();
    }

    private static String visitor() {
        try { return new JSONObject(eus.garbi.App.prefs.getString("ytcfg", "{}")).optString("VISITOR_DATA", ""); } catch (Exception e) { return ""; }
    }

    /** ¿YouTube deja bajar de verdad este enlace? (si pide comprobaciones extra contesta 403) */
    private static int probe(String url, String ua) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url + (url.contains("?") ? "&" : "?") + "range=0-4095").openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", ua);
            int code = c.getResponseCode();
            try { InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream(); if (in != null) in.close(); } catch (Exception ignored) { }
            c.disconnect();
            return code;
        } catch (Exception e) { return -1; }
    }

    private static JSONObject post(String url, JSONObject body, String ck, String ua, String cname, String cver, String origin) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("User-Agent", ua);
        c.setRequestProperty("Origin", origin);
        c.setRequestProperty("X-Origin", origin);
        c.setRequestProperty("X-Youtube-Client-Name", cname);
        c.setRequestProperty("X-Youtube-Client-Version", cver);
        if (ck != null && !ck.isEmpty()) {
            c.setRequestProperty("Cookie", ck);
            String a = auth(ck, origin);
            if (!a.isEmpty()) c.setRequestProperty("Authorization", a);
            c.setRequestProperty("X-Goog-AuthUser", "0");
        }
        try (OutputStream o = c.getOutputStream()) { o.write(body.toString().getBytes("UTF-8")); }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        if (in != null) try (InputStream i = in) { byte[] buf = new byte[16384]; int n; while ((n = i.read(buf)) > 0) b.write(buf, 0, n); }
        return new JSONObject(b.toString("UTF-8"));
    }

    /** Qué contestó YouTube a cada forma de pedirlo (para enseñarlo si solo hay calidades bajas). */
    public static volatile String lastDiag = "";
    private static volatile String nState = "";

    public static StreamInfo info(String id) throws Exception {
        StreamInfo base = null;
        Exception err = null;
        try { base = infoApi(id); } catch (Exception e) { err = e; }
        if (Sniff.get(id).isEmpty()) try { Thread.sleep(2500); } catch (InterruptedException ignored) { }   // la página aún está pidiendo
        StreamInfo sn = sniffed(id, base);
        if (sn != null) return sn;
        if (base != null) return base;
        throw err;
    }

    /** Con lo que ha pedido la página de YouTube al reproducir (enlaces ya válidos). */
    private static StreamInfo sniffed(String id, StreamInfo base) {
        Map<Integer, String> m = Sniff.get(id);
        List<VideoStream> vs = new ArrayList<>();
        List<AudioStream> as = new ArrayList<>();
        for (Map.Entry<Integer, String> e : m.entrySet()) {
            try {
                int itag = e.getKey();
                String u = e.getValue();
                android.net.Uri uu = android.net.Uri.parse(u);
                String mime = uu.getQueryParameter("mime");
                if (mime == null) continue;
                MediaFormat mf = fmt(mime);
                if (mf == null) continue;
                ItagItem it = ItagItem.isSupported(itag) ? new ItagItem(ItagItem.getItag(itag)) : null;
                boolean audio = mime.startsWith("audio/");
                if (it == null) it = audio ? new ItagItem(itag, ItagItem.ItagType.AUDIO, mf, 128) : new ItagItem(itag, ItagItem.ItagType.VIDEO_ONLY, mf, "?");
                try { it.setContentLength(Long.parseLong(uu.getQueryParameter("clen"))); } catch (Exception ignored) { }
                if (audio) {
                    as.add(new AudioStream.Builder().setId(String.valueOf(itag)).setContent(u, true).setMediaFormat(mf)
                            .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP).setAverageBitrate(Math.max(1, it.avgBitrate)).setItagItem(it).build());
                } else {
                    String res = it.getResolutionString() != null ? it.getResolutionString() : it.getHeight() + "p";
                    try { int hh = Integer.parseInt(res.replaceAll("p.*$", "").replaceAll("\\D", "")); if (it.getHeight() <= 0) it.setHeight(hh); } catch (Exception ignored) { }
                    vs.add(new VideoStream.Builder().setId(String.valueOf(itag)).setContent(u, true).setMediaFormat(mf)
                            .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP).setIsVideoOnly(true).setResolution(res).setItagItem(it).build());
                }
            } catch (Exception ignored) { }
        }
        if (vs.isEmpty() || as.isEmpty()) return null;
        String page = "https://www.youtube.com/watch?v=" + id;
        StreamInfo si = new StreamInfo(ServiceList.YouTube.getServiceId(), page, page, StreamType.VIDEO_STREAM, id, base != null ? base.getName() : id, 18);
        if (base != null) { si.setDuration(base.getDuration()); si.setUploaderName(base.getUploaderName()); }
        si.setVideoOnlyStreams(vs);
        si.setVideoStreams(new ArrayList<>());
        si.setAudioStreams(as);
        si.setSubtitles(new ArrayList<>());
        lastDiag = "";
        return si;
    }

    private static StreamInfo infoApi(String id) throws Exception {
        String ck = CookieManager.getInstance().getCookie("https://www.youtube.com");
        if (ck == null || !ck.contains("SAPISID")) throw new Exception("Para descargar este vídeo hay que tener la sesión iniciada en la app");
        Integer sts = null;
        try { sts = YoutubeJavaScriptPlayerManager.getSignatureTimestamp(id); } catch (Exception ignored) { }
        // clientes que YouTube acepta con sesión: tele (sin «PO token»), ordenador y móvil
        String[][] clients = {
                {"TVHTML5", "7", "7.20251202.13.00", "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"},
                {"TVHTML5_SIMPLY", "75", "1.0", "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"},
                {"WEB_CREATOR", "62", "1.20251201.01.00", Extract.UA},
                {"WEB_EMBEDDED_PLAYER", "56", "1.20251201.01.00", Extract.UA},
                {"WEB", "1", "2.20251201.01.00", Extract.UA},
                {"MWEB", "2", "2.20251201.01.00", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"},
        };
        StringBuilder errs = new StringBuilder();
        lastDiag = "";
        StreamInfo muxedOnly = null;
        for (String[] cl : clients) {
            try {
                String origin = cl[0].equals("MWEB") ? "https://m.youtube.com" : "https://www.youtube.com";
                JSONObject client = new JSONObject().put("clientName", cl[0]).put("clientVersion", cl[2]).put("hl", "es").put("gl", "ES");
                String vis = visitor();
                if (!vis.isEmpty()) client.put("visitorData", vis);
                JSONObject body = new JSONObject()
                        .put("context", new JSONObject().put("client", client))
                        .put("videoId", id).put("contentCheckOk", true).put("racyCheckOk", true);
                JSONObject pc = new JSONObject().put("html5Preference", "HTML5_PREF_WANTS");
                if (sts != null) pc.put("signatureTimestamp", sts);
                body.put("playbackContext", new JSONObject().put("contentPlaybackContext", pc));
                nState = "";
                JSONObject r = post(origin + "/youtubei/v1/player?prettyPrint=false", body, ck, cl[3], cl[1], cl[2], origin);
                JSONObject ps = r.optJSONObject("playabilityStatus");
                String st = ps == null ? "" : ps.optString("status");
                if (!"OK".equals(st)) { errs.append("\n· ").append(cl[0]).append(": ").append(st.isEmpty() ? "sin respuesta" : st).append(ps != null && !ps.optString("reason").isEmpty() ? " (" + ps.optString("reason") + ")" : ""); continue; }
                StreamInfo si = build(id, r);
                if (!si.getVideoOnlyStreams().isEmpty() && !si.getAudioStreams().isEmpty()) {
                    int code = probe(si.getVideoOnlyStreams().get(0).getContent(), Extract.UA);
                    if (code == 200 || code == 206) { lastDiag = errs.toString(); return si; }
                    errs.append("\n· ").append(cl[0]).append(": OK, ").append(si.getVideoOnlyStreams().size()).append(" calidades, pero al bajar: HTTP ").append(code)
                            .append(nState);
                    continue;
                }
                // solo el formato combinado (imagen + sonido): se guarda por si ningún otro cliente da más, y se prueba el siguiente
                if (muxedOnly == null && !si.getVideoStreams().isEmpty()) muxedOnly = si;
                JSONObject sd0 = r.optJSONObject("streamingData");
                JSONArray af = sd0 == null ? null : sd0.optJSONArray("adaptiveFormats");
                int withUrl = 0, withCipher = 0;
                if (af != null) for (int q = 0; q < af.length(); q++) { JSONObject f = af.optJSONObject(q); if (f == null) continue; if (f.has("url")) withUrl++; else if (f.has("signatureCipher") || f.has("cipher")) withCipher++; }
                errs.append("\n· ").append(cl[0]).append(": OK, ").append(af == null ? 0 : af.length()).append(" sueltos (").append(withUrl).append(" con enlace, ")
                        .append(withCipher).append(" cifrados), usables ").append(si.getVideoOnlyStreams().size()).append("+").append(si.getAudioStreams().size())
                        .append(sd0 != null && sd0.has("serverAbrStreamingUrl") ? ", SABR" : "");
            } catch (Exception e) { errs.append("\n· ").append(cl[0]).append(": ").append(e.getClass().getSimpleName()).append(" ").append(e.getMessage()); }
        }
        lastDiag = errs.toString();
        if (muxedOnly != null) {
            // el combinado también se prueba: si da 403, mejor decirlo que fallar al descargar
            int code = probe(muxedOnly.getVideoStreams().get(0).getContent(), Extract.UA);
            if (code != 200 && code != 206) throw new Exception("YouTxuf no deja descargar este vídeo desde fuera de su página:" + errs + "\n· combinado: HTTP " + code);
            List<VideoStream> mv = new ArrayList<>(muxedOnly.getVideoOnlyStreams());
            mv.addAll(muxedOnly.getVideoStreams());
            muxedOnly.setVideoOnlyStreams(mv);   // en la hoja salen como vídeos normales (ya llevan el sonido)
            return muxedOnly;
        }
        throw new Exception("Tampoco con tu sesión:" + errs + "\n(firma: " + (sts == null ? "sin leer" : sts) + ")");
    }

    private static String url(String id, JSONObject f) throws Exception {
        String u = f.optString("url", "");
        if (u.isEmpty()) {
            String sc = f.optString("signatureCipher", f.optString("cipher", ""));
            if (sc.isEmpty()) return "";
            String s = "", sp = "signature", base = "";
            for (String kv : sc.split("&")) {
                int i = kv.indexOf('=');
                if (i < 0) continue;
                String k = kv.substring(0, i), v = URLDecoder.decode(kv.substring(i + 1), "UTF-8");
                if (k.equals("s")) s = v; else if (k.equals("sp")) sp = v; else if (k.equals("url")) base = v;
            }
            if (base.isEmpty() || s.isEmpty()) return "";
            u = base + "&" + sp + "=" + java.net.URLEncoder.encode(YoutubeJavaScriptPlayerManager.deobfuscateSignature(id, s), "UTF-8");
        }
        try {
            String before = u;
            u = YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(id, u);
            nState = before.equals(u) && before.contains("&n=") ? " (n sin cambiar)" : " (n resuelto)";
        } catch (Exception e) { nState = " (n: fallo " + e.getClass().getSimpleName() + ")"; }
        return u;
    }

    private static MediaFormat fmt(String mime) {
        if (mime.startsWith("video/mp4")) return MediaFormat.MPEG_4;
        if (mime.startsWith("video/webm")) return MediaFormat.WEBM;
        if (mime.startsWith("audio/mp4")) return MediaFormat.M4A;
        if (mime.startsWith("audio/webm")) return MediaFormat.WEBMA_OPUS;
        return null;
    }

    private static String codec(String mime) {
        int i = mime.indexOf("codecs=\"");
        if (i < 0) return "";
        int j = mime.indexOf('"', i + 8);
        return j > i ? mime.substring(i + 8, j) : "";
    }

    private static StreamInfo build(String id, JSONObject r) throws Exception {
        JSONObject vd = r.optJSONObject("videoDetails");
        String title = vd == null ? id : vd.optString("title", id);
        String page = "https://www.youtube.com/watch?v=" + id;
        StreamInfo si = new StreamInfo(ServiceList.YouTube.getServiceId(), page, page, StreamType.VIDEO_STREAM, id, title, 18);
        if (vd != null) {
            si.setDuration(vd.optLong("lengthSeconds", 0));
            si.setUploaderName(vd.optString("author", ""));
        }
        List<VideoStream> vOnly = new ArrayList<>(), muxed = new ArrayList<>();
        List<AudioStream> aud = new ArrayList<>();
        JSONObject sd = r.optJSONObject("streamingData");
        if (sd != null) {
            JSONArray[] lists = {sd.optJSONArray("adaptiveFormats"), sd.optJSONArray("formats")};
            for (int li = 0; li < 2; li++) {
                JSONArray a = lists[li];
                if (a == null) continue;
                for (int k = 0; k < a.length(); k++) {
                    JSONObject f = a.getJSONObject(k);
                    String mime = f.optString("mimeType", "");
                    MediaFormat mf = fmt(mime);
                    if (mf == null) continue;
                    String u;
                    try { u = url(id, f); } catch (Exception e) { continue; }
                    if (u.isEmpty()) continue;
                    int itag = f.optInt("itag");
                    boolean audio = mime.startsWith("audio/");
                    boolean muxedF = li == 1;
                    ItagItem.ItagType type = audio ? ItagItem.ItagType.AUDIO : muxedF ? ItagItem.ItagType.VIDEO : ItagItem.ItagType.VIDEO_ONLY;
                    ItagItem it;
                    try { it = ItagItem.isSupported(itag) ? new ItagItem(ItagItem.getItag(itag)) : null; } catch (Exception e) { it = null; }
                    if (it == null) it = audio ? new ItagItem(itag, type, mf, f.optInt("averageBitrate", 128000) / 1000) : new ItagItem(itag, type, mf, f.optInt("height") + "p");
                    it.setBitrate(f.optInt("bitrate"));
                    it.setContentLength(f.optLong("contentLength", -1));
                    it.setCodec(codec(mime));
                    it.setQuality(f.optString("quality", ""));
                    JSONObject ir = f.optJSONObject("initRange"), xr = f.optJSONObject("indexRange");
                    if (ir != null) { it.setInitStart(ir.optInt("start")); it.setInitEnd(ir.optInt("end")); }
                    if (xr != null) { it.setIndexStart(xr.optInt("start")); it.setIndexEnd(xr.optInt("end")); }
                    if (f.has("approxDurationMs")) try { it.setApproxDurationMs(Long.parseLong(f.optString("approxDurationMs"))); } catch (Exception ignored) { }
                    if (audio) {
                        it.avgBitrate = Math.max(1, f.optInt("averageBitrate", f.optInt("bitrate")) / 1000);
                        AudioStream.Builder b = new AudioStream.Builder().setId(String.valueOf(itag)).setContent(u, true)
                                .setMediaFormat(mf).setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                                .setAverageBitrate(it.avgBitrate).setItagItem(it);
                        JSONObject at = f.optJSONObject("audioTrack");
                        if (at != null) {
                            b.setAudioTrackId(at.optString("id", "")).setAudioTrackName(at.optString("displayName", ""))
                                    .setAudioTrackType(at.optBoolean("audioIsDefault", false) ? AudioTrackType.ORIGINAL : AudioTrackType.DUBBED);
                        }
                        aud.add(b.build());
                    } else {
                        int h = f.optInt("height"), w = f.optInt("width"), fps = f.optInt("fps", 30);
                        it.setHeight(h); it.setWidth(w); it.setFps(fps);
                        String res = f.optString("qualityLabel", h + "p");
                        VideoStream v = new VideoStream.Builder().setId(String.valueOf(itag)).setContent(u, true)
                                .setMediaFormat(mf).setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
                                .setIsVideoOnly(!muxedF).setResolution(res).setItagItem(it).build();
                        (muxedF ? muxed : vOnly).add(v);
                    }
                }
            }
        }
        si.setVideoOnlyStreams(vOnly);
        si.setVideoStreams(muxed);
        si.setAudioStreams(aud);
        si.setSubtitles(new ArrayList<>());
        return si;
    }
}
