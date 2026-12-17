package eus.garbi;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Hoja de «Compartir» como la de la app oficial: momento del vídeo, apps de compartir, copiar enlace y Quick Share. */
final class ShareSheet {
    private static final String[] PREFERRED = {
            "com.whatsapp", "com.twitter.android", "com.instagram.android", "com.google.android.gm",
            "org.telegram.messenger", "com.facebook.katana", "com.facebook.orca", "com.reddit.frontpage",
            "com.google.android.apps.messaging", "com.discord", "com.google.android.keep", "com.whatsapp.w4b"};

    private final MainActivity act;
    private final ViewGroup root;
    private final float d;
    private FrameLayout dim;
    private LinearLayout panel;

    ShareSheet(MainActivity a, ViewGroup root) {
        this.act = a; this.root = root;
        d = a.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) { return Math.round(v * d); }

    boolean isOpen() { return dim != null; }

    static String fmtTime(int s) {
        int h = s / 3600, m = (s % 3600) / 60, ss = s % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, ss) : String.format(java.util.Locale.ROOT, "%d:%02d", m, ss);
    }

    void show(String id, String title, boolean isShort, int atSec) {
        if (id == null || id.isEmpty()) return;
        close();
        final String base = isShort ? "https://youtube.com/shorts/" + id : "https://youtu.be/" + id;
        final boolean[] withTime = {false};
        final String t = title == null ? "" : title.replaceAll("\\s*-\\s*YouTube\\s*$", "").trim();

        dim = new FrameLayout(act);
        dim.setBackgroundColor(Th.c(0x99000000));
        dim.setElevation(dp(90));
        dim.setClickable(true);
        dim.setOnClickListener(v -> close());
        panel = new LinearLayout(act);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.c(0xFF212121));
        bg.setCornerRadii(new float[]{dp(14), dp(14), dp(14), dp(14), 0, 0, 0, 0});
        panel.setBackground(bg);
        panel.setPadding(0, dp(8), 0, dp(14));

        View handle = new View(act);
        GradientDrawable hg = new GradientDrawable(); hg.setCornerRadius(dp(2)); hg.setColor(Th.c(0x66FFFFFF));
        handle.setBackground(hg);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(36), dp(4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.bottomMargin = dp(10);
        panel.addView(handle, hl);

        // cabecera: qué se comparte + «empezar en» (solo vídeos normales)
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(4), dp(12), dp(10));
        ImageView ic = new ImageView(act);
        ic.setImageResource(R.drawable.ic_logo);
        head.addView(ic, new LinearLayout.LayoutParams(dp(32), dp(24)));
        LinearLayout ht = new LinearLayout(act);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.setPadding(dp(12), 0, dp(8), 0);
        TextView h1 = text(I18n.t("Compartiendo"), 12, Th.c(0xFFAAAAAA), false);
        TextView h2 = text(t.isEmpty() ? base : t, 14, Th.c(0xFFF1F1F1), true);
        h2.setSingleLine(true); h2.setEllipsize(TextUtils.TruncateAt.END);
        ht.addView(h1); ht.addView(h2);
        head.addView(ht, new LinearLayout.LayoutParams(0, -2, 1f));
        if (!isShort && atSec > 0) {
            TextView tm = text(fmtTime(atSec), 13, Th.c(0xFFF1F1F1), false);
            tm.setPadding(0, 0, dp(6), 0);
            head.addView(tm);
            Switch sw = new Switch(act);
            sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Th.c(0xFFFFFFFF), Th.c(0xFFBDBDBD)}));
            sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Th.c(0xFF3EA6FF), Th.c(0x55FFFFFF)}));
            sw.setOnCheckedChangeListener((b, on) -> withTime[0] = on);
            head.addView(sw);
        }
        panel.addView(head);

        // fila de apps
        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout apps = new LinearLayout(act);
        apps.setPadding(dp(8), dp(6), dp(8), dp(10));
        hs.addView(apps);
        PackageManager pm = act.getPackageManager();
        Intent probe = new Intent(Intent.ACTION_SEND).setType("text/plain");
        List<ResolveInfo> all = pm.queryIntentActivities(probe, 0);
        List<ResolveInfo> pick = new ArrayList<>();
        for (String p : PREFERRED) for (ResolveInfo r : all) if (r.activityInfo.packageName.equals(p) && !has(pick, r)) { pick.add(r); break; }
        for (ResolveInfo r : all) {
            if (pick.size() >= 9) break;
            String p = r.activityInfo.packageName;
            if (p.equals(act.getPackageName()) || has(pick, r) || p.equals("com.google.android.gms")) continue;
            pick.add(r);
        }
        for (ResolveInfo r : pick) {
            final ComponentName cn = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            apps.addView(appCell(r.loadIcon(pm), r.loadLabel(pm).toString(), () -> {
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link(base, withTime[0], atSec, isShort))
                        .putExtra(Intent.EXTRA_SUBJECT, t).setComponent(cn);
                try { act.startActivity(i); } catch (Exception e) { act.appSnack(I18n.t("No se ha podido abrir")); }
                close();
            }));
        }
        View mv = moreIcon();
        apps.addView(appCell(null, I18n.t("Más"), () -> {
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link(base, withTime[0], atSec, isShort)).putExtra(Intent.EXTRA_SUBJECT, t);
            try { act.startActivity(Intent.createChooser(i, I18n.t("Compartir"))); } catch (Exception ignored) { }
            close();
        }, mv));
        panel.addView(hs);

        View sep = new View(act);
        sep.setBackgroundColor(Th.c(0x1AFFFFFF));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 1);
        sl.bottomMargin = dp(4);
        panel.addView(sep, sl);

        panel.addView(row(R.drawable.ic_copy, I18n.t("Copiar enlace"), () -> {
            ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
            MainActivity.clipOwnAt = System.currentTimeMillis();
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("YouTxuf", link(base, withTime[0], atSec, isShort)));
            act.appSnack(I18n.t("Enlace copiado en el portapapeles"));
            close();
        }));
        Intent qs = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .setComponent(new ComponentName("com.google.android.gms", "com.google.android.gms.nearby.sharing.send.SendActivity"));
        if (pm.resolveActivity(qs, 0) == null)
            qs.setComponent(new ComponentName("com.google.android.gms", "com.google.android.gms.nearby.sharing.ShareSheetActivity"));
        if (pm.resolveActivity(qs, 0) != null) {
            final Intent q = qs;
            panel.addView(row(R.drawable.ic_quickshare, "Quick Share", () -> {
                q.putExtra(Intent.EXTRA_TEXT, link(base, withTime[0], atSec, isShort));
                try { act.startActivity(q); } catch (Exception e) { act.appSnack(I18n.t("Quick Share no está disponible")); }
                close();
            }));
        }

        dim.addView(panel, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        dragToClose(handle);
        dragToClose(head);
        dim.setAlpha(0f);
        dim.animate().alpha(1f).setDuration(160).start();
        panel.setTranslationY(dp(500));
        panel.animate().translationY(0).setDuration(280).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    }

    private static boolean has(List<ResolveInfo> l, ResolveInfo r) {
        for (ResolveInfo x : l) if (x.activityInfo.packageName.equals(r.activityInfo.packageName)) return true;
        return false;
    }

    private static String link(String base, boolean t, int at, boolean isShort) {
        String u = base;
        if (t && at > 0 && !isShort) u += "?t=" + at;
        return u;
    }

    private void dragToClose(View h) {
        final float[] y0 = {0};
        h.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: y0[0] = e.getRawY(); return true;
                case MotionEvent.ACTION_MOVE: panel.setTranslationY(Math.max(0, e.getRawY() - y0[0])); return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (panel.getTranslationY() > dp(90)) close();
                    else panel.animate().translationY(0).setDuration(180).start();
                    return true;
            }
            return false;
        });
    }

    private TextView text(String s, float sp, int color, boolean medium) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private View moreIcon() {
        TextView m = text("•••", 14, Th.c(0xFFF1F1F1), true);
        m.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(Th.c(0xFF3F3F3F));
        m.setBackground(g);
        return m;
    }

    private View appCell(Drawable icon, String label, Runnable fn) { return appCell(icon, label, fn, null); }

    private View appCell(Drawable icon, String label, Runnable fn, View custom) {
        LinearLayout c = new LinearLayout(act);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(6), dp(6), dp(6), dp(4));
        c.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
        View iv;
        if (custom != null) iv = custom;
        else { ImageView i = new ImageView(act); i.setImageDrawable(icon); iv = i; }
        c.addView(iv, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView l = text(label, 11, Th.c(0xFFAAAAAA), false);
        l.setGravity(Gravity.CENTER);
        l.setMaxLines(2);
        l.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(68), -2);
        ll.topMargin = dp(6);
        c.addView(l, ll);
        c.setOnClickListener(v -> fn.run());
        return c;
    }

    private View row(int icon, String label, Runnable fn) {
        LinearLayout r = new LinearLayout(act);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(18), dp(13), dp(16), dp(13));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
        ImageView ic = new ImageView(act);
        ic.setImageResource(icon);
        ic.setColorFilter(Th.c(0xFFF1F1F1));
        r.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = text(label, 15, Th.c(0xFFF1F1F1), false);
        t.setPadding(dp(20), 0, 0, 0);
        r.addView(t);
        r.setOnClickListener(v -> fn.run());
        return r;
    }

    boolean close() {
        if (dim == null) return false;
        final FrameLayout s = dim;
        final View p = panel;
        dim = null; panel = null;
        p.animate().translationY(p.getHeight()).setDuration(200).start();
        s.animate().alpha(0f).setDuration(200).withEndAction(() -> root.removeView(s)).start();
        return true;
    }
}
