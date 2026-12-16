package eus.garbi.dl;

import android.content.Context;
import android.media.MediaScannerConnection;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * «Descargar grabando»: guarda los trozos de vídeo y audio que la página de YouTube va metiendo en su reproductor
 * (vídeo y audio por separado) y al final los une en un archivo normal.
 */
public final class Recorder {
    public interface Listener { void onProgress(int pct); void onDone(File out, String error); }

    private final Context ctx;
    private final String title;
    private final Listener l;
    private final File tmp;
    private final Map<Integer, FileOutputStream> outs = new HashMap<>();
    private final Map<Integer, File> files = new HashMap<>();
    private final Map<Integer, String> kind = new HashMap<>();   // "v" / "a"
    private final Map<Integer, Boolean> webm = new HashMap<>();
    private final Map<Integer, Long> sizes = new HashMap<>();
    private volatile boolean finished;

    public Recorder(Context c, String title, Listener l) {
        this.ctx = c.getApplicationContext();
        this.title = title == null || title.isEmpty() ? "video" : title;
        this.l = l;
        tmp = new File(ctx.getCacheDir(), "rec_" + System.currentTimeMillis());
        tmp.mkdirs();
    }

    public synchronized void info(int id, String mime) {
        if (mime == null) return;
        if (mime.startsWith("video/")) kind.put(id, "v");
        else if (mime.startsWith("audio/")) kind.put(id, "a");
        webm.put(id, mime.contains("webm"));
    }

    public synchronized void chunk(int id, String b64) {
        if (finished) return;
        try {
            byte[] d = Base64.decode(b64, Base64.DEFAULT);
            if (!kind.containsKey(id)) classify(id, d);
            FileOutputStream o = outs.get(id);
            if (o == null) {
                File f = new File(tmp, "t" + id);
                files.put(id, f);
                o = new FileOutputStream(f);
                outs.put(id, o);
            }
            o.write(d);
            sizes.put(id, (sizes.containsKey(id) ? sizes.get(id) : 0L) + d.length);
        } catch (Exception ignored) { }
    }

    /** ¿Es la pista de imagen o la de sonido? (se mira la cabecera del primer trozo) */
    private void classify(int id, byte[] d) {
        String s = new String(d, 0, Math.min(d.length, 4096), java.nio.charset.StandardCharsets.ISO_8859_1);
        boolean wm = d.length > 3 && (d[0] & 0xFF) == 0x1A && (d[1] & 0xFF) == 0x45 && (d[2] & 0xFF) == 0xDF && (d[3] & 0xFF) == 0xA3;
        webm.put(id, wm);
        if (s.contains("vide") || s.contains("V_VP") || s.contains("V_AV1") || s.contains("avc1") || s.contains("av01")) kind.put(id, "v");
        else if (s.contains("soun") || s.contains("A_OPUS") || s.contains("A_VORBIS") || s.contains("mp4a")) kind.put(id, "a");
    }

    public void progress(double t, double d) {
        if (d > 0 && !finished) l.onProgress((int) Math.max(0, Math.min(99, t * 100 / d)));
    }

    /** Fin de la grabación: se unen imagen y sonido. */
    public void done(boolean ok, double durS) {
        synchronized (this) {
            if (finished) return;
            finished = true;
            for (FileOutputStream o : outs.values()) try { o.close(); } catch (IOException ignored) { }
        }
        if (!ok) { cleanup(); l.onDone(null, "Cancelado"); return; }
        new Thread(() -> {
            File v = null, a = null;
            boolean wm = false;
            long bv = 0, ba = 0;
            for (Map.Entry<Integer, File> e : files.entrySet()) {
                String k = kind.get(e.getKey());
                long sz = e.getValue().length();
                if ("v".equals(k) && sz > bv) { v = e.getValue(); bv = sz; wm = Boolean.TRUE.equals(webm.get(e.getKey())); }
                if ("a".equals(k) && sz > ba) { a = e.getValue(); ba = sz; }
            }
            if (v == null) { cleanup(); l.onDone(null, "No llegó la imagen del vídeo"); return; }
            try {
                File dir = DownloadService.videoDir();
                dir.mkdirs();
                String base = title.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
                if (base.length() > 120) base = base.substring(0, 120);
                String ext = wm ? "webm" : "mp4";
                File out = new File(dir, base + "." + ext);
                for (int i = 2; out.exists(); i++) out = new File(dir, base + " (" + i + ")." + ext);
                MediaOps.mux(v, a, out, wm, durS, f -> { });
                MediaScannerConnection.scanFile(ctx, new String[]{out.getAbsolutePath()}, null, null);
                cleanup();
                l.onDone(out, null);
            } catch (Exception e) {
                cleanup();
                l.onDone(null, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
        }).start();
    }

    private void cleanup() {
        File[] fs = tmp.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        tmp.delete();
    }
}
