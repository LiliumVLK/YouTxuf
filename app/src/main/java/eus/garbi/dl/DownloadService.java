package eus.garbi.dl;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

import eus.garbi.R;

/** Descargas en segundo plano: bajar, unir, convertir y guardar en «YouTube P». */
public class DownloadService extends Service {
    public static final String CH = "descargas";
    private static final LinkedBlockingQueue<Job> queue = new LinkedBlockingQueue<>();
    private static final List<Job> active = new ArrayList<>();
    private static int nextNid = 3000;

    /** Avisos para la app (terminado / error). */
    public interface Listener { void onDone(Job j, File f, String error); }
    public static volatile Listener listener;

    private Thread worker;
    private NotificationManager nm;
    private PowerManager.WakeLock wl;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private static boolean moved;
    public static File root() {
        File n = new File(Environment.getExternalStorageDirectory(), "YouTxuf");
        if (!moved) migrate(n);
        return n;
    }

    /** La carpeta antigua «YouTube P» pasa a llamarse «YouTxuf»; si ya existen las dos, se mueve lo de dentro sin pisar nada. */
    private static synchronized void migrate(File n) {
        if (moved) return;
        try {
            File o = new File(Environment.getExternalStorageDirectory(), "YouTube P");
            if (!o.exists()) { moved = true; return; }
            if (!n.exists() && o.renameTo(n)) { moved = true; return; }
            if (moveInto(o, n)) moved = true;      // si falta el permiso, se vuelve a intentar la próxima vez
        } catch (Exception ignored) { }
    }

    private static boolean moveInto(File from, File to) {
        if (!to.exists() && !to.mkdirs()) return false;
        File[] fs = from.listFiles();
        if (fs == null) return false;
        boolean all = true;
        for (File f : fs) {
            File d = new File(to, f.getName());
            if (f.isDirectory()) { if (d.isFile() || !moveInto(f, d)) all = false; continue; }
            if (d.exists()) {       // mismo nombre en las dos: se guarda con otro nombre, no se pisa
                String nm = f.getName(); int i = nm.lastIndexOf('.');
                d = new File(to, (i > 0 ? nm.substring(0, i) : nm) + " (2)" + (i > 0 ? nm.substring(i) : ""));
                if (d.exists()) { all = false; continue; }
            }
            if (!f.renameTo(d)) all = false;
        }
        if (all) from.delete();
        return all;
    }
    public static File videoDir() { return new File(root(), "videos"); }
    public static File musicDir() { return new File(root(), "música"); }

    public static void ensureDirs() {
        try { videoDir().mkdirs(); musicDir().mkdirs(); } catch (Exception ignored) { }
    }

    public static synchronized void enqueue(Context c, Job j) {
        j.nid = nextNid++;
        queue.add(j);
        synchronized (active) { active.add(j); }
        Intent i = new Intent(c, DownloadService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    public static int pending() { synchronized (active) { return active.size(); } }

    /** Copia de las descargas en curso (para la pantalla de descargas). */
    public static List<Job> snapshot() { synchronized (active) { return new ArrayList<>(active); } }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "Descargas", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        wl = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "YouTxuf:dl");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "cancel".equals(intent.getAction())) {
            int nid = intent.getIntExtra("nid", -1);
            synchronized (active) { for (Job j : active) if (j.nid == nid) j.cancel = true; }
            for (Job j : queue) if (j.nid == nid) { j.cancel = true; }
            return START_NOT_STICKY;
        }
        Notification n = progressNote(null, "Preparando descarga…", -1);
        if (Build.VERSION.SDK_INT >= 29) startForeground(2999, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        else startForeground(2999, n);
        if (worker == null || !worker.isAlive()) {
            worker = new Thread(this::loop, "descargas");
            worker.start();
        }
        return START_NOT_STICKY;
    }

