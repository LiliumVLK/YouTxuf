package eus.garbi;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import eus.garbi.dl.DownloadService;
import eus.garbi.dl.Job;

/** Pantalla «Descargas»: lo que se está descargando y lo ya descargado (abrir, compartir, borrar). */
public final class DownloadsView {

    private final Activity act;
    private final ViewGroup root;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final float d;
    private FrameLayout page;
    private LinearLayout activeBox, doneBox;
    private TextView activeTitle, empty;
    private final Map<Job, View[]> jobRows = new HashMap<>();
    private final Map<String, Bitmap> thumbs = new HashMap<>();
    private int lastActive = -1;
    private int tab = 0;   // 0 todo, 1 vídeos, 2 música
    private final TextView[] chips = new TextView[3];

    public DownloadsView(Activity a, ViewGroup root) {
        this.act = a;
        this.root = root;
        this.d = a.getResources().getDisplayMetrics().density;
    }

    public boolean isOpen() { return page != null; }

    private int dp(float v) { return (int) (v * d); }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private View iconBtn(int res, View.OnClickListener l) {
        ImageView b = new ImageView(act);
        b.setImageResource(res);
        if (Th.light) b.setColorFilter(Th.c(0xFFF1F1F1));
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable m = new GradientDrawable();
        m.setShape(GradientDrawable.OVAL); m.setColor(Th.c(0xFFFFFFFF));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), null, m));
        b.setOnClickListener(l);
        return b;
    }

    public void open() {
        if (page != null) return;
        page = new FrameLayout(act);
        page.setBackgroundColor(Th.c(0xFF0F0F0F));
        page.setClickable(true);
        page.setElevation(dp(35));
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        page.addView(col, new FrameLayout.LayoutParams(-1, -1));
        /* barra superior */
        LinearLayout bar = new LinearLayout(act);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), dp(4) + statusBar(), dp(8), dp(4));
        bar.addView(iconBtn(R.drawable.ic_back, v -> close()), new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = text(I18n.t("Descargas"), 20, Th.c(0xFFF1F1F1), true);
        title.setPadding(dp(8), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(bar);
        /* filtros */
        LinearLayout chipRow = new LinearLayout(act);
        chipRow.setPadding(dp(16), dp(4), dp(16), dp(10));
        String[] names = {I18n.t("Todo"), I18n.t("Vídeos"), I18n.t("Música")};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            TextView c = text(names[i], 14, Th.c(0xFFF1F1F1), true);
            c.setPadding(dp(14), dp(7), dp(14), dp(7));
            c.setOnClickListener(v -> { tab = k; paintChips(); loadFiles(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(10);
            chipRow.addView(c, lp);
            chips[i] = c;
        }
        paintChips();
        col.addView(chipRow);
        ScrollView sv = new ScrollView(act);
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, dp(80));
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        activeTitle = text(I18n.t("Descargando"), 16, Th.c(0xFFF1F1F1), true);
        activeTitle.setPadding(dp(16), dp(6), dp(16), dp(6));
        list.addView(activeTitle);
        activeBox = new LinearLayout(act);
        activeBox.setOrientation(LinearLayout.VERTICAL);
        list.addView(activeBox);
        TextView doneTitle = text(I18n.t("Descargadas"), 16, Th.c(0xFFF1F1F1), true);
        doneTitle.setPadding(dp(16), dp(14), dp(16), dp(6));
        list.addView(doneTitle);
        /* reproducir seguido lo que se ve en la lista (según el filtro): en orden o al azar */
        playRow = new LinearLayout(act);
        playRow.setPadding(dp(16), dp(2), dp(16), dp(10));
        String[] pn = {I18n.t("Reproducir todo"), I18n.t("Aleatorio")};
        int[] pi = {R.drawable.ic_play, R.drawable.ic_shuffle};
        for (int i = 0; i < 2; i++) {
            final boolean shuf = i == 1;
            LinearLayout b = new LinearLayout(act);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(14), dp(9), dp(18), dp(9));
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setColor(i == 0 ? Th.c(0xFFF1F1F1) : Th.c(0xFF272727)); g.setCornerRadius(dp(20));
            b.setBackground(g);
            ImageView ic = new ImageView(act);
            ic.setImageResource(pi[i]);
            ic.setColorFilter(i == 0 ? Th.c(0xFF0F0F0F) : Th.c(0xFFF1F1F1));
            b.addView(ic, new LinearLayout.LayoutParams(dp(20), dp(20)));
            TextView t = text(pn[i], 14, i == 0 ? Th.c(0xFF0F0F0F) : Th.c(0xFFF1F1F1), true);
            t.setPadding(dp(6), 0, 0, 0);
            b.addView(t);
            b.setOnClickListener(v -> playAll(shuf ? (int) (Math.random() * Math.max(1, shown.size())) : 0, shuf));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i == 0) lp.rightMargin = dp(10);
            playRow.addView(b, lp);
        }
        list.addView(playRow);
        doneBox = new LinearLayout(act);
        doneBox.setOrientation(LinearLayout.VERTICAL);
        list.addView(doneBox);
        empty = text(I18n.t("Todavía no has descargado nada.\nUsa el botón de descarga de cualquier vídeo."), 14, Th.c(0xFFAAAAAA), false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(24), dp(40), dp(24), dp(24));
        list.addView(empty);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        page.setTranslationX(act.getResources().getDisplayMetrics().widthPixels);
        page.animate().translationX(0).setDuration(220).start();
        loadFiles();
        ui.post(tick);
    }

    private int statusBar() {
        int id = act.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? act.getResources().getDimensionPixelSize(id) : dp(24);
    }

    private void paintChips() {
        for (int i = 0; i < 3; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(8));
            g.setColor(i == tab ? Th.c(0xFFF1F1F1) : Th.c(0xFF272727));
            chips[i].setBackground(g);
            chips[i].setTextColor(i == tab ? Th.c(0xFF0F0F0F) : Th.c(0xFFF1F1F1));
        }
    }

    public void close() {
        if (page == null) return;
        ui.removeCallbacks(tick);
        final View p = page;
        page = null;
        jobRows.clear();
        lastActive = -1;
        p.animate().translationX(act.getResources().getDisplayMetrics().widthPixels).setDuration(200).withEndAction(() -> root.removeView(p)).start();
    }

    /* ---------------- en curso ---------------- */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (page == null) return;
            List<Job> jobs = DownloadService.snapshot();
            /* quitar las que ya han terminado */
            for (Job j : new ArrayList<>(jobRows.keySet())) if (!jobs.contains(j)) { activeBox.removeView(jobRows.get(j)[0]); jobRows.remove(j); }
            for (Job j : jobs) {
                View[] r = jobRows.get(j);
                if (r == null) { r = jobRow(j); jobRows.put(j, r); activeBox.addView(r[0]); }
                ProgressBar pb = (ProgressBar) r[1];
                if (j.pct < 0) pb.setIndeterminate(true); else { pb.setIndeterminate(false); pb.setProgress(j.pct); }
                ((TextView) r[2]).setText((j.pct >= 0 ? j.pct + " % · " : "") + (j.phase == null ? "" : j.phase));
            }
            activeTitle.setVisibility(jobs.isEmpty() ? View.GONE : View.VISIBLE);
            if (lastActive >= 0 && jobs.size() < lastActive) loadFiles();   /* alguna ha terminado */
            lastActive = jobs.size();
            ui.postDelayed(this, 500);
        }
    };

    private View[] jobRow(Job j) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(8), dp(4), dp(8));
        ImageView th = new ImageView(act);
        th.setScaleType(ImageView.ScaleType.CENTER_CROP);
        th.setImageResource(j.video ? R.drawable.ic_videocam : R.drawable.ic_music);
        th.setBackgroundColor(Th.c(0xFF272727));
        th.setClipToOutline(true);
        th.setOutlineProvider(roundOutline(8));
        row.addView(th, new LinearLayout.LayoutParams(dp(j.video ? 112 : 63), dp(63)));
        if (j.vid != null) loadNet(th, "https://i.ytimg.com/vi/" + j.vid + "/mqdefault.jpg");
        LinearLayout tx = new LinearLayout(act);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(dp(12), 0, dp(4), 0);
        TextView t = text(j.title == null ? "" : j.title, 14, Th.c(0xFFF1F1F1), false);
        t.setMaxLines(2); t.setEllipsize(TextUtils.TruncateAt.END);
        tx.addView(t);
        TextView lb = text(j.label == null ? "" : j.label, 12, Th.c(0xFFAAAAAA), false);
        tx.addView(lb);
        ProgressBar pb = new ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgressTintList(ColorStateList.valueOf(Th.c(0xFFFF0000)));
        pb.setIndeterminateTintList(ColorStateList.valueOf(Th.c(0xFFFF0000)));
        tx.addView(pb, new LinearLayout.LayoutParams(-1, dp(14)));
        TextView st = text("", 12, Th.c(0xFFAAAAAA), false);
        tx.addView(st);
        row.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(iconBtn(R.drawable.ic_close, v -> { j.cancel = true; ((TextView) st).setText(I18n.t("Cancelando…")); }), new LinearLayout.LayoutParams(dp(44), dp(44)));
        return new View[]{row, pb, st};
    }

    /* ---------------- descargadas ---------------- */
    private void loadFiles() {
        if (page == null) return;
        new Thread(() -> {
            List<File> files = new ArrayList<>();
            if (tab != 2) addAll(files, DownloadService.videoDir());
            if (tab != 1) addAll(files, DownloadService.musicDir());
            Collections.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            ui.post(() -> showFiles(files));
        }).start();
    }

    private static void addAll(List<File> out, File dir) {
        File[] l = dir.listFiles();
        if (l == null) return;
        for (File f : l) if (f.isFile() && !f.getName().startsWith(".") && !f.getName().endsWith(".part") && !f.getName().endsWith(".tmp")) out.add(f);
    }

    private LinearLayout playRow;
    private List<File> shown = new ArrayList<>();

    /** Reproduce la lista que se ve, empezando por «start». */
    private void playAll(int start, boolean shuffle) {
        if (shown.isEmpty() || !(act instanceof MainActivity)) return;
        ((MainActivity) act).openLocalList(shown, start, shuffle);
    }

    private void showFiles(List<File> files) {
        if (page == null) return;
        shown = files;
        if (playRow != null) playRow.setVisibility(files.size() > 1 ? View.VISIBLE : View.GONE);
        doneBox.removeAllViews();
        empty.setVisibility(files.isEmpty() && DownloadService.pending() == 0 ? View.VISIBLE : View.GONE);
        SimpleDateFormat df = new SimpleDateFormat("d MMM yyyy", I18n.locale());
        for (File f : files) {
            boolean video = isVideo(f);
            LinearLayout row = new LinearLayout(act);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(8), dp(4), dp(8));
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
            ImageView th = new ImageView(act);
            th.setScaleType(ImageView.ScaleType.CENTER_CROP);
            th.setBackgroundColor(Th.c(0xFF272727));
            th.setImageResource(video ? R.drawable.ic_videocam : R.drawable.ic_music);
            th.setClipToOutline(true);
            th.setOutlineProvider(roundOutline(8));
            row.addView(th, new LinearLayout.LayoutParams(dp(video ? 112 : 63), dp(63)));
            loadThumb(th, f, video);
            LinearLayout tx = new LinearLayout(act);
            tx.setOrientation(LinearLayout.VERTICAL);
            tx.setPadding(dp(12), 0, dp(4), 0);
            String name = f.getName(), ext = "";
            int dot = name.lastIndexOf('.');
            if (dot > 0) { ext = name.substring(dot + 1).toUpperCase(Locale.ROOT); name = name.substring(0, dot); }
            TextView t = text(name, 14, Th.c(0xFFF1F1F1), false);
            t.setMaxLines(2); t.setEllipsize(TextUtils.TruncateAt.END);
            tx.addView(t);
            tx.addView(text(ext + " · " + size(f.length()) + " · " + df.format(new Date(f.lastModified())), 12, Th.c(0xFFAAAAAA), false));
            row.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(iconBtn(R.drawable.ic_more, v -> fileMenu(f)), new LinearLayout.LayoutParams(dp(44), dp(44)));
            // tocar una: suena esa y después siguen las demás de la lista
            row.setOnClickListener(v -> { int at = shown.indexOf(f); if (at >= 0 && shown.size() > 1 && act instanceof MainActivity) playAll(at, false); else openFile(f); });
            doneBox.addView(row);
        }
    }

    private static boolean isVideo(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        return n.endsWith(".mp4") || n.endsWith(".webm") || n.endsWith(".mkv") || n.endsWith(".3gp");
    }

    private static String size(long b) {
        if (b >= 1L << 30) return String.format(Locale.ROOT, "%.1f GB", b / (double) (1L << 30));
        if (b >= 1L << 20) return String.format(Locale.ROOT, "%.1f MB", b / (double) (1L << 20));
        return Math.max(1, b / 1024) + " KB";
    }

    private android.view.ViewOutlineProvider roundOutline(float r) {
        return new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r * d); }
        };
    }

    private void loadThumb(ImageView iv, File f, boolean video) {
        String key = f.getAbsolutePath() + f.lastModified();
        Bitmap c = thumbs.get(key);
        if (c != null) { iv.setImageBitmap(c); return; }
        new Thread(() -> {
            Bitmap b = null;
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(f.getAbsolutePath());
                if (video) b = r.getFrameAtTime(2_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (b == null) { byte[] art = r.getEmbeddedPicture(); if (art != null) b = BitmapFactory.decodeByteArray(art, 0, art.length); }
                if (b != null && b.getWidth() > 480) b = Bitmap.createScaledBitmap(b, 480, Math.max(1, b.getHeight() * 480 / b.getWidth()), true);
            } catch (Exception ignored) {
            } finally { try { r.release(); } catch (Exception ignored) { } }
            final Bitmap fb = b;
            if (fb != null) ui.post(() -> { thumbs.put(key, fb); iv.setImageBitmap(fb); });
        }).start();
    }

    private void loadNet(ImageView iv, String url) {
        new Thread(() -> {
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                Bitmap b = BitmapFactory.decodeStream(c.getInputStream());
                if (b != null) ui.post(() -> iv.setImageBitmap(b));
            } catch (Exception ignored) { }
        }).start();
    }

    private Uri uri(File f) { return androidx.core.content.FileProvider.getUriForFile(act, act.getPackageName() + ".files", f); }

    private void openFile(File f) {
        if (act instanceof MainActivity) { ((MainActivity) act).openLocal(f); return; }
        openWith(f);
    }

    private void openWith(File f) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri(f), isVideo(f) ? "video/*" : "audio/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            act.startActivity(Intent.createChooser(i, I18n.t("Abrir con")));
        } catch (Exception e) { toast(I18n.t("No hay ninguna app para abrirlo")); }
    }

    private void share(File f) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(isVideo(f) ? "video/*" : "audio/*");
            i.putExtra(Intent.EXTRA_STREAM, uri(f));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            act.startActivity(Intent.createChooser(i, I18n.t("Compartir")));
        } catch (Exception e) { toast(I18n.t("No se ha podido compartir")); }
    }

    private void toast(String s) { android.widget.Toast.makeText(act, s, android.widget.Toast.LENGTH_SHORT).show(); }

    /** Menú de un archivo (hoja inferior al estilo YouTube). */
    private void fileMenu(File f) {
        final FrameLayout scrim = new FrameLayout(act);
        scrim.setBackgroundColor(Th.c(0x99000000));
        scrim.setElevation(dp(45));
        scrim.setClickable(true);
        LinearLayout sheet = new LinearLayout(act);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.c(0xFF212121));
        bg.setCornerRadii(new float[]{dp(16), dp(16), dp(16), dp(16), 0, 0, 0, 0});
        sheet.setBackground(bg);
        sheet.setPadding(0, dp(12), 0, dp(20));
        sheet.setClickable(true);
        Runnable dismiss = () -> root.removeView(scrim);
        scrim.setOnClickListener(v -> dismiss.run());
        sheet.addView(sheetRow(R.drawable.ic_play, I18n.t("Reproducir"), () -> { dismiss.run(); openFile(f); }));
        sheet.addView(sheetRow(R.drawable.ic_open, I18n.t("Abrir con otra app"), () -> { dismiss.run(); openWith(f); }));
        sheet.addView(sheetRow(R.drawable.ic_share, I18n.t("Compartir"), () -> { dismiss.run(); share(f); }));
        sheet.addView(sheetRow(R.drawable.ic_delete, I18n.t("Borrar"), () -> { dismiss.run(); confirmDelete(f); }));
        scrim.addView(sheet, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        sheet.setTranslationY(dp(300));
        sheet.animate().translationY(0).setDuration(200).start();
    }

    private View sheetRow(int icon, String label, Runnable r) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(13), dp(20), dp(13));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
        ImageView iv = new ImageView(act);
        iv.setImageResource(icon);
        if (Th.light) iv.setColorFilter(Th.c(0xFFF1F1F1));
        row.addView(iv, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = text(label, 15, Th.c(0xFFF1F1F1), false);
        t.setPadding(dp(20), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(v -> r.run());
        return row;
    }

    private void confirmDelete(File f) {
        final FrameLayout dlg = new FrameLayout(act);
        dlg.setBackgroundColor(Th.c(0x99000000));
        dlg.setElevation(dp(45));
        dlg.setClickable(true);
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.c(0xFF212121)); bg.setCornerRadius(dp(12));
        card.setBackground(bg);
        card.setPadding(dp(24), dp(22), dp(12), dp(8));
        card.addView(text(I18n.t("¿Borrar esta descarga?"), 18, Th.c(0xFFF1F1F1), true));
        TextView m = text(f.getName(), 14, Th.c(0xFFAAAAAA), false);
        m.setPadding(0, dp(10), dp(12), dp(14));
        card.addView(m);
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        TextView no = text(I18n.t("Cancelar"), 14, Th.c(0xFF3EA6FF), true), yes = text(I18n.t("Borrar"), 14, Th.c(0xFF3EA6FF), true);
        no.setPadding(dp(16), dp(12), dp(16), dp(12));
        yes.setPadding(dp(16), dp(12), dp(16), dp(12));
        no.setOnClickListener(v -> root.removeView(dlg));
        yes.setOnClickListener(v -> {
            root.removeView(dlg);
            if (f.delete()) { toast(I18n.t("Borrado")); loadFiles(); } else toast(I18n.t("No se ha podido borrar"));
        });
        row.addView(no); row.addView(yes);
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        int w = (int) Math.min(dp(340), act.getResources().getDisplayMetrics().widthPixels - dp(48));
        dlg.addView(card, new FrameLayout.LayoutParams(w, -2, Gravity.CENTER));
        dlg.setOnClickListener(v -> root.removeView(dlg));
        root.addView(dlg, new FrameLayout.LayoutParams(-1, -1));
    }
}
