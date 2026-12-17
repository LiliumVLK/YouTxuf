package eus.garbi;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import eus.garbi.dl.DownloadService;
import eus.garbi.dl.Extract;
import eus.garbi.dl.Job;

/** Hoja de descarga: todas las opciones de formato, calidad, fps, tasa de bits… */
final class DlSheet {
    private final MainActivity a;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final SharedPreferences pr;

    private String id = "";
    private StreamInfo info;
    private LinearLayout box;
    private ScrollView scroll;
    private Job pendingJob;

    // estado elegido
    private String tab, cont, fmt, vKey, aKey, lang, sub, srcKey;
    private int kbpsMp3, vbrQ, kbpsAac, rate, ch, stereoMode, bits, flacLevel;
    private boolean vbr, tags;
    // recorte: guardar solo un trozo
    private boolean clipOn;
    private double clipA, clipB;

    DlSheet(MainActivity a) {
        this.a = a;
        pr = a.getSharedPreferences("garbi", 0);
        DownloadService.listener = (j, f, err) -> {
            if (f != null) a.dlDone(I18n.t("Descargado en YouTxuf/") + f.getParentFile().getName());
            else if (!I18n.t("Cancelado").equals(err)) a.dlSnack(I18n.t("No se pudo descargar: ") + err);
        };
        if (hasStorage()) DownloadService.ensureDirs();
    }

    // ------------------------------------------------------------------ abrir

