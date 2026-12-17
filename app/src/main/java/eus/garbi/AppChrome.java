package eus.garbi;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Marco propio de la app, al estilo de la app de YouTube para móvil: barra de arriba (según la página),
 * fila de pestañas de Inicio, barra de abajo (Inicio · Shorts · Crear · Tú) y la pantalla de búsqueda.
 * Las páginas siguen siendo las de YouTube; su cabecera y su barra se esconden y estas van encima, en el mismo sitio.
 */
final class AppChrome {
    interface Host {
        void loadBrowse(String url);
        void loadFull(String url);
        void openLink(String url);
        void browseJs(String js);
        void openShortsFeed();
        void openNotifications();
        void openAppSettings();
        void goBack();
        void shareUrl(String url, String title);
        void openOfficial(String what);
        void toast(String msg);
        void startVoice(int requestCode);
    }

    static final int REQ_VOICE = 7301;
    static final String[][] CHIPS = {
            {I18n.t("Inicio"), "/"},
            {I18n.t("Suscripciones"), "/feed/subscriptions"},
            {I18n.t("Música"), "/channel/UC-9-kyTW8ZkZNDHQJ6FgpwQ"},
            {I18n.t("En directo"), "/channel/UC4R8DWoMoI7CAwX8_LjQHig"},
            {I18n.t("Pódcasts"), "/podcasts"},
    };

    private final MainActivity act;
    private final ViewGroup root;
    private final Host host;
    private final float d;
    private final Handler ui = new Handler(Looper.getMainLooper());

    final LinearLayout topWrap;          // barra + pestañas (se esconden juntas al bajar)
    private final FrameLayout topBar;
    private final HorizontalScrollView chipsScroll;
    private final LinearLayout chips;
    final LinearLayout bottomBar;
    private ImageView navHome, navShorts, navAdd;
    private TextView navHomeT, navShortsT, navYouT;
    private ImageView navYou;
    private Bitmap avatar;
    private String avatarUrl = "";

    private String path = "", title = "";
    private android.animation.ObjectAnimator topFade;
    private boolean enabled = true, topHidden;
    private boolean wasIn;
    private LinearLayout navAddBox;
    private int variant = -1;              // 0 inicio · 1 tú · 2 atrás · 3 nada (búsqueda de YouTube)
    private FrameLayout search;
    private EditText searchBox;
    private LinearLayout searchList;
    private int suggestSeq;

