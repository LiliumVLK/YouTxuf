package eus.garbi.dl;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Obtiene los formatos reales de un vídeo de YouTube (NewPipe Extractor). */
public final class Extract {
    public static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0";
    private static boolean inited;

    private Extract() { }

    private static synchronized void init() {
        if (inited) return;
        NewPipe.init(new Dl(), new Localization("es", "ES"), new ContentCountry("ES"));
        inited = true;
    }

    public static StreamInfo info(String id) throws Exception {
        init();
        try {
            return StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=" + id);
        } catch (Exception e) {
            // vídeos para mayores de edad y similares: se piden con tu sesión de la app
            if (AuthExtract.needsLogin(e)) return AuthExtract.info(id);
            throw e;
        }
    }

    static final class Dl extends Downloader {
        @Override
        public Response execute(Request r) throws IOException {
            HttpURLConnection c = (HttpURLConnection) new URL(r.url()).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestMethod(r.httpMethod());
            c.setRequestProperty("User-Agent", UA);
            for (Map.Entry<String, List<String>> e : r.headers().entrySet())
                for (String v : e.getValue()) c.addRequestProperty(e.getKey(), v);
            byte[] data = r.dataToSend();
            if (data != null) {
                c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream()) { o.write(data); }
            }
            int code = c.getResponseCode();
            String body = "";
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in != null) {
                try (InputStream i = in) {
                    ByteArrayOutputStream b = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = i.read(buf)) > 0) b.write(buf, 0, n);
                    body = b.toString("UTF-8");
                }
            }
            Map<String, List<String>> h = new HashMap<>();
            for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet())
                if (e.getKey() != null) h.put(e.getKey(), e.getValue());
            return new Response(code, c.getResponseMessage(), h, body, c.getURL().toString());
        }
    }
}