    private void loop() {
        try { wl.acquire(6 * 60 * 60 * 1000L); } catch (Exception ignored) { }
        while (true) {
            Job j = queue.poll();
            if (j == null) break;
            File result = null;
            String err = null;
            if (j.cancel) err = "Cancelado";
            else {
                try { result = run(j); }
                catch (Throwable t) { err = j.cancel ? "Cancelado" : (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()); }
            }
            synchronized (active) { active.remove(j); }
            nm.cancel(j.nid);
            finishNote(j, result, err);
            final File fr = result; final String fe = err;
            ui.post(() -> { Listener l = listener; if (l != null) l.onDone(j, fr, fe); });
        }
        try { if (wl.isHeld()) wl.release(); } catch (Exception ignored) { }
        ui.post(() -> { stopForeground(true); stopSelf(); });
    }

    // ------------------------------------------------------------------ trabajo

    private File run(Job j) throws Exception {
        ensureDirs();
        File tmp = new File(getExternalCacheDir() != null ? getExternalCacheDir() : getCacheDir(), "dl");
        tmp.mkdirs();
        String base = safe(j.title);
        boolean clip = j.clipTo > j.clipFrom && j.clipTo > 0;
        if (clip) base = base + " (recorte " + clipName(j.clipFrom) + " a " + clipName(j.clipTo) + ")";
        MediaOps.clipFromUs = clip ? (long) (j.clipFrom * 1e6) : 0;
        MediaOps.clipToUs = clip ? (long) (j.clipTo * 1e6) : 0;
        try {
            if (j.video) {
                File v = new File(tmp, j.nid + "_v"), a = j.aUrl == null ? null : new File(tmp, j.nid + "_a");
                long total = Math.max(0, j.vLen) + (a == null ? 0 : Math.max(0, j.aLen));
                AtomicLong done = new AtomicLong();
                step(j, "Descargando", 0);
                ExecutorService two = Executors.newFixedThreadPool(2);
                Future<?> fv = two.submit(() -> { fetch(j.vUrl, j.vLen, v, j, done, total); return null; });
                Future<?> fa = a == null ? null : two.submit(() -> { fetch(j.aUrl, j.aLen, a, j, done, total); return null; });
                try { fv.get(); if (fa != null) fa.get(); }
                catch (java.util.concurrent.ExecutionException e) { throw (e.getCause() instanceof Exception) ? (Exception) e.getCause() : e; }
                finally { two.shutdownNow(); }
                check(j);
                File out = unique(videoDir(), base, j.container);
                final String ph = clip ? "Recortando" : "Uniendo vídeo y audio";
                step(j, ph, 0);
                try {
                    MediaOps.mux(v, a != null ? a : v, out, j.container.equals("webm"), j.dur, f -> { check(j); step(j, ph, (int) (f * 100)); });
                } catch (Exception e) { out.delete(); throw e; }
                if (j.subUrl != null && !clip) {      // los subtítulos del vídeo entero no cuadrarían con el trozo
                    try {
                        String vtt = get(j.subUrl);
                        File srt = new File(videoDir(), out.getName().replaceAll("\\.[^.]+$", "") + "." + j.subLang + ".srt");
                        try (FileOutputStream fo = new FileOutputStream(srt)) { fo.write(AudioOut.vttToSrt(vtt).getBytes(StandardCharsets.UTF_8)); }
                    } catch (Exception ignored) { }
                }
                v.delete(); if (a != null) a.delete();
                scan(out);
                return out;
            } else {
                File src = new File(tmp, j.nid + "_s");
                AtomicLong done = new AtomicLong();
                step(j, "Descargando", 0);
                fetch(j.aUrl, j.aLen, src, j, done, Math.max(0, j.aLen));
                check(j);
                String ext = j.fmt.equals("aac") ? "m4a" : j.fmt;
                File out = unique(musicDir(), base, ext);
                String comment = "https://youtu.be/" + j.vid;
                String phase = "Convirtiendo a " + j.fmt.toUpperCase();
                step(j, phase, 0);
                MediaOps.Progress pr = f -> { check(j); step(j, phase, (int) (f * 100)); };
                try {
                    switch (j.fmt) {
                        case "opus": MediaOps.copyOpus(src, out, j.title, j.artist, j.year, comment, pr); break;
                        case "aac": MediaOps.copyAac(src, out, pr); break;
                        case "mp3": {
                            byte[] id3 = j.tags ? AudioOut.id3(j.title, j.artist, "", j.year, comment, cover(j)) : null;
                            MediaOps.transcode(src, j.rate, j.channels, MediaOps.mp3(out, j.kbps, j.stereoMode, id3), pr, j);
                            break;
                        }
                        case "wav": MediaOps.transcode(src, j.rate, j.channels, MediaOps.wav(out, j.bits, j.title, j.artist, j.year), pr, j); break;
                        case "flac": MediaOps.transcode(src, j.rate, j.channels, MediaOps.flac(out, j.bits, j.flacLevel), pr, j); break;
                        default: MediaOps.transcode(src, j.rate, j.channels, MediaOps.aac(out, j.kbps), pr, j); break;
                    }
                } catch (Exception e) { out.delete(); throw e; }
                src.delete();
                scan(out);
                return out;
            }
        } finally {
            MediaOps.clipFromUs = 0; MediaOps.clipToUs = 0;
            File[] l = tmp.listFiles();
            if (l != null) for (File f : l) if (f.getName().startsWith(j.nid + "_")) f.delete();
        }
    }