    AppChrome(MainActivity a, ViewGroup root, Host host) {
        this.act = a; this.root = root; this.host = host;
        d = a.getResources().getDisplayMetrics().density;

        topWrap = new LinearLayout(a);
        topWrap.setOrientation(LinearLayout.VERTICAL);
        topWrap.setBackgroundColor(Th.c(0xFF0F0F0F));
        topWrap.setElevation(dp(1));
        topWrap.setClickable(true);
        topBar = new FrameLayout(a);
        topWrap.addView(topBar, new LinearLayout.LayoutParams(-1, dp(48)));
        chipsScroll = new HorizontalScrollView(a);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(a);
        chips.setPadding(dp(8), dp(4), dp(8), dp(8));
        chipsScroll.addView(chips);
        topWrap.addView(chipsScroll, new LinearLayout.LayoutParams(-1, dp(48)));
        for (int i = 0; i < CHIPS.length; i++) {
            final String[] c = CHIPS[i];
            TextView t = new TextView(a);
            t.setText(c[0]);
            t.setTextSize(16);
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(13), 0, dp(13), 0);
            t.setTag(c[1]);
            t.setOnClickListener(v -> nav(() -> { if (!samePath(c[1])) host.loadBrowse("https://m.youtube.com" + c[1]); else host.browseJs("window.scrollTo({top:0,behavior:'smooth'})"); }));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(36));
            lp.rightMargin = dp(0);
            chips.addView(t, lp);
        }
        root.addView(topWrap, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        bottomBar = new LinearLayout(a);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Th.c(0xF2242424), Th.c(0xF21A1A1A)}));
        bottomBar.setElevation(dp(1));
        bottomBar.setClickable(true);
        buildBottom();
        View line = new View(a);
        line.setBackgroundColor(Th.c(0x0FFFFFFF));
        FrameLayout bottomWrap = new FrameLayout(a);
        bottomWrap.addView(bottomBar, new FrameLayout.LayoutParams(-1, dp(48), Gravity.BOTTOM));
        bottomWrap.addView(line, new FrameLayout.LayoutParams(-1, 1, Gravity.TOP));
        bottomWrap.setElevation(dp(1));
        root.addView(bottomWrap, new FrameLayout.LayoutParams(-1, dp(48) + 1, Gravity.BOTTOM));
        bottomHolder = bottomWrap;
        update("/", "");
    }

    private final FrameLayout bottomHolder;

    private int dp(float v) { return Math.round(v * d); }

    private boolean npOpen;
    private String basePath = "";
    /** Quita las barras de la pantalla (para volver a montarlas con otro tema). */
    void dispose() {
        root.removeView(topWrap);
        root.removeView(bottomHolder);
        if (search != null) { root.removeView(search); search = null; }
        if (freshPill != null) root.removeView(freshPill);
    }

    String avatarUrl() { return avatarUrl; }

    void setNotifsOpen(boolean on) { if (on && !npOpen) basePath = path; npOpen = on; if (on) showTop(true, true); }

    /** Si el panel de avisos está abierto se cierra primero; luego la acción. */
    private void nav(Runnable r) {
        if (!npOpen) { r.run(); return; }
        npOpen = false;
        path = basePath;
        host.browseJs("window.__garbiCloseNotifs&&__garbiCloseNotifs()");
        ui.postDelayed(r, 60);
    }

    private RippleDrawable ripple(boolean round) {
        GradientDrawable m = new GradientDrawable();
        m.setColor(Th.c(0xFFFFFFFF));
        if (round) m.setShape(GradientDrawable.OVAL); else m.setCornerRadius(dp(8));
        return new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), null, m);
    }

    private ImageView iconBtn(int res, View.OnClickListener l) {
        ImageView b = new ImageView(act);
        b.setImageResource(res);
        b.setColorFilter(Th.c(0xFFF1F1F1));
        b.setPadding(dp(9), dp(9), dp(9), dp(9));
        b.setBackground(ripple(true));
        b.setOnClickListener(l);
        return b;
    }

    // ------------------------------------------------------------------ barra de abajo
    private LinearLayout navItem(View icon, TextView label, View.OnClickListener l) {
        LinearLayout it = new LinearLayout(act);
        it.setOrientation(LinearLayout.VERTICAL);
        it.setGravity(Gravity.CENTER);
        it.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, null));
        it.addView(icon, new LinearLayout.LayoutParams(dp(27), dp(27)));
        if (label != null) label.setContentDescription(label.getText());
        if (false) {
            label.setTextSize(10);
            label.setTextColor(Th.c(0xFFF1F1F1));
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(2), 0, 0);
            it.addView(label, new LinearLayout.LayoutParams(-2, -2));
        }
        it.setOnClickListener(l);
        bottomBar.addView(it, new LinearLayout.LayoutParams(0, -1, 1f));
        return it;
    }

    private void buildBottom() {
        navHome = new ImageView(act); navHome.setColorFilter(Th.c(0xFFF1F1F1));
        navHomeT = new TextView(act); navHomeT.setText(I18n.t("Inicio"));
        navItem(navHome, navHomeT, v -> {
            // sin sesión: Inicio lleva siempre a la portada (la del buscador), esté donde esté la página
            if (!LoginScreen.loggedIn()) { npOpen = false; act.anonHome(); return; }
            if (npOpen && sameBase("/")) { nav(() -> { }); return; }
            nav(() -> {
                if (samePath("/")) host.browseJs("window.scrollTo({top:0,behavior:'smooth'})");
                else host.loadBrowse("https://m.youtube.com/");
            });
        });
        navShorts = new ImageView(act); navShorts.setColorFilter(Th.c(0xFFF1F1F1));
        navShortsT = new TextView(act); navShortsT.setText("Shorts");
        navItem(navShorts, navShortsT, v -> nav(host::openShortsFeed));
        navAdd = new ImageView(act); navAdd.setColorFilter(Th.c(0xFFF1F1F1));
        navAdd.setImageResource(R.drawable.ic_nav_add);
        navAddBox = navItem(navAdd, null, v -> showCreate());
        ((LinearLayout.LayoutParams) navAdd.getLayoutParams()).width = dp(32);
        ((LinearLayout.LayoutParams) navAdd.getLayoutParams()).height = dp(32);
        navYou = new ImageView(act);
        navYouT = new TextView(act); navYouT.setText(I18n.t("Tú"));
        navItem(navYou, navYouT, v -> {
            if (!LoginScreen.loggedIn()) { act.openLogin(); return; }      // sin sesión: la pantalla de inicio de sesión
            if (npOpen && sameBase("/feed/you")) { nav(() -> { }); return; }
            nav(() -> {
                if (samePath("/feed/you")) host.browseJs("window.scrollTo({top:0,behavior:'smooth'})");
                else host.loadBrowse("https://m.youtube.com/feed/you");
            });
        });
        paintAvatar(false);
    }

    private void paintAvatar(boolean sel) {
        int sz = dp(27);
        Bitmap b = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = sz / 2f;
        if (avatar != null) {
            android.graphics.BitmapShader sh = new android.graphics.BitmapShader(Bitmap.createScaledBitmap(avatar, sz, sz, true),
                    android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
            p.setShader(sh);
            c.drawCircle(r, r, sel ? r - dp(1.5f) : r, p);
            p.setShader(null);
        } else {
            p.setColor(Th.c(0xFF606060));
            c.drawCircle(r, r, sel ? r - dp(1.5f) : r, p);
        }
        if (sel) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1.5f));
            p.setColor(Th.c(0xFFF1F1F1));
            c.drawCircle(r, r, r - dp(0.75f), p);
        }
        navYou.setImageBitmap(b);
    }

    /** Foto de tu cuenta (la pasa la página). */
    void setAvatar(String url) {
        if (url == null) return;
        if (url.isEmpty()) { avatarUrl = ""; avatar = null; paintAvatar(isYou()); return; }
        if (url.equals(avatarUrl)) return;
        avatarUrl = url;
        new Thread(() -> {
            try {
                String u = url.startsWith("//") ? "https:" + url : url;
                HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                try (InputStream in = c.getInputStream()) {
                    Bitmap b = BitmapFactory.decodeStream(in);
                    if (b != null) ui.post(() -> { avatar = b; paintAvatar(isYou()); });
                }
            } catch (Exception ignored) { }
        }).start();
    }

    private boolean samePath(String p) {
        String a = path.replaceAll("/+$", ""), b = p.replaceAll("/+$", "");
        return a.equals(b) || (b.isEmpty() && a.isEmpty());
    }

    private boolean sameBase(String p) {
        String a = basePath.replaceAll("/+$", ""), b = p.replaceAll("/+$", "");
        return a.equals(b);
    }

    private boolean isYou() { return path.startsWith("/feed/you") || path.startsWith("/feed/library") || path.startsWith("/feed/account"); }
    private boolean isHomeLike() {
        if (path.isEmpty() || path.equals("/")) return true;
        for (String[] c : CHIPS) if (!c[1].equals("/") && path.startsWith(c[1])) return true;
        return false;
    }

    // ------------------------------------------------------------------ según la página
    void setEnabled(boolean on) {
        enabled = on;
        topWrap.setVisibility(on ? View.VISIBLE : View.GONE);
        bottomHolder.setVisibility(on ? View.VISIBLE : View.GONE);
        applyPageClasses();
    }

    boolean isEnabled() { return enabled; }

    /** Un menú de YouTube sale desde abajo: la barra de abajo se aparta para no taparlo. */
    void setBottomHidden(boolean hide) {
        if (viewer) return;
        bottomHolder.animate().cancel();
        bottomHolder.animate().translationY(hide ? bottomHolder.getHeight() + dp(4) : 0).setDuration(hide ? 140 : 220).start();
    }

    void update(String p, String t) {
        if (p != null && !p.equals(path)) hideFreshPill();
        path = p == null ? "" : p;
        if (t != null) title = t.replaceAll("\\s*-\\s*YouTube\\s*$", "").trim();
        int v = isHomeLike() ? 0 : isYou() ? 1 : path.startsWith("/results") ? 3 : 2;
        if (v != variant && variant >= 0) {
            // fundido propio (no el de la vista: ese lo cancela el esconder/mostrar la barra y se quedaba a medias)
            if (topFade != null) topFade.cancel();
            topFade = android.animation.ObjectAnimator.ofFloat(topWrap, "alpha", 0.25f, 1f);
            topFade.setDuration(260);
            topFade.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) { topWrap.setAlpha(1f); }
                @Override public void onAnimationCancel(android.animation.Animator a) { topWrap.setAlpha(1f); }
            });
            topFade.start();
        }
        boolean in = LoginScreen.loggedIn();
        if (v != variant || v == 2 || v == 3 || in != wasIn) { wasIn = in; buildTop(v); }
        variant = v;
        // pestañas de arriba
        for (int i = 0; i < chips.getChildCount(); i++) {
            TextView c = (TextView) chips.getChildAt(i);
            String cp = (String) c.getTag();
            boolean sel = cp.equals("/") ? (path.isEmpty() || path.equals("/")) : path.startsWith(cp);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(18));
            if (sel) {
                g.setColors(new int[]{Th.c(0xFF2E2628), Th.c(0xFF242022)});
                g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
                g.setStroke(dp(1), Th.c(0x40FF4E6A));
            } else g.setColor(Th.c(0x00000000));
            c.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), g, null));
            c.setTextColor(Th.c(0xFFF1F1F1));
        }
        chipsScroll.setVisibility(v == 0 && in ? View.VISIBLE : View.GONE);
        if (navAddBox != null) navAddBox.setVisibility(in ? View.VISIBLE : View.GONE);     // «Crear» necesita cuenta   // sin sesión, sin pestañas
        // «Tú»: la barra sigue el tono rojizo de la página, como en la app
        if (v == 1 && !Th.light) topWrap.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Th.c(0xFF4A1A08), Th.c(0xFF2C120A), Th.c(0xFF1A0E0B)}));
        else topWrap.setBackgroundColor(Th.c(0xFF0F0F0F));
        // abajo
        boolean home = path.isEmpty() || path.equals("/");
        navHome.setImageResource(home ? R.drawable.ic_nav_home : R.drawable.ic_nav_home_o);
        navShorts.setImageResource(R.drawable.ic_nav_shorts_o);
        paintAvatar(isYou());
        showTop(true, false);
        setEnabled(enabled);
    }

    // ------------------------------------------------------------------ resultados: búsqueda actual y filtros
    private String query = "", spParam = "";
    void setUrl(String url) {
        try {
            android.net.Uri u = android.net.Uri.parse(url);
            String q = u.getQueryParameter("search_query");
            if (q == null) q = u.getQueryParameter("q");
            String sp = u.getQueryParameter("sp");
            boolean ch = !(q == null ? "" : q).equals(query);
            query = q == null ? "" : q;
            spParam = sp == null ? "" : sp;
            if (ch && variant == 3) buildTop(3);
        } catch (Exception ignored) { }
    }

    private void resultsMenu() {
        sheet("", new String[][]{
                {String.valueOf(R.drawable.ic_tune), I18n.t("Filtros de búsqueda"), "filters"},
                {String.valueOf(R.drawable.ic_history), I18n.t("Historial de búsquedas"), "hist"},
        }, k -> { if ("filters".equals(k)) filtersDialog(); else openSearch(""); });
    }

    // filtros (como en la app): se guardan como el parámetro «sp» de YouTube
    private int fType, fDur, fDate, fSort;
    private final java.util.LinkedHashSet<Integer> fFeat = new java.util.LinkedHashSet<>();
    private static final String[] TYPES = {I18n.t("Todo"), I18n.t("Vídeos"), I18n.t("Canales"), I18n.t("Listas de reproducción"), I18n.t("Películas")};
    private static final int[] TYPE_V = {0, 1, 2, 3, 4};
    private static final String[] DURS = {I18n.t("Cualquiera"), I18n.t("Menos de 4 minutos"), I18n.t("De 4 a 20 minutos"), I18n.t("Más de 20 minutos")};
    private static final int[] DUR_V = {0, 1, 3, 2};
    private static final String[] DATES = {I18n.t("Cualquier momento"), I18n.t("Hoy"), I18n.t("Esta semana"), I18n.t("Este mes"), I18n.t("Este año")};
    private static final int[] DATE_V = {0, 2, 3, 4, 5};
    private static final String[] SORTS = {I18n.t("Relevancia"), I18n.t("Popularidad"), I18n.t("Fecha de subida"), I18n.t("Valoración")};
    private static final int[] SORT_V = {0, 3, 2, 1};
    private static final String[] FEATS = {I18n.t("En directo"), "4K", "HD", I18n.t("Subtítulos"), "Creative Commons", "360°", "VR180", "3D", "HDR", I18n.t("Ubicación"), I18n.t("Comprado")};
    private static final int[] FEAT_F = {8, 14, 4, 5, 6, 15, 26, 7, 25, 23, 9};

    private static String buildSp(int sort, int date, int type, int dur, java.util.Set<Integer> feats) {
        java.io.ByteArrayOutputStream f = new java.io.ByteArrayOutputStream();
        if (date > 0) { f.write(1 << 3); f.write(date); }
        if (type > 0) { f.write(2 << 3); f.write(type); }
        if (dur > 0) { f.write(3 << 3); f.write(dur); }
        for (int ft : feats) { varint(f, ft << 3); f.write(1); }
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        if (sort > 0) { o.write(1 << 3); o.write(sort); }
        byte[] fb = f.toByteArray();
        if (fb.length > 0) { o.write((2 << 3) | 2); o.write(fb.length); o.write(fb, 0, fb.length); }
        byte[] all = o.toByteArray();
        return all.length == 0 ? "" : android.util.Base64.encodeToString(all, android.util.Base64.NO_WRAP);
    }

    private static void varint(java.io.ByteArrayOutputStream o, int v) {
        while ((v & ~0x7F) != 0) { o.write((v & 0x7F) | 0x80); v >>>= 7; }
        o.write(v);
    }

    private void filtersDialog() {
        final int[] st = {fType, fDur, fDate, fSort};
        final java.util.LinkedHashSet<Integer> feats = new java.util.LinkedHashSet<>(fFeat);
        FrameLayout dim = new FrameLayout(act);
        dim.setBackgroundColor(Th.c(0x99000000));
        dim.setElevation(dp(42));
        dim.setClickable(true);
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        GradientDrawable cg = new GradientDrawable(); cg.setCornerRadius(dp(12)); cg.setColor(Th.c(0xFF282828));
        card.setBackground(cg);
        card.setPadding(dp(20), dp(20), dp(12), dp(8));
        TextView h = text(I18n.t("Filtros de búsqueda"), 18, Th.c(0xFFF1F1F1), true);
        h.setPadding(0, 0, 0, dp(12));
        card.addView(h);
        String[][] names = {TYPES, DURS, DATES, SORTS};
        String[] labels = {I18n.t("Tipo"), I18n.t("Duración"), I18n.t("Fecha de subida"), I18n.t("Prioridad")};
        for (int r = 0; r < 4; r++) {
            final int ri = r;
            LinearLayout row = new LinearLayout(act);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), dp(4), dp(6));
            TextView lb = text(labels[r], 13, Th.c(0xFFAAAAAA), false);
            lb.setSingleLine(false);
            row.addView(lb, new LinearLayout.LayoutParams(dp(78), -2));
            TextView val = text(names[r][st[r]], 15, Th.c(0xFFF1F1F1), false);
            val.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, act.getDrawable(R.drawable.ic_expand_more), null);
            val.setPadding(dp(8), dp(8), 0, dp(8));
            val.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
            val.setOnClickListener(x -> {
                android.widget.PopupMenu pm = new android.widget.PopupMenu(new android.view.ContextThemeWrapper(act, android.R.style.Theme_DeviceDefault), x);
                for (int i = 0; i < names[ri].length; i++) pm.getMenu().add(0, i, i, names[ri][i]);
                pm.setOnMenuItemClickListener(mi -> { st[ri] = mi.getItemId(); val.setText(names[ri][st[ri]]); return true; });
                pm.show();
            });
            row.addView(val, new LinearLayout.LayoutParams(0, -2, 1f));
            card.addView(row);
        }
        TextView fh = text(I18n.t("Características"), 13, Th.c(0xFFAAAAAA), false);
        fh.setPadding(0, dp(14), 0, dp(8));
        card.addView(fh);
        android.widget.GridLayout grid = null;
        LinearLayout flow = new LinearLayout(act);
        flow.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = null;
        int used = 0, maxW = Math.min(act.getResources().getDisplayMetrics().widthPixels, dp(420)) - dp(96);
        for (int i = 0; i < FEATS.length; i++) {
            final int fv = FEAT_F[i];
            TextView c = text(FEATS[i], 13, Th.c(0xFF3EA6FF), false);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(12), dp(6), dp(12), dp(6));
            Runnable paint = () -> {
                boolean on = feats.contains(fv);
                GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(16));
                g.setColor(on ? Th.c(0xFF3EA6FF) : Th.c(0x00000000)); g.setStroke(dp(1), Th.c(0xFF3EA6FF));
                c.setBackground(g);
                c.setTextColor(on ? Th.c(0xFF0F0F0F) : Th.c(0xFF3EA6FF));
            };
            paint.run();
            c.setOnClickListener(x -> { if (!feats.remove(fv)) feats.add(fv); paint.run(); });
            c.measure(0, 0);
            int w = c.getMeasuredWidth() + dp(8);
            if (line == null || used + w > maxW) {
                line = new LinearLayout(act);
                LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
                ll.bottomMargin = dp(8);
                flow.addView(line, ll);
                used = 0;
            }
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
            cl.rightMargin = dp(8);
            line.addView(c, cl);
            used += w;
        }
        card.addView(flow);
        LinearLayout btns = new LinearLayout(act);
        btns.setGravity(Gravity.END);
        btns.setPadding(0, dp(12), 0, 0);
        TextView cancel = text(I18n.t("Cancelar"), 14, Th.c(0xFF3EA6FF), true);
        TextView ok = text(I18n.t("Aplicar"), 14, Th.c(0xFF3EA6FF), true);
        for (TextView b : new TextView[]{cancel, ok}) {
            b.setPadding(dp(14), dp(10), dp(14), dp(10));
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x223EA6FF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
            btns.addView(b);
        }
        card.addView(btns);
        cancel.setOnClickListener(x -> root.removeView(dim));
        dim.setOnClickListener(x -> root.removeView(dim));
        ok.setOnClickListener(x -> {
            root.removeView(dim);
            fType = st[0]; fDur = st[1]; fDate = st[2]; fSort = st[3];
            fFeat.clear(); fFeat.addAll(feats);
            String sp = buildSp(SORT_V[fSort], DATE_V[fDate], TYPE_V[fType], DUR_V[fDur], fFeat);
            try {
                host.loadFull("https://m.youtube.com/results?search_query=" + URLEncoder.encode(query, "UTF-8") + (sp.isEmpty() ? "" : "&sp=" + URLEncoder.encode(sp, "UTF-8")));
            } catch (Exception ignored) { }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(act.getResources().getDisplayMetrics().widthPixels - dp(32), dp(420)), -2, Gravity.CENTER);
        dim.addView(card, lp);
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        card.setScaleX(0.92f); card.setScaleY(0.92f); card.setAlpha(0f);
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180).start();
    }

    void setTitle(String t) {
        if (t == null) return;
        String nt = t.replaceAll("\\s*-\\s*YouTube\\s*$", "").trim();
        if (nt.equals(title)) return;
        title = nt;
        if (variant == 2) buildTop(2);
    }

    /** Clases en la página: se esconde la cabecera y/o la barra de YouTube (las nuestras van en su sitio). */
    void applyPageClasses() {
        boolean top = enabled, bot = enabled;
        host.browseJs("(function(h){if(!h)return;h.classList.toggle('garbi-nt'," + top + ");h.classList.toggle('garbi-nb'," + bot + ");h.classList.toggle('garbi-nh'," + (enabled && variant == 0) + ");})(document.documentElement)");
    }

    private TextView text(String s, float sp, int color, boolean medium) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private void buildTop(int v) {
        topBar.removeAllViews();
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), 0, dp(4), 0);
        topBar.addView(row, new FrameLayout.LayoutParams(-1, -1));
        if (v == 0) {
            // logotipo de la app + nombre
            LinearLayout brand = new LinearLayout(act);
            brand.setGravity(Gravity.CENTER_VERTICAL);
            brand.setPadding(dp(10), 0, dp(6), 0);
            ImageView lg = new ImageView(act);
            lg.setImageResource(R.drawable.ic_logo);
            brand.addView(lg, new LinearLayout.LayoutParams(dp(30), dp(22)));
            TextView nm = text("YouTxuf", 22, Th.c(0xFFF1F1F1), false);
            nm.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            nm.setPadding(dp(3), 0, 0, 0);
            nm.setLetterSpacing(-0.03f);
            brand.addView(nm);
            brand.setOnClickListener(x -> host.browseJs("window.scrollTo({top:0,behavior:'smooth'})"));
            brand.setOnLongClickListener(x -> { act.showSplashChooser(); return true; });
            row.addView(brand, new LinearLayout.LayoutParams(0, -1, 1f));
            if (!LoginScreen.loggedIn()) row.addView(iconBtn(R.drawable.ic_gear, x -> host.openAppSettings()), new LinearLayout.LayoutParams(dp(44), dp(44)));
            if (LoginScreen.loggedIn()) {      // sin sesión: ni avisos ni lupa (se busca desde el cuadro de la página)
                row.addView(iconBtn(R.drawable.ic_bell, x -> host.openNotifications()), new LinearLayout.LayoutParams(dp(44), dp(44)));
                row.addView(iconBtn(R.drawable.ic_search, x -> openSearch("")), new LinearLayout.LayoutParams(dp(44), dp(44)));
            }
        } else if (v == 1) {
            // «Tú»: cuentas + iconos + ajustes
            TextView acc = text(I18n.t("Cuentas"), 14, Th.c(0xFFF1F1F1), true);
            acc.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, act.getDrawable(R.drawable.ic_expand_more), null);
            acc.setCompoundDrawablePadding(dp(2));
            acc.setGravity(Gravity.CENTER_VERTICAL);
            acc.setPadding(dp(14), 0, dp(8), 0);
            GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(18)); g.setColor(Th.c(0x1AFFFFFF));
            acc.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), g, null));
            acc.setOnClickListener(x -> host.browseJs("(function(){var b=document.querySelector('ytm-topbar-menu-button-renderer button,.topbar-menu-button-avatar-button,ytm-topbar-menu-button-renderer');if(b)b.click();else location.href='/select_site';})()"));
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-2, dp(34));
            al.leftMargin = dp(8);
            boolean in1 = LoginScreen.loggedIn();
            if (in1) row.addView(acc, al);
            row.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
            if (in1) row.addView(iconBtn(R.drawable.ic_bell, x -> host.openNotifications()), new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(iconBtn(R.drawable.ic_search, x -> openSearch("")), new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(iconBtn(R.drawable.ic_gear, x -> host.openAppSettings()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        } else if (v == 3) {
            // resultados: ← [búsqueda ✕] micro ⋮
            row.addView(iconBtn(R.drawable.ic_back, x -> host.goBack()), new LinearLayout.LayoutParams(dp(44), dp(44)));
            FrameLayout pill = new FrameLayout(act);
            GradientDrawable pg = new GradientDrawable(); pg.setCornerRadius(dp(20)); pg.setColor(Th.c(0x1FFFFFFF));
            pill.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), pg, null));
            TextView qt = text(query, 16, Th.c(0xFFF1F1F1), false);
            qt.setGravity(Gravity.CENTER_VERTICAL);
            qt.setPadding(dp(14), 0, dp(40), 0);
            pill.addView(qt, new FrameLayout.LayoutParams(-1, -1));
            pill.setOnClickListener(x -> openSearch(query));
            ImageView cl = iconBtn(R.drawable.ic_close, x -> openSearch(""));
            cl.setPadding(dp(9), dp(9), dp(9), dp(9));
            pill.addView(cl, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.END | Gravity.CENTER_VERTICAL));
            row.addView(pill, new LinearLayout.LayoutParams(0, dp(38), 1f));
            row.addView(iconBtn(R.drawable.ic_mic, x -> startVoice()), new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(iconBtn(R.drawable.ic_more_v, x -> resultsMenu()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        } else if (v == 2) {
            row.addView(iconBtn(R.drawable.ic_back, x -> host.goBack()), new LinearLayout.LayoutParams(dp(44), dp(44)));
            TextView tt = text(title, 18, Th.c(0xFFF1F1F1), true);
            tt.setPadding(dp(8), 0, dp(8), 0);
            row.addView(tt, new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(iconBtn(R.drawable.ic_search, x -> openSearch("")), new LinearLayout.LayoutParams(dp(44), dp(44)));
            row.addView(iconBtn(R.drawable.ic_more_v, x -> host.shareUrl("https://www.youtube.com" + path, title)), new LinearLayout.LayoutParams(dp(44), dp(44)));
        }
    }

    // ------------------------------------------------------------------ se esconde al bajar, vuelve al subir
    private int lastY;
    void onScroll(int y) {
        int dy = y - lastY;
        lastY = y;
        if (!enabled || npOpen) return;
        if (y < dp(10)) showTop(true, true);
        else if (dy > dp(4)) showTop(false, true);
        else if (dy < -dp(6)) showTop(true, true);
    }

    private boolean viewer = false;
    /** Visor de imágenes a pantalla completa: las barras de arriba y de abajo se apartan y vuelven al cerrarlo. */
    void setViewer(boolean on) {
        viewer = on;
        float ty = on || topHidden ? -topWrap.getHeight() - dp(2) : 0;
        topWrap.animate().cancel(); topWrap.animate().translationY(ty).setDuration(160).start();
        bottomHolder.animate().cancel(); bottomHolder.animate().translationY(on ? bottomHolder.getHeight() + dp(4) : 0).setDuration(160).start();
    }

    private void showTop(boolean show, boolean anim) {
        if (viewer) { topHidden = !show; return; }
        if (show == !topHidden && anim) return;
        topHidden = !show;
        float ty = show ? 0 : -topWrap.getHeight() - dp(2);
        topWrap.animate().cancel();
        if (anim) topWrap.animate().translationY(ty).setDuration(180).start();
        else topWrap.setTranslationY(ty);
    }

    // ------------------------------------------------------------------ «↻ Últimos vídeos» (al volver tras un rato, como en la app)
    private TextView freshPill;
    void showFreshPill(Runnable onTap) {
        if (!enabled || variant != 0 || !(path.isEmpty() || path.equals("/"))) return;
        if (freshPill == null) {
            freshPill = text(I18n.t("Últimos vídeos"), 14, Th.c(0xFFFFFFFF), true);
            freshPill.setGravity(Gravity.CENTER);
            freshPill.setCompoundDrawablesRelativeWithIntrinsicBounds(act.getDrawable(R.drawable.ic_replay), null, null, null);
            freshPill.setCompoundDrawableTintList(ColorStateList.valueOf(Th.c(0xFFFFFFFF)));
            freshPill.setCompoundDrawablePadding(dp(6));
            freshPill.setPadding(dp(14), 0, dp(16), 0);
            GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(18)); g.setColor(Th.c(0xFF3EA6FF));
            freshPill.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), g, null));
            freshPill.setElevation(dp(6));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, dp(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            lp.topMargin = dp(104);
            root.addView(freshPill, lp);
        }
        freshPill.setOnClickListener(v -> { hideFreshPill(); onTap.run(); });
        freshPill.setVisibility(View.VISIBLE);
        freshPill.setAlpha(0f);
        freshPill.setTranslationY(-dp(20));
        freshPill.animate().alpha(1f).translationY(0).setDuration(260).start();
        ui.removeCallbacks(hideFresh);
        ui.postDelayed(hideFresh, 8000);
    }
    private final Runnable hideFresh = this::hideFreshPill;
    void hideFreshPill() {
        if (freshPill == null || freshPill.getVisibility() != View.VISIBLE) return;
        freshPill.animate().alpha(0f).translationY(-dp(20)).setDuration(200).withEndAction(() -> freshPill.setVisibility(View.GONE)).start();
    }

    // ------------------------------------------------------------------ Crear (+)
    private void showCreate() {
        sheet(I18n.t("Crear"), new String[][]{
                {String.valueOf(R.drawable.ic_nav_shorts_o), I18n.t("Crear un Short"), "short"},
                {String.valueOf(R.drawable.ic_upload), I18n.t("Subir un vídeo"), "upload"},
                {String.valueOf(R.drawable.ic_live), I18n.t("Emitir en directo"), "live"},
                {String.valueOf(R.drawable.ic_edit), I18n.t("Crear publicación"), "post"},
        }, k -> host.openOfficial(k));
    }

    interface Pick { void on(String key); }

    private FrameLayout sheetView;

    boolean closeSheet() {
        if (sheetView == null) return false;
        final FrameLayout s = sheetView;
        sheetView = null;
        View panel = s.getChildAt(0);
        panel.animate().translationY(panel.getHeight()).setDuration(180).start();
        s.animate().alpha(0f).setDuration(180).withEndAction(() -> root.removeView(s)).start();
        return true;
    }

    private void sheet(String title, String[][] rows, Pick pick) {
        closeSheet();
        FrameLayout dim = new FrameLayout(act);
        dim.setBackgroundColor(Th.c(0x99000000));
        dim.setElevation(dp(40));
        dim.setClickable(true);
        dim.setOnClickListener(v -> closeSheet());
        LinearLayout p = new LinearLayout(act);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Th.c(0xFF212121));
        bg.setCornerRadii(new float[]{dp(12), dp(12), dp(12), dp(12), 0, 0, 0, 0});
        p.setBackground(bg);
        p.setPadding(0, dp(8), 0, dp(12));
        View handle = new View(act);
        handle.setBackgroundResource(R.drawable.handle);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(dp(36), dp(4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.bottomMargin = dp(8);
        p.addView(handle, hl);
        if (!title.isEmpty()) {
            TextView h = text(title, 18, Th.c(0xFFF1F1F1), true);
            h.setPadding(dp(16), dp(4), dp(16), dp(10));
            p.addView(h);
        }
        for (String[] r : rows) {
            LinearLayout it = new LinearLayout(act);
            it.setGravity(Gravity.CENTER_VERTICAL);
            it.setPadding(dp(16), dp(12), dp(16), dp(12));
            it.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
            ImageView ic = new ImageView(act);
            ic.setImageResource(Integer.parseInt(r[0]));
            ic.setColorFilter(Th.c(0xFFF1F1F1));
            it.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView t = new TextView(act);
            t.setText(r[1]);
            t.setTextColor(r[2].equals("-") ? Th.c(0xFFAAAAAA) : Th.c(0xFFF1F1F1));
            t.setTextSize(r[2].equals("-") ? 13 : 15);
            t.setPadding(dp(20), 0, 0, 0);
            it.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            final String k = r[2];
            it.setOnClickListener(v -> { closeSheet(); pick.on(k); });
            p.addView(it);
        }
        dim.addView(p, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        sheetView = dim;
        dim.setAlpha(0f);
        dim.animate().alpha(1f).setDuration(160).start();
        p.setTranslationY(dp(400));
        p.animate().translationY(0).setDuration(240).setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    }

    // ------------------------------------------------------------------ búsqueda
    boolean isSearchOpen() { return search != null; }

    void openSearch(String q) {
        if (search != null) return;
        search = new FrameLayout(act);
        search.setBackgroundColor(Th.c(0xFF0F0F0F));
        search.setElevation(dp(38));
        search.setClickable(true);
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        search.addView(col, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout bar = new LinearLayout(act);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), 0, dp(4), 0);
        bar.addView(iconBtn(R.drawable.ic_back, v -> closeSearch()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        FrameLayout boxW = new FrameLayout(act);
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(20)); g.setColor(Th.c(0x1FFFFFFF));
        boxW.setBackground(g);
        searchBox = new EditText(act);
        searchBox.setHint(I18n.t("Buscar en YouTxuf"));
        searchBox.setHintTextColor(Th.c(0xFFAAAAAA));
        searchBox.setTextColor(Th.c(0xFFF1F1F1));
        searchBox.setTextSize(16);
        searchBox.setSingleLine(true);
        searchBox.setBackground(null);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBox.setPadding(dp(14), 0, dp(40), 0);
        searchBox.setText(q);
        boxW.addView(searchBox, new FrameLayout.LayoutParams(-1, -1));
        ImageView clear = iconBtn(R.drawable.ic_close, v -> searchBox.setText(""));
        clear.setPadding(dp(9), dp(9), dp(9), dp(9));
        boxW.addView(clear, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.END | Gravity.CENTER_VERTICAL));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(40), 1f);
        bar.addView(boxW, bl);
        ImageView mic = iconBtn(R.drawable.ic_mic, v -> host.startVoice(REQ_VOICE));
        GradientDrawable mg = new GradientDrawable(); mg.setShape(GradientDrawable.OVAL); mg.setColor(Th.c(0x1FFFFFFF));
        mic.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), mg, null));
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(dp(40), dp(40));
        ml.leftMargin = dp(8); ml.rightMargin = dp(4);
        bar.addView(mic, ml);
        col.addView(bar, new LinearLayout.LayoutParams(-1, dp(56)));
        ScrollView sv = new ScrollView(act);
        searchList = new LinearLayout(act);
        searchList.setOrientation(LinearLayout.VERTICAL);
        sv.addView(searchList);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                // enlace de YouTube PEGADO (entra de golpe, no letra a letra): se abre al instante, sin tener que pulsar «buscar»
                if (c - b >= 12 && search != null) {
                    final String all = s.toString(), link = MainActivity.ytLinkFrom(all);
                    if (link != null && link.replaceFirst("^https://[^/]+", "").length() > 1) searchBox.post(() -> { if (search != null && all.equals(searchBox.getText().toString())) doSearch(all); });
                }
            }
            @Override public void afterTextChanged(Editable s) { clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE); fillList(s.toString()); }
        });
        clear.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
        searchBox.setOnEditorActionListener((v, id, e) -> {
            if (id == EditorInfo.IME_ACTION_SEARCH || (e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER && e.getAction() == KeyEvent.ACTION_DOWN)) {
                doSearch(searchBox.getText().toString()); return true;
            }
            return false;
        });
        root.addView(search, new FrameLayout.LayoutParams(-1, -1));
        search.setAlpha(0f);
        search.animate().alpha(1f).setDuration(150).start();
        fillList(q);
        searchBox.requestFocus();
        searchBox.setSelection(searchBox.getText().length());
        ui.postDelayed(() -> {
            InputMethodManager im = (InputMethodManager) act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (im != null && searchBox != null) im.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT);
        }, 120);
    }

    boolean closeSearch() {
        if (search == null) return false;
        InputMethodManager im = (InputMethodManager) act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        final FrameLayout s = search;
        search = null;
        s.animate().alpha(0f).setDuration(140).withEndAction(() -> root.removeView(s)).start();
        return true;
    }

    void startVoice() { host.startVoice(REQ_VOICE); }

    void onVoiceResult(String q) {
        if (q == null || q.trim().isEmpty()) return;
        if (search == null) openSearch(q);
        doSearch(q);
    }

    private void doSearch(String q) {
        fType = fDur = fDate = fSort = 0; fFeat.clear();
        q = q.trim();
        if (q.isEmpty()) return;
        // si lo escrito (o pegado) es un enlace de YouTube, no se busca: se abre directamente (vídeo, canal, lista, Short…)
        String link = MainActivity.ytLinkFrom(q);
        if (link != null) { closeSearch(); host.openLink(link); return; }
        addHistory(q);
        closeSearch();
        try { host.loadFull("https://m.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8")); } catch (Exception ignored) { }
    }

    private List<String> history() {
        List<String> out = new ArrayList<>();
        try { JSONArray a = new JSONArray(App.prefs.getString("searchHist", "[]")); for (int i = 0; i < a.length(); i++) out.add(a.getString(i)); } catch (Exception ignored) { }
        return out;
    }

    private void addHistory(String q) {
        List<String> h = history();
        h.remove(q);
        h.add(0, q);
        while (h.size() > 60) h.remove(h.size() - 1);
        App.prefs.edit().putString("searchHist", new JSONArray(h).toString()).apply();
    }

    // miniatura del vídeo que abriste desde cada búsqueda (como en la app)
    void noteSearchVideo(String id) {
        if (query.isEmpty() || id == null || id.isEmpty()) return;
        try {
            org.json.JSONObject m = new org.json.JSONObject(App.prefs.getString("searchThumbs", "{}"));
            m.put(query, id);
            if (m.length() > 80) { java.util.Iterator<String> it = m.keys(); if (it.hasNext()) m.remove(it.next()); }
            App.prefs.edit().putString("searchThumbs", m.toString()).apply();
        } catch (Exception ignored) { }
    }

    private String searchThumb(String q) {
        try { return new org.json.JSONObject(App.prefs.getString("searchThumbs", "{}")).optString(q, ""); } catch (Exception e) { return ""; }
    }

    private static final java.util.Map<String, Bitmap> thumbCache = new java.util.HashMap<>();

    private void loadThumb(ImageView iv, String vid) {
        Bitmap c = thumbCache.get(vid);
        if (c != null) { iv.setImageBitmap(c); return; }
        iv.setTag(vid);
        new Thread(() -> {
            try {
                HttpURLConnection hc = (HttpURLConnection) new URL("https://i.ytimg.com/vi/" + vid + "/mqdefault.jpg").openConnection();
                hc.setConnectTimeout(6000); hc.setReadTimeout(6000);
                try (InputStream in = hc.getInputStream()) {
                    Bitmap b = BitmapFactory.decodeStream(in);
                    if (b != null) ui.post(() -> { thumbCache.put(vid, b); if (vid.equals(iv.getTag())) iv.setImageBitmap(b); });
                }
            } catch (Exception ignored) { }
        }).start();
    }

    private void removeHistory(String q) {
        List<String> h = history();
        h.remove(q);
        App.prefs.edit().putString("searchHist", new JSONArray(h).toString()).apply();
    }

    private void fillList(String q) {
        if (searchList == null) return;
        final int seq = ++suggestSeq;
        String ql = q.trim().toLowerCase(Locale.ROOT);
        List<String> hist = new ArrayList<>();
        for (String h : history()) if (ql.isEmpty() || h.toLowerCase(Locale.ROOT).startsWith(ql)) hist.add(h);
        render(hist, new ArrayList<>());
        if (ql.isEmpty()) return;
        new Thread(() -> {
            List<String> sug = new ArrayList<>();
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://suggestqueries-clients6.youtube.com/complete/search?client=youtube&ds=yt&hl=" + I18n.hl() + "&gl=" + I18n.gl() + "&ie=utf-8&oe=utf-8&q="
                        + URLEncoder.encode(q.trim(), "UTF-8")).openConnection();
                c.setConnectTimeout(5000); c.setReadTimeout(5000);
                try (InputStream in = c.getInputStream()) {
                    // la respuesta dice en qué codificación viene (antes llegaba en ISO-8859-1 y la ñ y las tildes salían rotas)
                    String cs = "UTF-8", ct = c.getContentType();
                    if (ct != null) { java.util.regex.Matcher cm = java.util.regex.Pattern.compile("(?i)charset=([\\w-]+)").matcher(ct); if (cm.find()) cs = cm.group(1); }
                    byte[] raw = readAll(in);
                    String s;
                    try { s = new String(raw, cs); } catch (java.io.UnsupportedEncodingException ue) { s = new String(raw, "UTF-8"); }
                    int a = s.indexOf('['), b = s.lastIndexOf(']');
                    if (a >= 0 && b > a) {
                        JSONArray arr = new JSONArray(s.substring(a, b + 1)).getJSONArray(1);
                        for (int i = 0; i < arr.length() && sug.size() < 12; i++) {
                            String t = arr.getJSONArray(i).getString(0);
                            if (!hist.contains(t)) sug.add(t);
                        }
                    }
                }
            } catch (Exception ignored) { }
            ui.post(() -> { if (seq == suggestSeq) render(hist, sug); });
        }).start();
    }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toByteArray();
    }

    private void render(List<String> hist, List<String> sug) {
        searchList.removeAllViews();
        for (String h : hist) searchRow(h, true);
        for (String s : sug) searchRow(s, false);
    }

    private void searchRow(String q, boolean hist) {
        LinearLayout r = new LinearLayout(act);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), 0, dp(4), 0);
        r.setMinimumHeight(dp(52));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new ColorDrawable(Th.c(0xFFFFFFFF))));
        ImageView ic = new ImageView(act);
        ic.setImageResource(hist ? R.drawable.ic_history : R.drawable.ic_search);
        ic.setColorFilter(Th.c(0xFFF1F1F1));
        r.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = new TextView(act);
        t.setText(q);
        t.setTextColor(Th.c(0xFFF1F1F1));
        t.setTextSize(15);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(dp(20), 0, dp(8), 0);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (hist) {
            String vid = searchThumb(q);
            if (!vid.isEmpty()) {
                ImageView th = new ImageView(act);
                th.setScaleType(ImageView.ScaleType.CENTER_CROP);
                GradientDrawable tg = new GradientDrawable(); tg.setCornerRadius(dp(6)); tg.setColor(Th.c(0xFF272727));
                th.setBackground(tg);
                th.setClipToOutline(true);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(dp(64), dp(36));
                tl.rightMargin = dp(4);
                r.addView(th, tl);
                loadThumb(th, vid);
            }
        }
        ImageView fill = iconBtn(R.drawable.ic_north_west, v -> { searchBox.setText(q + " "); searchBox.setSelection(searchBox.getText().length()); });
        r.addView(fill, new LinearLayout.LayoutParams(dp(44), dp(44)));
        r.setOnClickListener(v -> doSearch(q));
        if (hist) r.setOnLongClickListener(v -> {
            new android.app.AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(q).setMessage(I18n.t("¿Quitar del historial de búsqueda?"))
                    .setNegativeButton(I18n.t("Cancelar"), null)
                    .setPositiveButton(I18n.t("Quitar"), (dlg, w) -> { removeHistory(q); fillList(searchBox.getText().toString()); })
                    .show();
            return true;
        });
        searchList.addView(r);
    }
}
