package eus.garbi;

import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamSegment;
import org.schabi.newpipe.extractor.stream.SubtitlesStream;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import eus.garbi.dl.Extract;

/** Hojas del reproductor: «Capítulos» (saltar a una parte) y «Transcripción» (el texto del vídeo, con buscador). */
final class ExtrasSheet {
    private final MainActivity a;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();

    private String id = "", cacheId = "";
    private StreamInfo cacheInfo;
    private LinearLayout box;
    private int token;

    ExtrasSheet(MainActivity a) { this.a = a; }

    private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, a.getResources().getDisplayMetrics()); }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    /** Cabecera de la hoja y ruedecilla mientras se piden los datos del vídeo. */
    private void begin(String vid, String head, String wait) {
        id = vid;
        token++;
        LinearLayout sheet = a.dlSheetView();
        sheet.removeAllViews();
        View handle = new View(a);
        handle.setBackgroundResource(R.drawable.handle);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(36), dp(4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.bottomMargin = dp(8);
        sheet.addView(handle, hl);
        TextView h = text(head, 17, Th.c(0xFFF1F1F1));
        h.setPadding(dp(20), dp(4), dp(20), dp(8));
        sheet.addView(h);
        box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        sheet.addView(box, new LinearLayout.LayoutParams(-1, -2));
        waiting(wait);
        a.dlShowSheet();
    }

    private void waiting(String msg) {
        box.removeAllViews();
        MinimalSpinner sp = new MinimalSpinner(a, null);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(34), dp(34));
        sl.gravity = Gravity.CENTER_HORIZONTAL;
        sl.topMargin = dp(22); sl.bottomMargin = dp(14);
        box.addView(sp, sl);
        TextView w = text(msg, 12, Th.c(0xFF888888));
        w.setGravity(Gravity.CENTER);
        w.setPadding(dp(20), 0, dp(20), dp(26));
        box.addView(w, new LinearLayout.LayoutParams(-1, -2));
    }

    private void message(String msg) {
        box.removeAllViews();
        TextView t = text(msg, 14, Th.c(0xFFAAAAAA));
        t.setPadding(dp(20), dp(14), dp(20), dp(30));
        box.addView(t);
    }

    private interface Got { void on(StreamInfo i); }

    private void load(final String vid, final Got ok) {
        final int tk = token;
        if (vid.equals(cacheId) && cacheInfo != null) { ok.on(cacheInfo); return; }
        bg.execute(() -> {
            try {
                StreamInfo i = Extract.info(vid);
                ui.post(() -> { cacheId = vid; cacheInfo = i; if (tk == token && a.dlSheetOpen()) ok.on(i); });
            } catch (Throwable e) {
                DebugPanel.log("extras: " + e);
                ui.post(() -> { if (tk == token && a.dlSheetOpen()) message(I18n.t("No se han podido leer los datos de este vídeo. Comprueba la conexión e inténtalo otra vez.")); });
            }
        });
    }

    private int listHeight(int rows, int rowDp) {
        int max = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.56f);
        return Math.min(max, rows * dp(rowDp) + dp(12));
    }

    // ------------------------------------------------------------------ capítulos

    void chapters(String vid) {
        if (vid == null || vid.isEmpty()) return;
        begin(vid, I18n.t("Capítulos"), I18n.t("Buscando los capítulos…"));
        load(vid, info -> {
            List<Captions.Cue> ch = new ArrayList<>();
            try { for (StreamSegment s : info.getStreamSegments()) if (s.getTitle() != null) ch.add(new Captions.Cue(s.getStartTimeSeconds(), s.getTitle())); } catch (Exception ignored) { }
            if (ch.size() < 2) {
                String d = "";
                try { d = info.getDescription() == null ? "" : info.getDescription().content(); } catch (Exception ignored) { }
                d = d.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("<[^>]*>", "").replace("&amp;", "&").replace("&nbsp;", " ");
                ch = Captions.chaptersFromText(d);
            }
            if (ch.isEmpty()) { message(I18n.t("Este vídeo no tiene capítulos.")); return; }
            showList(ch, null, false);
        });
    }

    // ------------------------------------------------------------------ transcripción

    private List<SubtitlesStream> tracks = new ArrayList<>();

    void transcript(String vid) {
        if (vid == null || vid.isEmpty()) return;
        begin(vid, I18n.t("Transcripción"), I18n.t("Buscando el texto del vídeo…"));
        load(vid, info -> {
            List<SubtitlesStream> all = new ArrayList<>();
            try { all.addAll(info.getSubtitles()); } catch (Exception ignored) { }
            if (all.isEmpty()) { message(I18n.t("Este vídeo no tiene subtítulos, así que no hay transcripción.")); return; }
            // primero español, luego inglés, luego el resto; dentro de cada idioma, antes los escritos a mano que los automáticos
            List<SubtitlesStream> ord = new ArrayList<>();
            for (int pass = 0; pass < 6; pass++)
                for (SubtitlesStream s : all) {
                    String l = s.getLanguageTag() == null ? "" : s.getLanguageTag().toLowerCase(java.util.Locale.ROOT);
                    int grp = l.startsWith("es") ? 0 : l.startsWith("en") ? 2 : 4;
                    if (grp + (s.isAutoGenerated() ? 1 : 0) == pass && !ord.contains(s)) ord.add(s);
                }
            tracks = ord.size() > 8 ? new ArrayList<>(ord.subList(0, 8)) : ord;
            fetchTrack(0);
        });
    }

    private static String trackName(SubtitlesStream s) {
        String n = s.getDisplayLanguageName();
        if (n == null || n.isEmpty()) n = s.getLanguageTag();
        if (n != null && !n.isEmpty()) n = n.substring(0, 1).toUpperCase(new java.util.Locale("es")) + n.substring(1);
        return n + (s.isAutoGenerated() ? I18n.t(" (automáticos)") : "");
    }

    private void fetchTrack(final int idx) {
        final int tk = ++token;
        final SubtitlesStream s = tracks.get(idx);
        waiting(I18n.t("Cargando la transcripción…"));
        bg.execute(() -> {
            List<Captions.Cue> cues = new ArrayList<>();
            try {
                String u = s.getContent();
                for (String f : new String[]{"json3", "vtt"}) {
                    String url = u.contains("fmt=") ? u.replaceAll("fmt=[a-z0-9]+", "fmt=" + f) : u + "&fmt=" + f;
                    cues = Captions.parse(get(url));
                    if (!cues.isEmpty()) break;
                }
            } catch (Throwable e) { DebugPanel.log("transcripción: " + e); }
            final List<Captions.Cue> g = Captions.group(cues, 150, 14);
            ui.post(() -> {
                if (tk != token || !a.dlSheetOpen()) return;
                if (g.isEmpty()) {
                    message(I18n.t("No se ha podido cargar la transcripción en ") + trackName(s) + ".");
                    if (tracks.size() > 1) box.addView(chips(idx), 0);
                    return;
                }
                showList(g, tracks.size() > 1 ? chips(idx) : null, true);
            });
        });
    }

    private View chips(int cur) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(a);
        row.setPadding(dp(16), dp(2), dp(16), dp(8));
        for (int i = 0; i < tracks.size(); i++) {
            final int k = i;
            boolean sel = i == cur;
            TextView c = text(trackName(tracks.get(i)), 13, sel ? Th.c(0xFF0F0F0F) : Th.c(0xFFF1F1F1));
            GradientDrawable g = new GradientDrawable();
            g.setColor(sel ? Th.c(0xFFF1F1F1) : Th.c(0xFF272727));
            g.setCornerRadius(dp(10));
            c.setBackground(g);
            c.setPadding(dp(13), dp(8), dp(13), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginStart(dp(4)); lp.setMarginEnd(dp(4));
            if (!sel) c.setOnClickListener(v -> fetchTrack(k));
            row.addView(c, lp);
        }
        hs.addView(row);
        return hs;
    }

    // ------------------------------------------------------------------ lista (capítulos o texto), con buscador opcional

    private void showList(final List<Captions.Cue> all, View top, boolean search) {
        box.removeAllViews();
        final List<Captions.Cue> shown = new ArrayList<>(all);
        final String[] q = {""};
        final double now = a.dlCurPos(id);
        final ListView lv = new ListView(a);
        final TextView count = text("", 12, Th.c(0xFF888888));
        final BaseAdapter ad = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View cv, ViewGroup parent) {
                LinearLayout r = (LinearLayout) cv;
                if (r == null) {
                    r = new LinearLayout(a);
                    r.setPadding(dp(20), dp(9), dp(20), dp(9));
                    r.setMinimumHeight(dp(search ? 44 : 50));
                    r.setGravity(search ? Gravity.TOP : Gravity.CENTER_VERTICAL);
                    TextView tm = text("", 13, Th.c(0xFF3EA6FF));
                    tm.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
                    r.addView(tm, new LinearLayout.LayoutParams(dp(62), -2));
                    TextView tx = text("", search ? 14 : 15, Th.c(0xFFE8E8E8));
                    tx.setLineSpacing(dp(2), 1f);
                    r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
                }
                Captions.Cue c = shown.get(i);
                ((TextView) r.getChildAt(0)).setText(MainActivity.fmtTime(c.t));
                CharSequence body = c.text;
                if (!q[0].isEmpty()) {
                    String n = Captions.norm(c.text);
                    if (n.length() == c.text.length()) {
                        SpannableString sp = new SpannableString(c.text);
                        for (int at = n.indexOf(q[0]); at >= 0; at = n.indexOf(q[0], at + q[0].length()))
                            sp.setSpan(new BackgroundColorSpan(Th.c(0x80C9A300)), at, at + q[0].length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        body = sp;
                    }
                }
                ((TextView) r.getChildAt(1)).setText(body);
                // el trozo por el que va el vídeo, marcado
                boolean cur = q[0].isEmpty() && now >= c.t && (i + 1 >= shown.size() || now < shown.get(i + 1).t);
                r.setBackgroundColor(cur ? Th.c(0x1FFFFFFF) : Th.c(0x00000000));
                return r;
            }
        };
        if (top != null) box.addView(top);
        if (search) {
            final EditText et = new EditText(a);
            et.setHint(I18n.t("Buscar en la transcripción"));
            et.setHintTextColor(Th.c(0xFF888888));
            et.setTextColor(Th.c(0xFFF1F1F1));
            et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            et.setSingleLine(true);
            et.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            GradientDrawable g = new GradientDrawable();
            g.setColor(Th.c(0xFF272727));
            g.setCornerRadius(dp(22));
            et.setBackground(g);
            et.setPadding(dp(16), dp(9), dp(16), dp(9));
            LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-1, -2);
            el.setMargins(dp(16), dp(2), dp(16), dp(4));
            box.addView(et, el);
            count.setPadding(dp(22), 0, dp(20), dp(4));
            box.addView(count);
            et.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
                @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
                @Override public void afterTextChanged(Editable e) {
                    q[0] = Captions.norm(e.toString().trim());
                    shown.clear();
                    if (q[0].isEmpty()) shown.addAll(all);
                    else for (Captions.Cue c : all) if (Captions.norm(c.text).contains(q[0])) shown.add(c);
                    count.setText(q[0].isEmpty() ? "" : shown.isEmpty() ? I18n.t("No aparece en este vídeo") : shown.size() == 1 ? I18n.t("Aparece en 1 sitio") : I18n.t("Aparece en ") + shown.size() + " sitios");
                    ad.notifyDataSetChanged();
                    lv.setSelection(0);
                }
            });
            et.setOnEditorActionListener((v, act, ev) -> { hideKeyboard(et); return true; });
        }
        lv.setDivider(null);
        lv.setVerticalScrollBarEnabled(false);
        lv.setSelector(new android.graphics.drawable.ColorDrawable(Th.c(0x22FFFFFF)));
        lv.setAdapter(ad);
        lv.setOnItemClickListener((p, v, i, l) -> {
            hideKeyboard(lv);
            double t = shown.get(i).t;
            a.dlClose();
            a.extrasSeek(t);
        });
        box.addView(lv, new LinearLayout.LayoutParams(-1, search ? (int) (a.getResources().getDisplayMetrics().heightPixels * 0.5f) : listHeight(all.size(), 50)));
        // se abre por donde va el vídeo
        int at = 0;
        for (int i = 0; i < all.size(); i++) if (all.get(i).t <= now) at = i;
        if (at > 1) lv.setSelection(at - 1);
    }

    private void hideKeyboard(View v) {
        try { ((InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0); } catch (Exception ignored) { }
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", Extract.UA);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }
    }
}
