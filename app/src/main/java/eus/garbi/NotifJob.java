package eus.garbi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cada ~15 minutos mira tus notificaciones de YouTube y avisa en el móvil de las nuevas (como la app oficial). */
public class NotifJob extends JobService {
    static final int JOB_ID = 4711;
    static final String CH = "avisos_yt";

    /** Programa la comprobación periódica (una sola vez; se mantiene tras reiniciar). */
    public static void schedule(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB_ID) return;
            JobInfo ji = new JobInfo.Builder(JOB_ID, new ComponentName(c, NotifJob.class))
                    .setPeriodic(15 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            js.schedule(ji);
        } catch (Throwable ignored) { }
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            try { check(getApplicationContext(), true); } catch (Throwable ignored) { }
            jobFinished(p, false);
        }, "avisos").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }

    // ------------------------------------------------------------------ comprobación

    static void check(Context c, boolean notify) throws Exception {
        String ck = android.webkit.CookieManager.getInstance().getCookie("https://www.youtube.com");
        if (ck == null || (MainActivity.cookieVal(ck, "SAPISID").isEmpty() && MainActivity.cookieVal(ck, "__Secure-3PAPISID").isEmpty())) return;
        SharedPreferences pr = c.getSharedPreferences("garbi", MODE_PRIVATE);
        if (notify && !pr.getBoolean("notifOn", true)) return;
        JSONObject yc;
        try { yc = new JSONObject(pr.getString("ytcfg", "{}")); } catch (Exception e) { yc = new JSONObject(); }
        String body = request(ck, yc, true);
        if (!body.contains("notificationRenderer")) { String b2 = request(ck, yc, false); if (b2.contains("notificationRenderer")) body = b2; }
        if (!body.contains("notificationRenderer")) return;
        List<JSONObject> items = new ArrayList<>();
        collect(new JSONObject(body), items, 0);
        if (items.isEmpty()) return;
        String seenRaw = pr.getString("notifSeen", null);
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        if (seenRaw != null && !seenRaw.isEmpty()) seen.addAll(Arrays.asList(seenRaw.split("\n")));
        boolean first = seenRaw == null;
        List<JSONObject> fresh = new ArrayList<>();
        for (JSONObject n : items) {
            String id = n.optString("notificationId", "");
            if (id.isEmpty()) id = String.valueOf(text(n.optJSONObject("shortMessage")).hashCode());
            if (seen.add(id) && !n.optBoolean("read", false)) fresh.add(n);
        }
        /* se guardan las 400 últimas */
        List<String> all = new ArrayList<>(seen);
        if (all.size() > 400) all = all.subList(all.size() - 400, all.size());
        pr.edit().putString("notifSeen", String.join("\n", all)).apply();
        if (first || !notify || fresh.isEmpty()) return;     /* la primera vez solo se apuntan, sin avisar de lo viejo */
        NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, I18n.t("Notificaciones de YouTxuf"), NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription(I18n.t("Respuestas, me gusta, menciones y vídeos nuevos de tus canales"));
            nm.createNotificationChannel(ch);
        }
        int shown = 0;
        for (JSONObject n : fresh) {
            if (shown++ >= 5) break;
            String msg = text(n.optJSONObject("shortMessage")).replaceAll("[\\s\\u00a0\\u202f]+", " ").trim();
            String when = text(n.optJSONObject("sentTimeText"));
            String url = targetUrl(n, msg);
            // categorías que has desactivado en Configuración › Notificaciones
            if (!pr.getBoolean(category(msg), true)) { shown--; continue; }
            Intent it = new Intent(c, MainActivity.class).putExtra("garbiNotif", url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            it.setData(Uri.parse("garbi://aviso/" + msg.hashCode()));   /* intent distinto por aviso */
            PendingIntent pi = PendingIntent.getActivity(c, msg.hashCode(), it, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            boolean quiet = quietNow(pr);
            if (quiet && Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH + "_q") == null) {
                NotificationChannel q = new NotificationChannel(CH + "_q", I18n.t("Notificaciones de YouTxuf (en silencio)"), NotificationManager.IMPORTANCE_LOW);
                q.setDescription(I18n.t("Las mismas notificaciones, sin sonido ni vibración, en las horas de silencio"));
                nm.createNotificationChannel(q);
            }
            Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, quiet ? CH + "_q" : CH) : new Notification.Builder(c);
            b.setSmallIcon(R.drawable.ic_stat).setContentTitle("YouTxuf").setContentText(msg)
                    .setStyle(new Notification.BigTextStyle().bigText(msg)).setSubText(when)
                    .setAutoCancel(true).setContentIntent(pi).setColor(0xFFFF0000).setGroup("yt");
            Bitmap av = avatar(n);
            if (av != null) b.setLargeIcon(av);
            nm.notify(("yt" + msg).hashCode(), b.build());
        }
    }

    /** De qué tipo es un aviso, para los interruptores de Configuración › Notificaciones. */
    static String category(String m) {
        String l = m.toLowerCase(java.util.Locale.ROOT);
        if (l.contains("mencion") || l.contains("mention")) return "nMentions";
        if (l.contains("coment") || l.contains("respond") || l.contains("me gusta") || l.contains("corazón") || l.contains("reply") || l.contains("liked")) return "nComments";
        if (l.startsWith("para ti") || l.contains("recomend") || l.contains("podría gustarte") || l.contains("te puede interesar")) return "nRecos";
        return "nSubs";
    }

    /** «Desactivar sonidos y vibraciones» de 22:00 a 8:00. */
    static boolean quietNow(SharedPreferences pr) {
        if (!pr.getBoolean("nQuiet", false)) return false;
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return h >= 22 || h < 8;
    }

    private static String request(String ck, JSONObject yc, boolean withSession) {
        try {
            String origin = "https://www.youtube.com";
            long ts = System.currentTimeMillis() / 1000;
            String ds = yc.optString("DATASYNC_ID", "");
            String delegated = yc.optString("DELEGATED_SESSION_ID", ""), user = yc.optString("USER_SESSION_ID", "");
            if (ds.contains("||")) {
                String[] parts = ds.split("\\|\\|", -1);
                if (delegated.isEmpty() && parts.length > 0) delegated = parts[0];
                if (user.isEmpty() && parts.length > 1) user = parts[1];
            } else if (user.isEmpty()) user = ds;
            String us = withSession ? user : "";
            String[][] sids = {{"SAPISIDHASH", MainActivity.cookieVal(ck, "SAPISID").isEmpty() ? MainActivity.cookieVal(ck, "__Secure-3PAPISID") : MainActivity.cookieVal(ck, "SAPISID")},
                    {"SAPISID1PHASH", MainActivity.cookieVal(ck, "__Secure-1PAPISID")}, {"SAPISID3PHASH", MainActivity.cookieVal(ck, "__Secure-3PAPISID")}};
            StringBuilder auth = new StringBuilder();
            for (String[] sd : sids) {
                if (sd[1].isEmpty()) continue;
                String in = (us.isEmpty() ? "" : us + " ") + ts + " " + sd[1] + " " + origin;
                if (auth.length() > 0) auth.append(' ');
                auth.append(sd[0]).append(' ').append(ts).append('_').append(MainActivity.sha1Hex(in)).append(us.isEmpty() ? "" : "_u");
            }
            JSONObject cl = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20251201.01.00").put("hl", "es".equals(I18n.lang()) || "eu".equals(I18n.lang()) ? "es" : "en").put("gl", I18n.gl());
            String visitor = yc.optString("VISITOR_DATA", "");
            if (!visitor.isEmpty()) cl.put("visitorData", visitor);
            JSONObject req = new JSONObject().put("notificationsMenuRequestType", "NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX")
                    .put("context", new JSONObject().put("client", cl).put("user", new JSONObject().put("lockedSafetyMode", false)));
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(origin + "/youtubei/v1/notification/get_notification_menu?prettyPrint=false").openConnection();
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setConnectTimeout(12000); c.setReadTimeout(15000);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Cookie", ck);
            if (auth.length() > 0) c.setRequestProperty("Authorization", auth.toString());
            c.setRequestProperty("Origin", origin); c.setRequestProperty("X-Origin", origin); c.setRequestProperty("Referer", origin + "/");
            String idx = yc.optString("SESSION_INDEX", "");
            c.setRequestProperty("X-Goog-AuthUser", idx.isEmpty() ? "0" : idx);
            if (!delegated.isEmpty() && withSession) c.setRequestProperty("X-Goog-PageId", delegated);
            if (!visitor.isEmpty()) c.setRequestProperty("X-Goog-Visitor-Id", visitor);
            c.setRequestProperty("X-Youtube-Bootstrap-Logged-In", "true");
            c.setRequestProperty("X-Youtube-Client-Name", "1");
            c.setRequestProperty("X-Youtube-Client-Version", "2.20251201.01.00");
            c.setRequestProperty("User-Agent", eus.garbi.dl.Extract.UA);
            try (java.io.OutputStream o = c.getOutputStream()) { o.write(req.toString().getBytes(StandardCharsets.UTF_8)); }
            int code = c.getResponseCode();
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384]; int n;
                while (in != null && (n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return bo.toString("UTF-8");
            }
        } catch (Exception e) { return ""; }
    }

    private static void collect(Object o, List<JSONObject> out, int d) {
        if (d > 25 || o == null) return;
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            JSONObject nr = j.optJSONObject("notificationRenderer");
            if (nr != null) { out.add(nr); return; }
            Iterator<String> it = j.keys();
            while (it.hasNext()) collect(j.opt(it.next()), out, d + 1);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) collect(a.opt(i), out, d + 1);
        }
    }

    static String text(JSONObject t) {
        if (t == null) return "";
        if (t.has("simpleText")) return t.optString("simpleText");
        JSONArray r = t.optJSONArray("runs");
        if (r == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.length(); i++) sb.append(r.optJSONObject(i) == null ? "" : r.optJSONObject(i).optString("text"));
        return sb.toString();
    }

    private static final Pattern UG = Pattern.compile("(Ug[A-Za-z0-9_-]{20,})");

    /* lo mismo que hace el panel de notificaciones de la app: vídeo, o solo el cajón de comentarios */
    private static void scan(Object o, String[] f, int d) {   // f = {url, vid, lc}
        if (o == null || d > 12) return;
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            Iterator<String> it = j.keys();
            while (it.hasNext()) {
                String k = it.next(); Object v = j.opt(k);
                if (v instanceof String) {
                    String s = (String) v;
                    if (k.equals("url") && s.startsWith("/") && f[0].isEmpty() && !s.startsWith("/youtubei/")) f[0] = s;
                    else if (k.equals("videoId") && f[1].isEmpty()) f[1] = s;
                    else if (k.matches("linkedCommentId|commentId|lc|highlightedCommentId|parentCommentId") && f[2].isEmpty()) f[2] = s;
                    if (f[2].isEmpty()) {
                        Matcher m = UG.matcher(s);
                        if (m.find()) f[2] = m.group(1);
                        else if (s.length() > 20 && s.matches("[A-Za-z0-9_%=-]+")) {
                            try { String dec = new String(Base64.decode(Uri.decode(s), Base64.URL_SAFE), StandardCharsets.ISO_8859_1); Matcher m2 = UG.matcher(dec); if (m2.find()) f[2] = m2.group(1); } catch (Exception ignored) { }
                        }
                    }
                } else scan(v, f, d + 1);
            }
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) scan(a.opt(i), f, d + 1);
        }
    }

    static String targetUrl(JSONObject n, String msg) {
        String[] f = {"", "", ""};
        scan(n.optJSONObject("navigationEndpoint"), f, 0);
        if (f[0].isEmpty() && f[1].isEmpty()) scan(n, f, 0);
        String u = f[0];
        if (u.isEmpty() && !f[1].isEmpty()) u = "/watch?v=" + f[1];
        if (u.isEmpty()) return "https://m.youtube.com/";
        String ep = String.valueOf(n.optJSONObject("navigationEndpoint"));
        boolean isC = ep.contains("omment") || !f[2].isEmpty() || msg.toLowerCase().matches(".*(me ?gusta|respond|coment|menci|reply|replied|liked|like).*");
        Matcher sm = Pattern.compile("^/shorts/([\\w-]{6,})").matcher(u);
        if (isC && sm.find()) u = "/watch?v=" + sm.group(1);
        if (isC && u.startsWith("/watch")) {
            if (!u.contains("lc=") && !f[2].isEmpty()) u += "&lc=" + Uri.encode(f[2]);
            u += "&garbi_c=1";
            int ci = msg.indexOf(':');
            String sn = ci >= 0 ? msg.substring(ci + 1) : "";
            sn = sn.replaceAll("^[\\s\"'“”«»„‟＂‘’]+", "").replaceAll("[\\s\"'“”«»„‟＂‘’]+$", "").replaceAll("(…|\\.\\.\\.)\\s*$", "").trim();
            if (sn.length() > 50) sn = sn.substring(0, 50);
            if (sn.length() >= 6) u += "&gq=" + Uri.encode(sn);
            if (msg.toLowerCase().matches(".*(respond|replied|reply).*")) u += "&gr=1";
        }
        return "https://m.youtube.com" + u;
    }

    /* foto del canal, redonda */
    private static Bitmap avatar(JSONObject n) {
        try {
            JSONArray th = n.optJSONObject("thumbnail").optJSONArray("thumbnails");
            String url = th.optJSONObject(th.length() - 1).optString("url");
            if (url.startsWith("//")) url = "https:" + url;
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            Bitmap b = BitmapFactory.decodeStream(c.getInputStream());
            if (b == null) return null;
            int s = Math.min(b.getWidth(), b.getHeight());
            Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            cv.drawCircle(s / 2f, s / 2f, s / 2f, p);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            cv.drawBitmap(b, (s - b.getWidth()) / 2f, (s - b.getHeight()) / 2f, p);
            return out;
        } catch (Exception e) { return null; }
    }
}
