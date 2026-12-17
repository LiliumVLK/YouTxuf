package eus.garbi;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * «Iniciar sesión en la tele»: la tele (YouTxuf TV o cualquier YouTube de tele) enseña un QR y un código;
 * aquí se escanea el QR o se escribe el código y se abre la página de Google que lo confirma, con la sesión de esta app.
 */
@SuppressWarnings("deprecation")
final class TvLogin {
    static final int REQ_CAMERA = 7311;
    private static final Pattern CODE = Pattern.compile("([A-Za-z0-9]{3,4})-?([A-Za-z0-9]{3,4})-?([A-Za-z0-9]{3,4})");

    private final MainActivity act;
    private final ViewGroup root;
    private final float d;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private FrameLayout view, page;
    private EditText codeBox;
    private TextView err;
    private WebView web;
    // cámara
    private android.hardware.Camera cam;
    private HandlerThread scanThread;
    private Handler scan;
    private TextureView tex;
    private TextView scanMsg;
    private int pw, ph;
    private volatile boolean scanning;
    private int mode;       // 0 inicio, 1 cámara, 2 Google

    TvLogin(MainActivity a, ViewGroup r) { act = a; root = r; d = a.getResources().getDisplayMetrics().density; }

    private int dp(float v) { return Math.round(v * d); }
    boolean isOpen() { return view != null; }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView button(String s, int bg, int fg) {
        TextView b = text(s, 16, fg, true);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(); g.setColor(bg); g.setCornerRadius(dp(24));
        b.setBackground(g);
        b.setPadding(dp(18), dp(13), dp(18), dp(13));
        b.setClickable(true);
        return b;
    }

    private void ensure() {
        if (view != null) return;
        view = new FrameLayout(act);
        view.setBackgroundColor(Th.c(0xFF0F0F0F));
        view.setClickable(true);
        view.setElevation(dp(130));
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Barra de arriba: cerrar/volver y título. */
    private LinearLayout bar(String title, boolean onDark) {
        LinearLayout b = new LinearLayout(act);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(6), dp(30), dp(12), dp(4));
        ImageView x = new ImageView(act);
        x.setImageResource(mode == 0 ? R.drawable.ic_close : R.drawable.ic_back);
        x.setColorFilter(onDark ? 0xFFFFFFFF : Th.c(0xFFF1F1F1));
        x.setPadding(dp(12), dp(12), dp(12), dp(12));
        x.setOnClickListener(v -> back());
        b.addView(x, new LinearLayout.LayoutParams(dp(48), dp(48)));
        b.addView(text(title, 19, onDark ? 0xFFFFFFFF : Th.c(0xFFF1F1F1), true));
        return b;
    }

    private void setPage(View content) {
        if (page != null) view.removeView(page);
        page = new FrameLayout(act);
        page.addView(content, new FrameLayout.LayoutParams(-1, -1));
        view.addView(page, new FrameLayout.LayoutParams(-1, -1));
    }

    // ------------------------------------------------------------------ inicio