    void open(String vid, String title) {
        if (vid == null || vid.isEmpty()) { a.dlSnack(I18n.t("No hay ningún vídeo para descargar")); return; }
        id = vid;
        info = null;
        clipOn = false; clipA = 0; clipB = 0;
        LinearLayout sheet = a.dlSheetView();
        sheet.removeAllViews();
        View handle = new View(a);
        handle.setBackgroundResource(R.drawable.handle);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(36), dp(4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.bottomMargin = dp(8);
        sheet.addView(handle, hl);
        TextView h = text(I18n.t("Descargar"), 17, Th.c(0xFFF1F1F1));
        h.setPadding(dp(20), dp(4), dp(20), 0);
        sheet.addView(h);
        TextView t = text(title == null ? "" : title, 12, Th.c(0xFFAAAAAA));
        t.setPadding(dp(20), dp(2), dp(20), dp(8));
        t.setMaxLines(2);
        sheet.addView(t);
        scroll = new ScrollView(a) {
            @Override protected void onMeasure(int w, int hs) {
                int max = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.68f);
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(max, View.MeasureSpec.AT_MOST));
            }
        };
        scroll.setVerticalScrollBarEnabled(false);
        box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        MinimalSpinner sp = new MinimalSpinner(a, null);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(36), dp(36));
        sl.gravity = Gravity.CENTER_HORIZONTAL;
        sl.topMargin = dp(24); sl.bottomMargin = dp(28);
        box.addView(sp, sl);
        TextView wait = text(I18n.t("Buscando todos los formatos…"), 12, Th.c(0xFF888888));
        wait.setGravity(Gravity.CENTER);
        box.addView(wait, new LinearLayout.LayoutParams(-1, -2));
        a.dlShowSheet();
        final String want = vid;
        bg.execute(() -> {
            try {
                StreamInfo i = Extract.info(want);
                ui.post(() -> { if (want.equals(id) && a.dlSheetOpen()) { info = i; loadState(); render(); } });
            } catch (Throwable e) {
                ui.post(() -> {
                    if (!want.equals(id) || box == null) return;
                    box.removeAllViews();
                    if (a.canRecord(want)) {
                        // la única forma que queda: guardar lo que reproduce la página de YouTube
                        TextView ex = text(I18n.t("YouTxuf no deja bajar este vídeo directamente, pero se puede guardar mientras la app lo reproduce ")
                                + I18n.t("(deprisa y en silencio, hasta 1080p). Tarda un poco."), 13, Th.c(0xFFDDDDDD));
                        ex.setPadding(dp(20), dp(16), dp(20), dp(12));
                        box.addView(ex);
                        TextView go = text(I18n.t("Descargar grabando"), 15, Th.c(0xFF0F0F0F));
                        go.setGravity(Gravity.CENTER);
                        GradientDrawable gd = new GradientDrawable();
                        gd.setColor(Th.c(0xFFF1F1F1));
                        gd.setCornerRadius(dp(24));
                        go.setBackground(gd);
                        go.setPadding(0, dp(13), 0, dp(13));
                        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
                        gl.setMargins(dp(20), dp(4), dp(20), dp(12));
                        go.setOnClickListener(v -> { a.dlClose(); a.startRecDownload(); });
                        box.addView(go, gl);
                    }
                    TextView er = text(I18n.t("No se han podido leer los formatos de este vídeo.\n") + (e.getMessage() == null ? "" : e.getMessage()), a.canRecord(want) ? 11 : 13, Th.c(0xFF888888));
                    er.setPadding(dp(20), dp(8), dp(20), dp(24));
                    box.addView(er);
                });
            }
        });
    }

    private void loadState() {
        tab = pr.getString("dl_tab", "video");
        cont = pr.getString("dl_cont", "mp4");
        fmt = pr.getString("dl_fmt", "mp3");
        kbpsMp3 = pr.getInt("dl_mp3k", 320);
        vbr = pr.getBoolean("dl_vbr", false);
        vbrQ = pr.getInt("dl_vbrq", 0);
        kbpsAac = pr.getInt("dl_aack", 256);
        rate = pr.getInt("dl_rate", 0);
        ch = pr.getInt("dl_ch", 0);
        stereoMode = pr.getInt("dl_stm", 0);
        bits = pr.getInt("dl_bits", 16);
        flacLevel = pr.getInt("dl_flac", 5);
        tags = pr.getBoolean("dl_tags", true);
        sub = "";
        vKey = null; aKey = null; srcKey = null; lang = null;
    }

    private void saveState() {
        pr.edit().putString("dl_tab", tab).putString("dl_cont", cont).putString("dl_fmt", fmt).putInt("dl_mp3k", kbpsMp3)
                .putBoolean("dl_vbr", vbr).putInt("dl_vbrq", vbrQ).putInt("dl_aack", kbpsAac).putInt("dl_rate", rate).putInt("dl_ch", ch)
                .putInt("dl_stm", stereoMode).putInt("dl_bits", bits).putInt("dl_flac", flacLevel).putBoolean("dl_tags", tags).apply();
    }

    // ------------------------------------------------------------------ datos

    private static boolean http(org.schabi.newpipe.extractor.stream.Stream s) { return s.getDeliveryMethod() == DeliveryMethod.PROGRESSIVE_HTTP; }

    private List<VideoStream> videos() {
        List<VideoStream> l = new ArrayList<>();
        for (VideoStream v : info.getVideoOnlyStreams()) {
            if (!http(v)) continue;
            String c = v.getCodec() == null ? "" : v.getCodec();
            if (cont.equals("mp4")) {
                if (v.getFormat() != MediaFormat.MPEG_4) continue;
                if (c.startsWith("av01") && Build.VERSION.SDK_INT < 34) continue;
            } else if (v.getFormat() != MediaFormat.WEBM) continue;
            l.add(v);
        }
        l.sort((x, y) -> x.getHeight() != y.getHeight() ? y.getHeight() - x.getHeight()
                : x.getFps() != y.getFps() ? y.getFps() - x.getFps() : Long.compare(len(y), len(x)));
        return l;
    }

    private List<AudioStream> audios() {
        List<AudioStream> l = new ArrayList<>();
        for (AudioStream s : info.getAudioStreams()) if (http(s)) l.add(s);
        return l;
    }

    private static String trackId(AudioStream s) { return s.getAudioTrackId() == null ? "" : s.getAudioTrackId(); }

    private Map<String, String> langs() {
        Map<String, String> m = new LinkedHashMap<>();
        for (AudioStream s : audios()) {
            String id = trackId(s);
            if (m.containsKey(id)) continue;
            String n = s.getAudioTrackName();
            if (n == null || n.isEmpty()) n = s.getAudioLocale() != null ? s.getAudioLocale().getDisplayLanguage(I18n.locale()) : I18n.t("Original");
            if (s.getAudioTrackType() != null && s.getAudioTrackType().name().equals("ORIGINAL")) n += " (original)";
            m.put(id, cap(n));
        }
        return m;
    }

    private List<AudioStream> audiosFor(MediaFormat f) {
        if (lang == null) {
            lang = "";
            for (AudioStream s : audios()) if (s.getAudioTrackType() != null && s.getAudioTrackType().name().equals("ORIGINAL")) { lang = trackId(s); break; }
            if (lang.isEmpty() && !audios().isEmpty()) lang = trackId(audios().get(0));
        }
        List<AudioStream> l = new ArrayList<>();
        for (AudioStream s : audios()) if ((f == null || s.getFormat() == f) && trackId(s).equals(lang)) l.add(s);
        l.sort((x, y) -> kb(y) - kb(x));
        return l;
    }

    private static int kb(AudioStream s) { return s.getAverageBitrate() > 0 ? s.getAverageBitrate() : Math.max(0, s.getBitrate() / 1000); }

    private long len(org.schabi.newpipe.extractor.stream.Stream s) {
        try { long l = s.getItagItem() != null ? s.getItagItem().getContentLength() : -1; if (l > 0) return l; } catch (Exception ignored) { }
        int br = s instanceof VideoStream ? ((VideoStream) s).getBitrate() : s instanceof AudioStream ? kb((AudioStream) s) * 1000 : 0;
        return br > 0 ? (long) (br / 8.0 * info.getDuration()) : -1;
    }

    private static String key(org.schabi.newpipe.extractor.stream.Stream s) {
        return (s.getItagItem() != null ? s.getItagItem().id : 0) + "|" + (s instanceof AudioStream ? trackId((AudioStream) s) : "");
    }

    static String size(long b) {
        if (b <= 0) return "";
        if (b >= 1L << 30) return String.format(Locale.forLanguageTag("es"), "%.2f GB", b / (double) (1L << 30));
        if (b >= 1L << 20) return String.format(Locale.forLanguageTag("es"), "%.0f MB", b / (double) (1L << 20));
        return String.format(Locale.forLanguageTag("es"), "%.0f KB", b / 1024.0);
    }

    static String codec(String c) {
        if (c == null) return "";
        if (c.startsWith("avc1")) return "H.264";
        if (c.startsWith("av01")) return "AV1";
        if (c.startsWith("vp9") || c.startsWith("vp09")) return "VP9";
        if (c.startsWith("mp4a")) return "AAC";
        if (c.startsWith("opus")) return "Opus";
        return c;
    }

    private static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    // ------------------------------------------------------------------ pintar

    private void render() {
        if (box == null || info == null) return;
        int sy = scroll.getScrollY();
        box.removeAllViews();
        boolean live = info.getStreamType() != null && (info.getStreamType().name().equals("LIVE_STREAM") || info.getStreamType().name().equals("AUDIO_LIVE_STREAM"));
        if (live || (info.getVideoOnlyStreams().isEmpty() && info.getAudioStreams().isEmpty())) {
            TextView t = text(I18n.t("Los directos no se pueden descargar mientras se emiten."), 13, Th.c(0xFFAAAAAA));
            t.setPadding(dp(20), dp(16), dp(20), dp(24));
            box.addView(t);
            return;
        }
        if (audios().isEmpty()) tab = "video";   // solo formato combinado: no hay audio suelto
        if (info.getAgeLimit() == 18) {
            // vídeo pedido con tu sesión: de dónde salen los enlaces (para revisar si falla)
            String dg = eus.garbi.dl.AuthExtract.lastDiag;
            int sn = eus.garbi.dl.Sniff.get(id).size();
            TextView w = text("Enlaces de la página de YouTxuf: " + sn + (sn > 0 ? " " + eus.garbi.dl.Sniff.get(id).keySet() : "") + (dg == null || dg.isEmpty() ? "" : "\nYouTxuf contestó:" + dg), 11, Th.c(0xFF888888));
            w.setPadding(dp(20), dp(4), dp(20), dp(8));
            box.addView(w);
        }
        else chips("", new String[][]{{"video", I18n.t("Vídeo")}, {"audio", I18n.t("Solo audio")}}, tab, v -> { tab = v; render(); });
        long total;
        if (tab.equals("video")) total = renderVideo(); else total = renderAudio();
        renderClip();

        // botón descargar
        TextView go = text(I18n.t("Descargar") + (total > 0 ? "  ·  " + size(total) : ""), 15, Th.c(0xFF0F0F0F));
        go.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Th.c(0xFFF1F1F1));
        gd.setCornerRadius(dp(24));
        go.setBackground(gd);
        go.setPadding(0, dp(13), 0, dp(13));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
        gl.setMargins(dp(20), dp(18), dp(20), dp(6));
        box.addView(go, gl);
        go.setOnClickListener(v -> start());
        TextView where = text(I18n.t("Se guarda en YouTxuf/") + (tab.equals("video") ? "videos" : "música"), 11, Th.c(0xFF777777));
        where.setGravity(Gravity.CENTER);
        where.setPadding(0, dp(2), 0, dp(14));
        box.addView(where, new LinearLayout.LayoutParams(-1, -2));
        scroll.post(() -> scroll.scrollTo(0, sy));
    }

    private long renderVideo() {
        chips(I18n.t("Formato"), new String[][]{{"mp4", "MP4"}, {"webm", "WEBM"}}, cont, v -> { cont = v; vKey = null; aKey = null; render(); });
        List<VideoStream> vs = videos();
        if (vs.isEmpty()) {
            TextView t = text(I18n.t("No hay calidades en ") + cont.toUpperCase() + I18n.t(" para este vídeo. Prueba con el otro formato."), 12, Th.c(0xFFAAAAAA));
            t.setPadding(dp(20), dp(8), dp(20), dp(8));
            box.addView(t);
            return 0;
        }
        VideoStream sel = null;
        for (VideoStream v : vs) if (key(v).equals(vKey)) sel = v;
        if (sel == null) {
            int pref = pr.getInt("dl_h", 1080);
            for (VideoStream v : vs) if (v.getHeight() <= pref) { sel = v; break; }
            if (sel == null) sel = vs.get(vs.size() - 1);
            vKey = key(sel);
        }
        label(I18n.t("Calidad"));
        for (VideoStream v : vs) {
            String k = key(v);
            String name = v.getHeight() + "p" + (v.getFps() > 0 ? "  ·  " + v.getFps() + " fps" : "");
            String tag = v.getHeight() >= 2160 ? "4K" : v.getHeight() >= 1440 ? "2K" : v.getHeight() >= 720 ? "HD" : "";
            String subT = codec(v.getCodec()) + (tag.isEmpty() ? "" : "  ·  " + tag) + "  ·  " + v.getWidth() + "×" + v.getHeight()
                    + (len(v) > 0 ? "  ·  " + size(len(v)) : "");
            final VideoStream vv = v;
            row(name, subT, k.equals(vKey), () -> { vKey = k; pr.edit().putInt("dl_h", vv.getHeight()).apply(); render(); });
        }
        // audio
        Map<String, String> ls = langs();
        List<AudioStream> as = audiosFor(cont.equals("mp4") ? MediaFormat.M4A : MediaFormat.WEBMA_OPUS);
        if (ls.size() > 1) {
            String[][] o = new String[ls.size()][];
            int i = 0;
            for (Map.Entry<String, String> e : ls.entrySet()) o[i++] = new String[]{e.getKey(), e.getValue()};
            chips(I18n.t("Idioma del audio"), o, lang, v -> { lang = v; aKey = null; render(); });
            as = audiosFor(cont.equals("mp4") ? MediaFormat.M4A : MediaFormat.WEBMA_OPUS);
        }
        String[][] ao = new String[as.size() + 1][];
        for (int i = 0; i < as.size(); i++) ao[i] = new String[]{key(as.get(i)), codec(as.get(i).getCodec()) + " " + kb(as.get(i)) + " kbps"};
        ao[as.size()] = new String[]{"none", audios().isEmpty() ? I18n.t("Incluido en el vídeo") : I18n.t("Sin audio")};
        if (aKey == null) aKey = as.isEmpty() ? "none" : key(as.get(0));
        chips(I18n.t("Audio"), ao, aKey, v -> { aKey = v; render(); });
        // subtítulos
        List<SubtitlesStream> ss = subs();
        if (!ss.isEmpty()) {
            String[][] so = new String[ss.size() + 1][];
            so[0] = new String[]{"", I18n.t("Sin subtítulos")};
            for (int i = 0; i < ss.size(); i++) {
                SubtitlesStream s = ss.get(i);
                so[i + 1] = new String[]{subKey(s), cap(s.getDisplayLanguageName()) + (s.isAutoGenerated() ? " (auto)" : "")};
            }
            chips(I18n.t("Subtítulos (archivo .srt aparte)"), so, sub, v -> { sub = v; render(); });
        }
        long t = len(sel);
        AudioStream aSel = selAudio(as);
        if (aSel != null) t += Math.max(0, len(aSel));
        return t;
    }

    private AudioStream selAudio(List<AudioStream> as) {
        for (AudioStream s : as) if (key(s).equals(aKey)) return s;
        return null;
    }

    private List<SubtitlesStream> subs() {
        List<SubtitlesStream> l = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (SubtitlesStream s : info.getSubtitles()) if (s.getContent() != null && seen.add(subKey(s))) l.add(s);
        l.sort((x, y) -> x.isAutoGenerated() != y.isAutoGenerated() ? (x.isAutoGenerated() ? 1 : -1) : x.getDisplayLanguageName().compareTo(y.getDisplayLanguageName()));
        return l;
    }

    private static String subKey(SubtitlesStream s) { return s.getLanguageTag() + (s.isAutoGenerated() ? "#a" : ""); }

    private long renderAudio() {
        List<AudioStream> opus = audiosFor(MediaFormat.WEBMA_OPUS), aac = audiosFor(MediaFormat.M4A);
        List<String[]> fo = new ArrayList<>();
        fo.add(new String[]{"mp3", "MP3"});
        fo.add(new String[]{"m4a", "M4A"});
        fo.add(new String[]{"wav", "WAV"});
        fo.add(new String[]{"flac", "FLAC"});
        if (!opus.isEmpty()) fo.add(new String[]{"opus", "OPUS original"});
        if (!aac.isEmpty()) fo.add(new String[]{"aac", "AAC original"});
        boolean ok = false;
        for (String[] x : fo) if (x[0].equals(fmt)) ok = true;
        if (!ok) fmt = "mp3";
        chips(I18n.t("Formato"), fo.toArray(new String[0][]), fmt, v -> { fmt = v; srcKey = null; render(); });
        Map<String, String> ls = langs();
        if (ls.size() > 1) {
            String[][] o = new String[ls.size()][];
            int i = 0;
            for (Map.Entry<String, String> e : ls.entrySet()) o[i++] = new String[]{e.getKey(), e.getValue()};
            chips(I18n.t("Idioma del audio"), o, lang, v -> { lang = v; srcKey = null; render(); });
            opus = audiosFor(MediaFormat.WEBMA_OPUS); aac = audiosFor(MediaFormat.M4A);
        }
        // fuente
        List<AudioStream> src = new ArrayList<>();
        if (fmt.equals("opus")) src.addAll(opus);
        else if (fmt.equals("aac")) src.addAll(aac);
        else { src.addAll(opus); src.addAll(aac); }
        if (src.isEmpty()) return 0;
        AudioStream s0 = null;
        for (AudioStream s : src) if (key(s).equals(srcKey)) s0 = s;
        if (s0 == null) { s0 = src.get(0); srcKey = key(s0); }
        String[][] so = new String[src.size()][];
        for (int i = 0; i < src.size(); i++) so[i] = new String[]{key(src.get(i)), codec(src.get(i).getCodec()) + " " + kb(src.get(i)) + " kbps"};
        boolean copy = fmt.equals("opus") || fmt.equals("aac");
        chips(copy ? I18n.t("Calidad (sin recomprimir)") : I18n.t("Audio de origen"), so, srcKey, v -> { srcKey = v; render(); });
        double d = info.getDuration();
        int srcRate = s0.getFormat() == MediaFormat.M4A ? 44100 : 48000;
        if (copy) return len(s0);

        switch (fmt) {
            case "mp3": {
                chips(I18n.t("Modo"), new String[][]{{"cbr", I18n.t("Tasa fija (CBR)")}, {"vbr", I18n.t("Variable (VBR)")}}, vbr ? "vbr" : "cbr", v -> { vbr = v.equals("vbr"); render(); });
                if (!vbr) {
                    int[] ks = {320, 256, 224, 192, 160, 128, 112, 96, 80, 64, 48, 32};
                    chips(I18n.t("Tasa de bits"), ints(ks, " kbps"), String.valueOf(kbpsMp3), v -> { kbpsMp3 = Integer.parseInt(v); render(); });
                } else {
                    String[][] q = new String[10][];
                    int[] approx = {245, 225, 190, 175, 165, 130, 115, 100, 85, 65};
                    for (int i = 0; i < 10; i++) q[i] = new String[]{String.valueOf(i), "V" + i + " (~" + approx[i] + ")"};
                    chips(I18n.t("Calidad VBR"), q, String.valueOf(vbrQ), v -> { vbrQ = Integer.parseInt(v); render(); });
                }
                chips(I18n.t("Frecuencia"), rates(new int[]{48000, 44100, 32000, 24000, 22050, 16000}), String.valueOf(rate), v -> { rate = Integer.parseInt(v); render(); });
                chips(I18n.t("Canales"), new String[][]{{"0", I18n.t("Estéreo conjunto")}, {"s", I18n.t("Estéreo")}, {"1", I18n.t("Mono")}},
                        ch == 1 ? "1" : stereoMode == 1 ? "s" : "0", v -> { if (v.equals("1")) ch = 1; else { ch = 0; stereoMode = v.equals("s") ? 1 : 0; } render(); });
                chips(I18n.t("Portada y etiquetas"), new String[][]{{"1", I18n.t("Sí")}, {"0", I18n.t("No")}}, tags ? "1" : "0", v -> { tags = v.equals("1"); render(); });
                int k = vbr ? new int[]{245, 225, 190, 175, 165, 130, 115, 100, 85, 65}[vbrQ] : kbpsMp3;
                return (long) (k * 1000 / 8.0 * d);
            }
            case "m4a": {
                int[] ks = {320, 256, 192, 160, 128, 96, 64, 48};
                chips(I18n.t("Tasa de bits (AAC)"), ints(ks, " kbps"), String.valueOf(kbpsAac), v -> { kbpsAac = Integer.parseInt(v); render(); });
                chips(I18n.t("Frecuencia"), rates(new int[]{48000, 44100, 32000, 24000, 22050}), String.valueOf(rate), v -> { rate = Integer.parseInt(v); render(); });
                chips(I18n.t("Canales"), new String[][]{{"0", I18n.t("Estéreo")}, {"1", I18n.t("Mono")}}, ch == 1 ? "1" : "0", v -> { ch = Integer.parseInt(v); render(); });
                return (long) (kbpsAac * 1000 / 8.0 * d);
            }
            case "wav": {
                chips(I18n.t("Profundidad"), new String[][]{{"16", I18n.t("16 bits")}, {"24", I18n.t("24 bits")}, {"32", I18n.t("32 bits flotante")}}, String.valueOf(bits), v -> { bits = Integer.parseInt(v); render(); });
                chips(I18n.t("Frecuencia"), rates(new int[]{192000, 96000, 88200, 48000, 44100, 32000, 22050}), String.valueOf(rate), v -> { rate = Integer.parseInt(v); render(); });
                chips(I18n.t("Canales"), new String[][]{{"0", I18n.t("Estéreo")}, {"1", I18n.t("Mono")}}, ch == 1 ? "1" : "0", v -> { ch = Integer.parseInt(v); render(); });
                int r = rate > 0 ? rate : srcRate, c = ch == 1 ? 1 : 2;
                return (long) (r * c * (bits / 8.0) * d);
            }
            default: { // flac
                String[][] bo = Build.VERSION.SDK_INT >= 31 ? new String[][]{{"16", I18n.t("16 bits")}, {"24", I18n.t("24 bits")}} : new String[][]{{"16", I18n.t("16 bits")}};
                if (bits != 16 && bits != 24 || (bits == 24 && Build.VERSION.SDK_INT < 31)) bits = 16;
                chips(I18n.t("Profundidad"), bo, String.valueOf(bits), v -> { bits = Integer.parseInt(v); render(); });
                String[][] lv = new String[9][];
                for (int i = 0; i <= 8; i++) lv[i] = new String[]{String.valueOf(i), i == 0 ? I18n.t("0 (rápida)") : i == 8 ? I18n.t("8 (máxima)") : String.valueOf(i)};
                chips(I18n.t("Compresión"), lv, String.valueOf(flacLevel), v -> { flacLevel = Integer.parseInt(v); render(); });
                chips(I18n.t("Frecuencia"), rates(new int[]{192000, 96000, 88200, 48000, 44100, 32000}), String.valueOf(rate), v -> { rate = Integer.parseInt(v); render(); });
                chips(I18n.t("Canales"), new String[][]{{"0", I18n.t("Estéreo")}, {"1", I18n.t("Mono")}}, ch == 1 ? "1" : "0", v -> { ch = Integer.parseInt(v); render(); });
                int r = rate > 0 ? rate : srcRate, c = ch == 1 ? 1 : 2;
                return (long) (r * c * (bits / 8.0) * d * 0.6);
            }
        }
    }

    private static String[][] ints(int[] v, String suf) {
        String[][] o = new String[v.length][];
        for (int i = 0; i < v.length; i++) o[i] = new String[]{String.valueOf(v[i]), v[i] + suf};
        return o;
    }

    private static String[][] rates(int[] v) {
        String[][] o = new String[v.length + 1][];
        o[0] = new String[]{"0", I18n.t("Original")};
        for (int i = 0; i < v.length; i++) {
            String s = v[i] % 1000 == 0 ? (v[i] / 1000) + " kHz" : String.valueOf(v[i] / 1000.0).replace('.', ',') + " kHz";
            o[i + 1] = new String[]{String.valueOf(v[i]), s};
        }
        return o;
    }

    // ------------------------------------------------------------------ descargar

    private void start() {
        if (info == null) return;
        saveState();
        Job j = new Job();
        j.vid = id;
        j.title = info.getName();
        String up = info.getUploaderName() == null ? "" : info.getUploaderName();
        j.artist = up.endsWith(" - Topic") ? up.substring(0, up.length() - 8) : up;
        try { j.year = info.getUploadDate() != null ? String.valueOf(info.getUploadDate().offsetDateTime().getYear()) : ""; } catch (Exception e) { j.year = ""; }
        j.dur = info.getDuration();
        if (clipOn && clipB - clipA >= 1) { j.clipFrom = clipA; j.clipTo = clipB; }
        if (tab.equals("video")) {
            j.video = true;
            j.container = cont;
            VideoStream v = null;
            for (VideoStream x : videos()) if (key(x).equals(vKey)) v = x;
            if (v == null) return;
            j.vUrl = v.getContent();
            j.vLen = len(v);
            AudioStream as = selAudio(audiosFor(cont.equals("mp4") ? MediaFormat.M4A : MediaFormat.WEBMA_OPUS));
            if (as != null && !"none".equals(aKey)) { j.aUrl = as.getContent(); j.aLen = len(as); }
            if (!sub.isEmpty()) for (SubtitlesStream s : subs()) if (subKey(s).equals(sub)) { String u = s.getContent(); j.subUrl = u.contains("fmt=") ? u.replaceAll("fmt=[a-z0-9]+", "fmt=vtt") : u + "&fmt=vtt"; j.subLang = s.getLanguageTag() + (s.isAutoGenerated() ? ".auto" : ""); }
            j.label = v.getHeight() + "p " + cont.toUpperCase();
        } else {
            j.video = false;
            j.fmt = fmt;
            AudioStream s = null;
            for (AudioStream x : audios()) if (key(x).equals(srcKey)) s = x;
            if (s == null) return;
            j.aUrl = s.getContent();
            j.aLen = len(s);
            j.kbps = fmt.equals("mp3") ? (vbr ? -(vbrQ + 1) : kbpsMp3) : kbpsAac;
            j.rate = rate;
            if (fmt.equals("mp3") && rate > 48000) j.rate = 48000;
            if (fmt.equals("m4a") && rate > 48000) j.rate = 48000;
            j.channels = ch == 1 ? 1 : 2;
            j.stereoMode = stereoMode;
            j.bits = bits;
            j.flacLevel = flacLevel;
            j.tags = tags;
            j.label = fmt.toUpperCase();
        }
        if (!hasStorage()) { pendingJob = j; askStorage(); return; }
        enqueue(j);
    }

    private void enqueue(Job j) {
        DownloadService.ensureDirs();
        DownloadService.enqueue(a, j);
        a.dlClose();
        a.dlSnack(I18n.t("Descargando ") + j.label + "…");
    }

    boolean hasStorage() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return a.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void askStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            a.dlSnack(I18n.t("Permite «Acceso a todos los archivos» para guardar en YouTxuf"));
            ui.postDelayed(() -> {
                try {
                    a.startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + a.getPackageName())));
                } catch (Exception e) {
                    try { a.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); } catch (Exception ignored) { }
                }
            }, 700);
        } else {
            a.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 77);
        }
    }

    /** Al volver de los ajustes de permisos. */
    void onResume() {
        if (pendingJob != null && hasStorage()) {
            Job j = pendingJob;
            pendingJob = null;
            enqueue(j);
        } else if (hasStorage()) DownloadService.ensureDirs();
    }

    // ------------------------------------------------------------------ piezas de interfaz

    // ------------------------------------------------------------------ recortar un trozo

    private void renderClip() {
        final double dur = info.getDuration();
        if (dur < 3) return;
        chips(I18n.t("Qué guardar"), new String[][]{{"all", I18n.t("Entero")}, {"clip", I18n.t("Solo un trozo")}}, clipOn ? "clip" : "all", v -> {
            clipOn = v.equals("clip");
            if (clipOn && clipB <= clipA) {
                double now = a.dlCurPos(id);          // por defecto, medio minuto desde donde estás viendo
                clipA = now > 0 && now < dur - 2 ? Math.floor(now) : 0;
                clipB = Math.min(dur, clipA + 30);
            }
            render();
        });
        if (!clipOn) return;
        final TextView lbl = text("", 14, Th.c(0xFFF1F1F1));
        lbl.setPadding(dp(20), dp(12), dp(20), dp(2));
        final Runnable upd = () -> lbl.setText(I18n.t("De ") + MainActivity.fmtTime(clipA) + " a " + MainActivity.fmtTime(clipB) + I18n.t("  ·  dura ") + MainActivity.fmtTime(clipB - clipA));
        upd.run();
        box.addView(lbl);
        final RangeBar rb = new RangeBar(dur, upd);
        box.addView(rb, new LinearLayout.LayoutParams(-1, dp(44)));
        // ajuste fino, segundo a segundo, y «aquí» = el momento que estás viendo
        final double now = a.dlCurPos(id);
        for (int k = 0; k < 2; k++) {
            final boolean st = k == 0;
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(20), dp(4), dp(16), dp(4));
            r.addView(text(st ? I18n.t("Inicio") : I18n.t("Final"), 13, Th.c(0xFF9A9A9A)), new LinearLayout.LayoutParams(0, -2, 1));
            String[] bt = now >= 0 ? new String[]{"−5 s", "−1 s", "+1 s", "+5 s", I18n.t("Aquí")} : new String[]{"−5 s", "−1 s", "+1 s", "+5 s"};
            final double[] dv = {-5, -1, 1, 5};
            for (int i = 0; i < bt.length; i++) {
                final int ii = i;
                TextView c = text(bt[i], 12, Th.c(0xFFF1F1F1));
                GradientDrawable g = new GradientDrawable();
                g.setColor(Th.c(0xFF272727)); g.setCornerRadius(dp(9));
                c.setBackground(g);
                c.setPadding(dp(10), dp(7), dp(10), dp(7));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.setMarginStart(dp(6));
                c.setOnClickListener(v -> {
                    double val = ii < 4 ? (st ? clipA : clipB) + dv[ii] : Math.floor(a.dlCurPos(id));
                    if (val < 0 && ii == 4) return;
                    if (st) clipA = Math.max(0, Math.min(val, clipB - 1)); else clipB = Math.min(dur, Math.max(val, clipA + 1));
                    upd.run(); rb.invalidate();
                });
                r.addView(c, lp);
            }
            box.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView note = text(tab.equals("video")
                ? I18n.t("Se descarga entero y se guarda solo el trozo, sin perder calidad. La imagen puede empezar unos segundos antes del inicio que marques.")
                : I18n.t("Se descarga entero y se guarda solo el trozo."), 11, Th.c(0xFF888888));
        note.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(note);
    }

    /** Barra con dos tiradores: inicio y final del trozo. */
    private final class RangeBar extends View {
        private final double dur;
        private final Runnable changed;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private int grab = -1;

        RangeBar(double dur, Runnable changed) { super(a); this.dur = dur; this.changed = changed; }

        private float x(double t) { float pad = dp(26); return pad + (float) (t / dur) * (getWidth() - 2 * pad); }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float cy = getHeight() / 2f, pad = dp(26), xa = x(clipA), xb = x(clipB);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setStrokeWidth(dp(4)); p.setColor(Th.c(0xFF3A3A3A));
            c.drawLine(pad, cy, getWidth() - pad, cy, p);
            p.setColor(Th.c(0xFFFF0033));
            c.drawLine(xa, cy, xb, cy, p);
            p.setColor(Th.c(0xFFF1F1F1));
            c.drawCircle(xa, cy, dp(grab == 0 ? 11 : 9), p);
            c.drawCircle(xb, cy, dp(grab == 1 ? 11 : 9), p);
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            float pad = dp(26);
            double t = Math.max(0, Math.min(dur, (e.getX() - pad) / Math.max(1f, getWidth() - 2 * pad) * dur));
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);     // que la hoja no se desplace mientras arrastras
                    grab = Math.abs(e.getX() - x(clipA)) <= Math.abs(e.getX() - x(clipB)) ? 0 : 1;
                    if (x(clipB) - x(clipA) < dp(4)) grab = e.getX() < x(clipA) ? 0 : 1;
                case android.view.MotionEvent.ACTION_MOVE:
                    t = Math.round(t);
                    if (grab == 0) clipA = Math.max(0, Math.min(t, clipB - 1)); else if (grab == 1) clipB = Math.min(dur, Math.max(t, clipA + 1));
                    changed.run(); invalidate();
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    grab = -1; invalidate();
                    return true;
            }
            return super.onTouchEvent(e);
        }
    }

    private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, a.getResources().getDisplayMetrics()); }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private void label(String s) {
        TextView l = text(s, 12, Th.c(0xFF9A9A9A));
        l.setPadding(dp(20), dp(14), dp(20), dp(6));
        box.addView(l);
    }

    private interface Pick { void on(String v); }

    private void chips(String title, String[][] opts, String cur, Pick pick) {
        if (title != null && !title.isEmpty()) label(title);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), title == null || title.isEmpty() ? dp(4) : 0, dp(16), 0);
        View selV = null;
        for (String[] o : opts) {
            boolean sel = o[0].equals(cur);
            TextView c = text(o[1], 13, sel ? Th.c(0xFF0F0F0F) : Th.c(0xFFF1F1F1));
            GradientDrawable g = new GradientDrawable();
            g.setColor(sel ? Th.c(0xFFF1F1F1) : Th.c(0xFF272727));
            g.setCornerRadius(dp(10));
            c.setBackground(g);
            c.setPadding(dp(13), dp(8), dp(13), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginStart(dp(4)); lp.setMarginEnd(dp(4));
            c.setOnClickListener(v -> { if (!sel) pick.on(o[0]); });
            row.addView(c, lp);
            if (sel) selV = c;
        }
        hs.addView(row);
        box.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        final View sv = selV;
        if (sv != null) hs.post(() -> { int x = sv.getLeft() - dp(60); if (x > 0) hs.scrollTo(x, 0); });
    }

    private void row(String t1, String t2, boolean sel, Runnable act) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(20), dp(8), dp(20), dp(8));
        r.setMinimumHeight(dp(52));
        TypedValue tv = new TypedValue();
        a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        r.setBackgroundResource(tv.resourceId);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(t1, 15, sel ? Th.c(0xFFFFFFFF) : Th.c(0xFFE0E0E0)));
        TextView s = text(t2, 12, Th.c(0xFF9A9A9A));
        col.addView(s);
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView ck = new ImageView(a);
        if (sel) { ck.setImageResource(R.drawable.ic_check); if (Th.light) ck.setColorFilter(Th.c(0xFFF1F1F1)); }
        r.addView(ck, new LinearLayout.LayoutParams(dp(22), dp(22)));
        r.setOnClickListener(v -> act.run());
        box.addView(r, new LinearLayout.LayoutParams(-1, -2));
    }
}
