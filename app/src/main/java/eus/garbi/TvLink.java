package eus.garbi;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Encontrar las teles de la Wi-Fi que tienen YouTxuf TV y mandarles un vídeo (ver RxService en la app de la tele). */
final class TvLink {
    static final int HTTP_PORT = 47823, UDP_PORT = 47824;

    static final class Tv {
        final String ip, name; final int port;
        Tv(String ip, int port, String name) { this.ip = ip; this.port = port; this.name = name; }
    }

    interface Found { void onTvs(List<Tv> tvs); }
    interface Sent { void done(boolean ok, boolean opened); }

    private static final Handler ui = new Handler(Looper.getMainLooper());

    private TvLink() { }

    /** Busca ~1,6 s: pregunta a toda la red y, por si el router no deja, a las teles ya conocidas. Avisa cada vez que aparece una. */
    static void discover(Context ctx, Found cb) {
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            final Map<String, Tv> out = Collections.synchronizedMap(new LinkedHashMap<>());
            // las que ya se usaron alguna vez: preguntarles directamente
            for (String ip : App.prefs.getString("tvIps", "").split(",")) {
                if (ip.isEmpty()) continue;
                final String fip = ip;
                new Thread(() -> { Tv t = info(fip, HTTP_PORT); if (t != null && out.put(t.ip, t) == null) post(cb, out); }).start();
            }
            WifiManager.MulticastLock lock = null;
            DatagramSocket s = null;
            try {
                WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
                if (wm != null) { lock = wm.createMulticastLock("youtxuf"); lock.setReferenceCounted(false); lock.acquire(); }
                s = new DatagramSocket();
                s.setBroadcast(true);
                byte[] q = "YOUTXUF_TV?".getBytes(StandardCharsets.UTF_8);
                Set<InetAddress> targets = new LinkedHashSet<>();
                targets.add(InetAddress.getByName("255.255.255.255"));
                try {
                    for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                        if (ni.isLoopback() || !ni.isUp()) continue;
                        for (InterfaceAddress ia : ni.getInterfaceAddresses()) if (ia.getBroadcast() != null) targets.add(ia.getBroadcast());
                    }
                } catch (Exception ignored) { }
                long end = System.currentTimeMillis() + 1600, nextAsk = 0;
                byte[] buf = new byte[256];
                while (System.currentTimeMillis() < end) {
                    if (System.currentTimeMillis() >= nextAsk) {
                        nextAsk = System.currentTimeMillis() + 500;
                        for (InetAddress t : targets) try { s.send(new DatagramPacket(q, q.length, t, UDP_PORT)); } catch (Exception ignored) { }
                    }
                    try {
                        s.setSoTimeout(200);
                        DatagramPacket p = new DatagramPacket(buf, buf.length);
                        s.receive(p);
                        String a = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                        if (!a.startsWith("YOUTXUF_TV!")) continue;
                        String[] parts = a.substring(11).split("\\|", 2);
                        int port = HTTP_PORT;
                        try { port = Integer.parseInt(parts[0].trim()); } catch (Exception ignored) { }
                        String name = parts.length > 1 && !parts[1].trim().isEmpty() ? parts[1].trim() : I18n.t("Tele");
                        String ip = p.getAddress().getHostAddress();
                        if (out.put(ip, new Tv(ip, port, name)) == null) post(cb, out);
                    } catch (SocketTimeoutException ignored) { }
                }
            } catch (Exception ignored) {
            } finally {
                if (s != null) s.close();
                try { if (lock != null) lock.release(); } catch (Exception ignored) { }
            }
            post(cb, out);
        }, "ytx-find").start();
    }

    private static void post(Found cb, Map<String, Tv> out) {
        final List<Tv> l;
        synchronized (out) { l = new ArrayList<>(out.values()); }
        ui.post(() -> cb.onTvs(l));
    }

    private static String get(String url, int timeout) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(timeout); c.setReadTimeout(timeout);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[1024]; int n;
            while ((n = in.read(b)) > 0 && o.size() < 8192) o.write(b, 0, n);
            return o.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    private static Tv info(String ip, int port) {
        try {
            JSONObject j = new JSONObject(get("http://" + ip + ":" + port + "/info", 900));
            if (!"youtxuf-tv".equals(j.optString("app"))) return null;
            return new Tv(ip, port, j.optString("name", I18n.t("Tele")));
        } catch (Exception e) { return null; }
    }

    /** Manda el vídeo a esa tele. opened=false: lo ha recibido pero no ha podido ponerse en pantalla (falta su permiso). */
    static void play(Tv tv, String vid, double startSec, Sent cb) {
        new Thread(() -> {
            boolean ok = false, opened = false;
            try {
                JSONObject j = new JSONObject(get("http://" + tv.ip + ":" + tv.port + "/play?v=" + vid + "&t=" + (long) Math.max(0, startSec), 3500));
                ok = j.optBoolean("ok"); opened = j.optBoolean("opened");
            } catch (Exception ignored) { }
            if (ok) {      // recordarla, por si otro día la red no deja buscar
                Set<String> ips = new LinkedHashSet<>();
                ips.add(tv.ip);
                for (String ip : App.prefs.getString("tvIps", "").split(",")) if (!ip.isEmpty() && ips.size() < 4) ips.add(ip);
                App.prefs.edit().putString("tvIps", String.join(",", ips)).apply();
            }
            final boolean fo = ok, fop = opened;
            ui.post(() -> cb.done(fo, fop));
        }, "ytx-send").start();
    }
}