    void show() {
        ensure();
        stopCamera(); dropWeb();
        mode = 0;
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(bar(I18n.t("Iniciar sesión en la tele"), false));
        LinearLayout in = new LinearLayout(act);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setPadding(dp(22), dp(10), dp(22), dp(28));
        in.addView(text(I18n.t("Pon tu cuenta en la tele sin escribir la contraseña con el mando."), 15, Th.c(0xFFAAAAAA), false));
        String[] steps = {I18n.t("En la tele, abre YouTxuf TV (o YouTube) y elige «Iniciar sesión con el teléfono»."), I18n.t("Saldrá un código QR y un código de letras."), I18n.t("Escanea el QR desde aquí, o escribe el código, y confirma en Google.")};
        for (int i = 0; i < steps.length; i++) {
            LinearLayout r = new LinearLayout(act);
            r.setPadding(0, dp(i == 0 ? 20 : 12), 0, 0);
            TextView n = text(String.valueOf(i + 1), 14, 0xFFFFFFFF, true);
            n.setGravity(Gravity.CENTER);
            GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(0xFFFF0033);
            n.setBackground(g);
            r.addView(n, new LinearLayout.LayoutParams(dp(26), dp(26)));
            TextView t = text(steps[i], 15.5f, Th.c(0xFFF1F1F1), false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = dp(12);
            r.addView(t, lp);
            in.addView(r);
        }
        TextView qr = button(I18n.t("Escanear el QR de la tele"), 0xFFFF0033, 0xFFFFFFFF);
        qr.setOnClickListener(v -> startScan());
        LinearLayout.LayoutParams lq = new LinearLayout.LayoutParams(-1, -2); lq.topMargin = dp(26);
        in.addView(qr, lq);
        TextView or = text(I18n.t("o escribe el código de la tele"), 14, Th.c(0xFFAAAAAA), false);
        or.setGravity(Gravity.CENTER);
        or.setPadding(0, dp(22), 0, dp(10));
        in.addView(or);
        codeBox = new EditText(act);
        codeBox.setHint("ABC-DEF-GHIJ");
        codeBox.setHintTextColor(Th.c(0xFF717171));
        codeBox.setTextColor(Th.c(0xFFF1F1F1));
        codeBox.setTextSize(22);
        codeBox.setGravity(Gravity.CENTER);
        codeBox.setTypeface(Typeface.MONOSPACE);
        codeBox.setSingleLine(true);
        codeBox.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        codeBox.setFilters(new InputFilter[]{new InputFilter.AllCaps(), new InputFilter.LengthFilter(14)});
        codeBox.setImeOptions(EditorInfo.IME_ACTION_GO);
        GradientDrawable cb = new GradientDrawable(); cb.setColor(Th.c(0xFF272727)); cb.setCornerRadius(dp(14));
        codeBox.setBackground(cb);
        codeBox.setPadding(dp(14), dp(13), dp(14), dp(13));
        codeBox.setOnEditorActionListener((v, a, e) -> { useTyped(); return true; });
        in.addView(codeBox, new LinearLayout.LayoutParams(-1, -2));
        err = text("", 13.5f, 0xFFFF6B6B, false);
        err.setGravity(Gravity.CENTER);
        err.setPadding(0, dp(8), 0, 0);
        err.setVisibility(View.GONE);
        in.addView(err);
        TextView go = button(I18n.t("Continuar"), Th.c(0xFFF1F1F1), Th.c(0xFF0F0F0F));
        go.setOnClickListener(v -> useTyped());
        LinearLayout.LayoutParams lg = new LinearLayout.LayoutParams(-1, -2); lg.topMargin = dp(12);
        in.addView(go, lg);
        TextView note = text(I18n.t("Se usa la cuenta con la que tienes iniciada la sesión en YouTxuf. Si no la tienes iniciada, Google te la pedirá."), 13, Th.c(0xFF8A8A8A), false);
        note.setPadding(0, dp(18), 0, 0);
        in.addView(note);
        ScrollView sc = new ScrollView(act);
        sc.addView(in);
        col.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        setPage(col);
    }

    private void fail(String m) { if (err != null) { err.setText(m); err.setVisibility(View.VISIBLE); } }

    private void useTyped() {
        String raw = codeBox.getText().toString().replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        if (raw.length() < 8 || raw.length() > 12) { fail(I18n.t("El código de la tele tiene 10 letras, por ejemplo ABC-DEF-GHIJ")); return; }
        String code = raw.length() == 10 ? raw.substring(0, 3) + "-" + raw.substring(3, 6) + "-" + raw.substring(6)
                : raw.length() == 9 ? raw.substring(0, 3) + "-" + raw.substring(3, 6) + "-" + raw.substring(6)
                : raw.length() == 12 ? raw.substring(0, 4) + "-" + raw.substring(4, 8) + "-" + raw.substring(8) : raw;
        hideKeyboard();
        openGoogle("https://www.youtube.com/activate?user_code=" + Uri.encode(code));
    }

    private void hideKeyboard() {
        try { ((InputMethodManager) act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(view.getWindowToken(), 0); } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------ enlaces de activación

    /** ¿Es un enlace de «conectar un dispositivo» de YouTube o Google (el del QR de la tele)? Devuelve la dirección https segura, o null. */
    static String activationUrl(String text) {
        if (text == null) return null;
        String s = text.trim();
        if (!s.startsWith("http://") && !s.startsWith("https://")) return null;
        Uri u;
        try { u = Uri.parse(s); } catch (Exception e) { return null; }
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase(), path = u.getPath() == null ? "" : u.getPath();
        boolean yt = host.equals("youtube.com") || host.endsWith(".youtube.com") || host.equals("yt.be");
        boolean gg = host.equals("google.com") || host.equals("www.google.com") || host.equals("accounts.google.com");
        if (yt && (path.startsWith("/qr/activate") || path.equals("/activate") || path.startsWith("/activate/") || path.startsWith("/tv/activate")))
            return "https://" + host + path + (u.getEncodedQuery() != null ? "?" + u.getEncodedQuery() : "");
        if (gg && (path.equals("/device") || path.startsWith("/o/oauth2/device/usercode")))
            return "https://" + host + path + (u.getEncodedQuery() != null ? "?" + u.getEncodedQuery() : "");
        return null;
    }

    /** Abrir directamente la confirmación (p. ej. el QR escaneado con la cámara del móvil, que llega como enlace). */
    void showUrl(String url) {
        String a = activationUrl(url);
        if (a == null) { show(); return; }
        ensure();
        openGoogle(a);
    }

    // ------------------------------------------------------------------ Google

    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private void openGoogle(String url) {
        stopCamera(); dropWeb();
        mode = 2;
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(bar(I18n.t("Confirma en Google"), false));
        web = new WebView(act);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setSupportMultipleWindows(false);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setGeolocationEnabled(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        ws.setUserAgentString(ws.getUserAgentString().replace("; wv)", ")").replaceAll("Version/\\d+\\.\\d+ ", ""));
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setBackgroundColor(0xFFFFFFFF);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String h = u.getHost() == null ? "" : u.getHost().toLowerCase();
                boolean ok = "https".equals(u.getScheme()) && (h.equals("google.com") || h.endsWith(".google.com") || h.equals("youtube.com") || h.endsWith(".youtube.com") || h.equals("yt.be")
                        || h.matches("(.+\\.)?google\\.[a-z.]{2,6}"));
                return !ok;          // solo las páginas de Google y YouTube de este trámite
            }
        });
        col.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout foot = new LinearLayout(act);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setPadding(dp(18), dp(10), dp(18), dp(18));
        foot.setBackgroundColor(Th.c(0xFF0F0F0F));
        foot.addView(text(I18n.t("Comprueba que el código es el de la tele, pulsa Continuar y elige tu cuenta. La tele entra sola en unos segundos."), 13.5f, Th.c(0xFFAAAAAA), false));
        TextView done = button(I18n.t("Hecho"), Th.c(0xFFF1F1F1), Th.c(0xFF0F0F0F));
        done.setOnClickListener(v -> close());
        LinearLayout.LayoutParams ld = new LinearLayout.LayoutParams(-1, -2); ld.topMargin = dp(10);
        foot.addView(done, ld);
        col.addView(foot);
        setPage(col);
        web.loadUrl(url);
    }

    private void dropWeb() {
        if (web == null) return;
        try { ((ViewGroup) web.getParent()).removeView(web); } catch (Exception ignored) { }
        try { web.stopLoading(); web.destroy(); } catch (Exception ignored) { }
        web = null;
    }

    // ------------------------------------------------------------------ cámara

    private void startScan() {
        hideKeyboard();
        if (act.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            act.requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
            return;
        }
        showScanner();
    }

    void onCameraPermission(boolean granted) {
        if (view == null) return;
        if (granted) showScanner();
        else fail(I18n.t("Sin permiso de cámara no se puede escanear. Escribe el código de la tele."));
    }

    private void showScanner() {
        mode = 1;
        FrameLayout box = new FrameLayout(act);
        box.setBackgroundColor(0xFF000000);
        tex = new TextureView(act);
        box.addView(tex, new FrameLayout.LayoutParams(-1, -1));
        // marco
        View frame = new View(act);
        GradientDrawable fg = new GradientDrawable(); fg.setColor(0x00000000); fg.setStroke(dp(3), 0xFFFFFFFF); fg.setCornerRadius(dp(22));
        frame.setBackground(fg);
        int side = Math.min(act.getResources().getDisplayMetrics().widthPixels, act.getResources().getDisplayMetrics().heightPixels) - dp(90);
        box.addView(frame, new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
        box.addView(bar(I18n.t("Escanear el QR"), true), new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        scanMsg = text(I18n.t("Apunta al código QR que sale en la tele"), 15.5f, 0xFFFFFFFF, true);
        scanMsg.setGravity(Gravity.CENTER);
        scanMsg.setPadding(dp(24), dp(12), dp(24), dp(12));
        scanMsg.setShadowLayer(dp(4), 0, 0, 0xFF000000);
        FrameLayout.LayoutParams lm = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM); lm.bottomMargin = dp(70);
        box.addView(scanMsg, lm);
        setPage(box);
        tex.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { openCamera(s); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { fitPreview(); }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { stopCamera(); return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
        });
        if (tex.isAvailable()) openCamera(tex.getSurfaceTexture());
    }

    private void openCamera(SurfaceTexture st) {
        if (cam != null || mode != 1) return;
        try {
            int id = -1, n = android.hardware.Camera.getNumberOfCameras();
            android.hardware.Camera.CameraInfo ci = new android.hardware.Camera.CameraInfo();
            for (int i = 0; i < n; i++) { android.hardware.Camera.getCameraInfo(i, ci); if (ci.facing == android.hardware.Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; } }
            if (id < 0 && n > 0) { id = 0; android.hardware.Camera.getCameraInfo(0, ci); }
            if (id < 0) throw new RuntimeException("sin cámara");
            cam = android.hardware.Camera.open(id);
            android.hardware.Camera.Parameters p = cam.getParameters();
            android.hardware.Camera.Size best = null;
            for (android.hardware.Camera.Size s : p.getSupportedPreviewSizes()) {       // la más cercana a 1280×720
                if (s.width > 1920) continue;
                if (best == null || Math.abs(s.width * s.height - 1280 * 720) < Math.abs(best.width * best.height - 1280 * 720)) best = s;
            }
            if (best != null) p.setPreviewSize(best.width, best.height);
            List<String> fm = p.getSupportedFocusModes();
            if (fm != null && fm.contains(android.hardware.Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) p.setFocusMode(android.hardware.Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            else if (fm != null && fm.contains(android.hardware.Camera.Parameters.FOCUS_MODE_AUTO)) p.setFocusMode(android.hardware.Camera.Parameters.FOCUS_MODE_AUTO);
            cam.setParameters(p);
            android.hardware.Camera.Size ps = cam.getParameters().getPreviewSize();
            pw = ps.width; ph = ps.height;
            int rot = act.getWindowManager().getDefaultDisplay().getRotation() * 90;
            int deg = ci.facing == android.hardware.Camera.CameraInfo.CAMERA_FACING_FRONT ? (360 - (ci.orientation + rot) % 360) % 360 : (ci.orientation - rot + 360) % 360;
            cam.setDisplayOrientation(deg);
            camDeg = deg;
            cam.setPreviewTexture(st);
            cam.startPreview();
            fitPreview();
            scanThread = new HandlerThread("qr"); scanThread.start();
            scan = new Handler(scanThread.getLooper());
            scanning = true;
            nextFrame();
        } catch (Exception e) {
            stopCamera();
            show();
            fail(I18n.t("No se ha podido abrir la cámara. Escribe el código de la tele."));
        }
    }

    private int camDeg;

    /** La imagen de la cámara, sin deformar: recortada al centro. */
    private void fitPreview() {
        if (tex == null || pw == 0) return;
        float vw = tex.getWidth(), vh = tex.getHeight();
        if (vw <= 0 || vh <= 0) return;
        boolean side = camDeg == 90 || camDeg == 270;
        float bw = side ? ph : pw, bh = side ? pw : ph;
        float sc = Math.max(vw / bw, vh / bh);
        Matrix m = new Matrix();
        m.setScale(bw * sc / vw, bh * sc / vh, vw / 2f, vh / 2f);
        tex.setTransform(m);
    }

    private void nextFrame() {
        final android.hardware.Camera c = cam;
        if (c == null || !scanning) return;
        try {
            c.setOneShotPreviewCallback((data, camera) -> {
                final Handler h = scan;
                if (h == null || !scanning || data == null) return;
                final int w = pw, hgt = ph;
                h.post(() -> {
                    String found = decode(data, w, hgt);
                    ui.post(() -> { if (found != null) onScanned(found); else ui.postDelayed(this::nextFrame, 60); });
                });
            });
        } catch (Exception ignored) { }
    }

    private final QRCodeReader reader = new QRCodeReader();

    private String decode(byte[] data, int w, int h) {
        try {
            if (data.length < w * h) return null;
            Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
            hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
            PlanarYUVLuminanceSource src = new PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false);
            Result r = reader.decode(new BinaryBitmap(new HybridBinarizer(src)), hints);
            return r == null ? null : r.getText();
        } catch (Throwable t) { return null; }
        finally { reader.reset(); }
    }

    private long lastWrong;

    private void onScanned(String text) {
        if (mode != 1) return;
        String a = activationUrl(text);
        if (a == null) {
            // un QR que solo lleva el código, o uno que no es de esto
            Matcher m = CODE.matcher(text == null ? "" : text.trim());
            if (text != null && text.trim().length() <= 16 && m.matches()) a = "https://www.youtube.com/activate?user_code=" + Uri.encode(text.trim().toUpperCase());
        }
        if (a == null) {
            if (scanMsg != null && System.currentTimeMillis() - lastWrong > 1500) { lastWrong = System.currentTimeMillis(); scanMsg.setText(I18n.t("Ese QR no es el de iniciar sesión de la tele")); }
            ui.postDelayed(this::nextFrame, 400);
            return;
        }
        try { view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); } catch (Exception ignored) { }
        openGoogle(a);
    }

    void stopCamera() {
        scanning = false;
        if (cam != null) {
            try { cam.setOneShotPreviewCallback(null); cam.stopPreview(); } catch (Exception ignored) { }
            try { cam.release(); } catch (Exception ignored) { }
            cam = null;
        }
        if (scanThread != null) { scanThread.quitSafely(); scanThread = null; scan = null; }
        pw = 0;
    }

    // ------------------------------------------------------------------ atrás, pausa, cierre

    /** Atrás: de la cámara o de Google se vuelve al inicio del apartado; desde el inicio se cierra. */
    boolean back() {
        if (view == null) return false;
        if (mode == 2 && web != null && web.canGoBack()) { web.goBack(); return true; }
        if (mode != 0) { show(); return true; }
        close();
        return true;
    }

    void onPause() { if (mode == 1) { stopCamera(); show(); } }

    void close() {
        if (view == null) return;
        hideKeyboard();
        stopCamera(); dropWeb();
        root.removeView(view);
        view = null; page = null; codeBox = null; err = null; tex = null; scanMsg = null; mode = 0;
    }
}