    private static String clipName(double s) {
        int t = (int) Math.round(s), h = t / 3600, m = (t % 3600) / 60, x = t % 60;
        return (h > 0 ? h + "h" : "") + m + "m" + (x < 10 ? "0" : "") + x + "s";
    }

    private static void check(Job j) throws IOException { if (j.cancel) throw new IOException("Cancelado"); }

    /** Descarga por trozos en paralelo (YouTube limita las peticiones grandes). */
    private void fetch(String url, long len, File f, Job j, AtomicLong done, long total) throws Exception {
        if (len <= 0) len = probeLength(url);
        final long L = len;
        final int CHUNK = 4 << 20;
        try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
            raf.setLength(0);
            if (L <= 0) {   // sin tamaño conocido: de una vez
                HttpURLConnection c = open(url, -1, -1);
                try (InputStream in = c.getInputStream()) {
                    byte[] b = new byte[1 << 16]; int n;
                    while ((n = in.read(b)) > 0) { check(j); raf.write(b, 0, n); done.addAndGet(n); }
                }
                return;
            }
            raf.setLength(L);
            int parts = (int) ((L + CHUNK - 1) / CHUNK);
            ExecutorService pool = Executors.newFixedThreadPool(Math.min(4, parts));
            List<Future<?>> fs = new ArrayList<>();
            final Object lock = new Object();
            for (int p = 0; p < parts; p++) {
                final long a = (long) p * CHUNK, b = Math.min(L, a + CHUNK) - 1;
                fs.add(pool.submit(() -> {
                    int tries = 0;
                    while (true) {
                        long got = 0;
                        try {
                            HttpURLConnection c = open(url, a, b);
                            int code = c.getResponseCode();
                            if (code >= 400) {
                                android.net.Uri du = android.net.Uri.parse(url);
                                throw new IOException("HTTP " + code + " (" + du.getQueryParameter("c") + ", itag " + du.getQueryParameter("itag")
                                        + (du.getQueryParameter("pot") != null ? ", con pot" : "") + (du.getQueryParameter("n") != null ? ", n" : "") + ")");
                            }
                            try (InputStream in = c.getInputStream()) {
                                byte[] buf = new byte[1 << 16]; int n;
                                long pos = a;
                                while ((n = in.read(buf)) > 0) {
                                    check(j);
                                    synchronized (lock) { raf.seek(pos); raf.write(buf, 0, n); }
                                    pos += n; got += n;
                                    long d = done.addAndGet(n);
                                    if (total > 0) step(j, "Descargando", (int) (d * 100 / total));
                                }
                            }
                            if (got < b - a + 1) throw new IOException("Descarga incompleta");
                            return null;
                        } catch (Exception e) {
                            done.addAndGet(-got);
                            if (j.cancel || ++tries >= 4) throw e;
                            Thread.sleep(800L * tries);
                        }
                    }
                }));
            }
            try { for (Future<?> fu : fs) fu.get(); }
            catch (java.util.concurrent.ExecutionException e) { throw (e.getCause() instanceof Exception) ? (Exception) e.getCause() : e; }
            finally { pool.shutdownNow(); }
        }
    }

    private static HttpURLConnection open(String url, long a, long b) throws IOException {
        String u = url;
        if (a >= 0) u += (url.contains("?") ? "&" : "?") + "range=" + a + "-" + b;
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", Extract.UA);
        return c;
    }

    private static long probeLength(String url) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestProperty("User-Agent", Extract.UA);
            c.setRequestProperty("Range", "bytes=0-0");
            c.getResponseCode();
            String cr = c.getHeaderField("Content-Range");
            c.disconnect();
            if (cr != null && cr.contains("/")) return Long.parseLong(cr.substring(cr.indexOf('/') + 1).trim());
        } catch (Exception ignored) { }
        return -1;
    }

    private static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", Extract.UA);
        try (InputStream in = c.getInputStream()) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }
    }

    private static byte[] cover(Job j) {
        for (String q : new String[]{"maxresdefault", "sddefault", "hqdefault"}) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://i.ytimg.com/vi/" + j.vid + "/" + q + ".jpg").openConnection();
                c.setConnectTimeout(8000);
                if (c.getResponseCode() != 200) continue;
                try (InputStream in = c.getInputStream()) {
                    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[16384]; int n;
                    while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                    if (b.size() > 2000) return b.toByteArray();
                }
            } catch (Exception ignored) { }
        }
        return null;
    }

    static String safe(String t) {
        String s = (t == null ? "video" : t).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        if (s.startsWith(".")) s = "_" + s;
        if (s.length() > 120) s = s.substring(0, 120).trim();
        return s.isEmpty() ? "video" : s;
    }

    static File unique(File dir, String base, String ext) {
        File f = new File(dir, base + "." + ext);
        int k = 2;
        while (f.exists()) f = new File(dir, base + " " + k++ + "." + ext);
        return f;
    }

    private void scan(File f) {
        try { MediaScannerConnection.scanFile(this, new String[]{f.getAbsolutePath()}, null, null); } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------ notificaciones

    private long lastNote;

    private void step(Job j, String phase, int pct) {
        if (pct == j.pct && phase.equals(j.phase)) return;
        j.phase = phase;
        j.pct = pct;
        long now = System.currentTimeMillis();
        if (now - lastNote < 400 && pct < 100) return;
        lastNote = now;
        nm.notify(2999, progressNote(j, phase, pct));
    }

    private Notification progressNote(Job j, String text, int pct) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false);
        int left = pending();
        b.setContentTitle(j == null ? "Descargas" : j.title);
        b.setContentText(text + (pct >= 0 ? " · " + pct + " %" : "") + (left > 1 ? " · " + (left - 1) + " en cola" : ""));
        b.setProgress(100, Math.max(0, pct), pct < 0);
        if (j != null) {
            Intent c = new Intent(this, DownloadService.class).setAction("cancel").putExtra("nid", j.nid);
            PendingIntent pi = PendingIntent.getService(this, j.nid, c, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.addAction(new Notification.Action.Builder(null, "Cancelar", pi).build());
        }
        return b.build();
    }

    private void finishNote(Job j, File f, String err) {
        if ("Cancelado".equals(err)) return;
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat).setAutoCancel(true);
        if (f != null) {
            b.setContentTitle("Descargado").setContentText(j.title + " · YouTxuf/" + f.getParentFile().getName());
            try {
                Uri u = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".files", f);
                Intent v = new Intent(Intent.ACTION_VIEW).setDataAndType(u, j.video ? "video/*" : "audio/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                b.setContentIntent(PendingIntent.getActivity(this, j.nid, Intent.createChooser(v, "Abrir con").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } catch (Exception ignored) { }
        } else {
            b.setContentTitle("No se pudo descargar").setContentText(j.title + " · " + err);
        }
        nm.notify(j.nid, b.build());
    }
}
