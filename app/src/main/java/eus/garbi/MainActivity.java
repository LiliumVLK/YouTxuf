package eus.garbi;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Shader;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.util.Rational;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.OrientationEventListener;
import android.view.ScaleGestureDetector;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity implements PlaybackService.Ctl, Cast.Host {

    static final String HOME = "https://m.youtube.com/";
    static final String CHROME = "com.android.chrome";
    static final String A_PIP_TOGGLE = "eus.garbi.PIP_TOGGLE", A_PIP_AUDIO = "eus.garbi.PIP_AUDIO";

    static final String[] YT_HIDE = {
            "ytd-ad-slot-renderer", "ytd-in-feed-ad-layout-renderer", "ytd-promoted-sparkles-web-renderer",
            "ytd-display-ad-renderer", "ytd-companion-slot-renderer", "ytd-action-companion-ad-renderer",
            "ytd-banner-promo-renderer", "ytd-statement-banner-renderer", "ytd-promoted-video-renderer",
            "ytd-player-legacy-desktop-watch-ads-renderer", "ytd-merch-shelf-renderer", "#player-ads", "#masthead-ad",
            "ytm-promoted-sparkles-web-renderer", "ytm-promoted-sparkles-text-search-renderer", "ytm-companion-ad-renderer",
            "ytm-promoted-video-renderer", "ad-slot-renderer", "ytm-ad-slot-renderer", "ytm-companion-slot",
            ".ytp-ad-overlay-container", ".ytp-ad-text-overlay", ".ytp-ad-image-overlay", ".ytp-ad-module",
            ".video-ads", "ytm-item-section-renderer:has(ad-slot-renderer)", "ytd-rich-item-renderer:has(ytd-ad-slot-renderer)",
            "ytm-rich-item-renderer:has(ad-slot-renderer)", "ytd-search-pyv-renderer",
            "ytm-mealbar-promo-renderer", ".mealbar-promo-renderer", "ytm-statement-banner-renderer",
            "ytm-paid-content-overlay-renderer", "ytm-brand-video-singleton-renderer", "ytm-brand-video-shelf-renderer",
            "ytm-miniplayer", ".ytm-miniplayer", "ytmusic-mealbar-promo-renderer", "ytmusic-upsell-dialog-renderer",
            // reproductor incrustado: sin rótulos ni pantallas finales (Garbi pone sus controles)
            ".ytp-chrome-top", ".ytp-gradient-top", ".ytp-pause-overlay", ".ytp-watermark", ".ytp-large-play-button",
            ".ytp-ce-element", ".ytp-endscreen-content", ".ytp-show-cards-title", ".ytp-spinner", ".ytp-contextmenu",
            ".ytp-impression-link", ".ytp-youtube-button",
    };

    /** Fondo negro puro en todas las páginas de YouTube. */
    static final String BLACK_CSS =
            // fondo de TODAS las secciones: el gris casi negro de la app (#0f0f0f), no negro puro (Historial, Suscripciones, búsquedas, canales…)
            "html,body{background:#0f0f0f!important}\n"
            + "html,html[dark],html[darker-dark-theme]{--yt-spec-base-background:#0f0f0f!important;--yt-spec-raised-background:#181818!important;"
            + "--yt-spec-menu-background:#1a1a1a!important;--yt-spec-general-background-a:#0f0f0f!important;--yt-spec-general-background-b:#0f0f0f!important;"
            + "--yt-spec-general-background-c:#0f0f0f!important;--yt-spec-brand-background-solid:#0f0f0f!important;--yt-spec-brand-background-primary:#0f0f0f!important;"
            + "--yt-spec-static-overlay-background-solid:#000!important;--yt-spec-additive-background:rgba(255,255,255,.06)!important}\n"
            + "ytm-app,#app,.page-container,ytm-mobile-topbar-renderer,.mobile-topbar-header,#header-bar,ytm-pivot-bar-renderer,.pivot-bar-renderer,"
            + "ytm-feed-filter-chip-bar-renderer,ytm-chip-cloud-renderer,ytm-watch,ytm-single-column-watch-next-results-renderer,"
            + "ytm-browse,ytm-search,ytm-engagement-panel,.engagement-panel-container,ytm-bottom-sheet-renderer,.bottom-sheet-layout{background:#0f0f0f!important;background-color:#0f0f0f!important}\n"
            + "shorts-video,#shorts-video,.video-wrapper,#shorts-container,.shorts-container,#shorts-moveable-container,ytm-reel-watch-sequence-renderer,"
            + "ytm-shorts-player,.reel-player,.player-placeholder-wrapper,.player-placeholder,yt-player-interstitial-renderer,"
            + "body.page-shorts,body.page-shorts #player-container-id,body.page-shorts .html5-video-player{background:#000!important;background-color:#000!important}\n"
            + "body.page-shorts video{background:#000!important}\n"
            // marco propio de la app: la cabecera, la barra de abajo y las pestañas de YouTube se quedan invisibles (con su hueco) bajo las nuestras
            + "html.garbi-nt ytm-mobile-topbar-renderer,html.garbi-nt ytm-mobile-topbar-renderer *,html.garbi-nt header.mobile-topbar-header,"
            + "html.garbi-nt header.mobile-topbar-header *,html.garbi-nt #header-bar,html.garbi-nt #header-bar *,"
            + "html.garbi-nb ytm-pivot-bar-renderer,html.garbi-nb ytm-pivot-bar-renderer *,"
            + "html.garbi-nh ytm-feed-filter-chip-bar-renderer,html.garbi-nh ytm-feed-filter-chip-bar-renderer *"
            + "{visibility:hidden!important;pointer-events:none!important}\n"
            // botones superpuestos de los Shorts (menú ⋮…): sin fondo opaco, solo el icono con sombra
            + "ytm-reel-player-header-renderer,.reel-player-header-renderer,ytm-shorts-player-controls,.reel-player-overlay-actions ytm-menu-renderer,"
            + "ytm-reel-player-overlay-renderer ytm-menu-renderer,shorts-video ytm-menu-renderer,shorts-video ytm-menu-renderer button,"
            + "ytm-reel-player-overlay-renderer ytm-menu-renderer button,.reel-player-overlay-actions ytm-menu-renderer button"
            + "{background:transparent!important;background-color:transparent!important;box-shadow:none!important}\n"
            // barra superior de los Shorts (la del ⋮ arriba a la derecha): transparente, encima del vídeo y sin franja negra
            + "body.page-shorts ytm-mobile-topbar-renderer,body.page-shorts .mobile-topbar-header,body.page-shorts #header-bar,"
            + "body.page-shorts header,body.page-shorts .mobile-topbar-header-content,body.page-shorts ytm-reel-player-header-renderer"
            + "{background:transparent!important;background-color:transparent!important;box-shadow:none!important;border:0!important}\n"
            // recuadro negro detrás del ⋮ de arriba a la derecha: todo lo que hay en esa barra (y sus pseudo-elementos) sin fondo
            + ".reel-player-overlay-top-bar,.reel-player-overlay-top-bar *,.reel-player-overlay-top-bar *::before,.reel-player-overlay-top-bar *::after,"
            + "ytm-reel-player-overlay-renderer .reel-player-overlay-top-bar ytm-bottom-sheet-renderer,"
            + "shorts-video .ytSpecButtonShapeNextHost,shorts-video .ytSpecTouchFeedbackShapeFill,shorts-video .ytSpecTouchFeedbackShapeStroke"
            + "{background:transparent!important;background-color:transparent!important;background-image:none!important;box-shadow:none!important;"
            + "border-color:transparent!important;backdrop-filter:none!important;-webkit-backdrop-filter:none!important}\n"
            // los controles del Short (⋮, me gusta, comentarios, canal…) siempre por encima del vídeo
            + "shorts-video .layer.touch-controls,shorts-video ytm-reel-player-overlay-renderer,shorts-video .reel-player-overlay-top-bar"
            + "{z-index:20!important;visibility:visible!important}\n"
            + "shorts-video .html5-video-player,shorts-video video{z-index:0!important}\n"
            + "shorts-video ytm-menu-renderer button svg,ytm-reel-player-overlay-renderer ytm-menu-renderer button svg{filter:drop-shadow(0 0 2px rgba(0,0,0,.6))}\n";

    /** Buscador minimalista: negro, letra blanca, sin separadores, sin "Quitar". */
    static final String SEARCH_CSS =
            ".ytSuggestionComponentRemoveLink,.ytSuggestionComponentRemoveLinkClearButton,.ytSuggestionComponentInfoIcon,"
            + ".ytSearchboxComponentSuggestionsContainerFooterGradient,.ytSearchboxComponentSuggestionsContainerShowMoreButtonContainerDivider,"
            + ".ytSuggestionComponentEntitySubtitle,.ytSuggestionComponentAskHistorySubtitle{display:none!important}\n"
            + ".ytSearchboxComponentSuggestionsContainer,.yt-searchbox-suggestions-container,.ytSearchboxComponentSuggestionsContainerUnified,"
            + ".ytSearchboxComponentSuggestionsContainerDark,.ytSearchboxComponentSuggestionsHeader{background:#000!important;background-color:#000!important;"
            + "border:0!important;box-shadow:none!important;border-radius:0!important}\n"
            + ".ytSuggestionComponentSuggestion,.ytSuggestionComponentMweb,.ytSuggestionComponentUnifiedSearchboxSuggestion{background:#000!important;"
            + "background-color:#000!important;border:0!important;box-shadow:none!important;min-height:46px!important;height:auto!important;"
            + "padding:0 22px!important;font-size:15px!important;color:#fff!important}\n"
            + ".ytSuggestionComponentSuggestion *,.ytSuggestionComponentText,.ytSuggestionComponentContent{color:#fff!important;"
            + "font-weight:300!important;text-decoration:none!important;letter-spacing:.01em}\n"
            + ".ytSuggestionComponentBold{font-weight:500!important;color:#fff!important}\n"
            + ".ytSuggestionComponentHighlighted,.ytSuggestionComponentSuggestionHover:hover{background:#0d0d0d!important}\n"
            + ".ytSuggestionComponentIcon,.ytSuggestionComponentIconSmall,.ytSuggestionComponentQueryBuilderButton,"
            + ".ytSuggestionComponentLeftContainer svg,.ytSuggestionComponentRightContainer svg{opacity:.3!important;color:#fff!important;fill:#fff!important}\n"
            + ".ytSuggestionComponentQueryBuilderButton{background:transparent!important;border:0!important}\n"
            + ".mobile-topbar-header[data-mode=searching],#header-bar,.mobile-topbar-header-background,ytm-mobile-topbar-renderer,"
            + ".ytSearchboxComponentHost,.ytSearchboxComponentHostDark,.ytSearchboxComponentInputWrapper{background:#000!important;"
            + "background-color:#000!important;box-shadow:none!important;border:0!important}\n"
            + ".ytSearchboxComponentInputBox,.ytSearchboxComponentInputBoxDark,.ytSearchboxComponentInputBoxUnified,"
            + ".ytSearchboxComponentInputContainer{background:#0d0d0d!important;background-color:#0d0d0d!important;border:0!important;"
            + "box-shadow:none!important;border-radius:22px!important}\n"
            + ".ytSearchboxComponentInput,input.ytSearchboxComponentInput,.ytSearchboxComponentInputTextArea{color:#fff!important;"
            + "background:transparent!important;caret-color:#fff!important;font-weight:300!important}\n"
            + ".ytSearchboxComponentInput::placeholder,.ytSearchboxComponentInputTextArea::placeholder{color:#4d4d4d!important}\n"
            + ".ytSearchboxComponentInnerSearchIcon,.ytSearchboxComponentClearButton,.ytSearchboxComponentActionsButton,"
            + ".mobile-topbar-header-voice-search-button,.searchbox-voice-search-wrapper{opacity:.55!important}\n"
            + ".mobile-topbar-header-voice-search-button *,.searchbox-voice-search-wrapper *,.ytSearchboxComponentActionsButton *,"
            + ".ytSearchboxComponentClearButton,.ytSearchboxComponentSearchButton{background:transparent!important;background-color:transparent!important;border:0!important;box-shadow:none!important}\n"
            + ".ytSearchboxComponentSearchButton{opacity:.6!important}\n"
            + "ytm-pivot-bar-renderer,ytm-pivot-bar-renderer.frosted-glass{background:#000!important;border-top:0!important;box-shadow:none!important;"
            + "-webkit-backdrop-filter:none!important;backdrop-filter:none!important}\n";

    /** Página del vídeo y Shorts: sin la cabecera de YouTube (logo y buscador) ni su hueco. */
    static final String WATCH_CSS =
            "ytm-mobile-topbar-renderer,ytm-header,ytm-header-bar,.mobile-topbar-header,.mobile-topbar-header-background{display:none!important}\n"
            + "ytm-app,ytm-app.sticky-player,ytm-app.is-automotive{padding-top:0!important}\n"
            + ".player-container,.player-container.sticky-player{top:0!important}\n"
            + "html.watch-scroll{scroll-padding-top:0!important}\n"
            + "html.watch-scroll.sticky-player{scroll-padding-top:56.25vw!important}\n"
            // barra «Todos / Para ti» de los vídeos relacionados: fija justo bajo el reproductor, sin saltos ni huecos
            + "ytm-related-chip-cloud-renderer,.related-chips-slot-wrapper,ytm-related-chip-cloud-renderer>*{top:var(--garbi-pb,56.25vw)!important}\n"
            + "ytm-related-chip-cloud-renderer ytm-chip-cloud-renderer,ytm-related-chip-cloud-renderer .chip-bar-contents,.related-chips-slot-wrapper{background:#000!important}\n"
            // panel de descripción/comentarios: empieza justo bajo el reproductor de Garbi, con animación
            + "ytm-engagement-panel:not(.is-shorts-style),ytm-engagement-panel.force-fullscreen:not(.is-shorts-style){top:var(--garbi-pb,56.25vw)!important;"
            + "bottom:0!important;height:auto!important;max-height:none!important}\n"
            + "@keyframes garbiPanelIn{0%{transform:translateY(100%)}70%{transform:translateY(-1.2%)}100%{transform:translateY(0)}}\n"
            + "@keyframes garbiPanelOut{from{transform:translateY(0);opacity:1}to{transform:translateY(100%);opacity:.6}}\n"
            + "@keyframes garbiFadeUp{from{opacity:0;transform:translateY(18px)}to{opacity:1;transform:none}}\n"
            + "body[engagement-panel-open] ytm-engagement-panel:not(.is-shorts-style){animation:garbiPanelIn .46s cubic-bezier(.2,.9,.25,1) both;"
            + "border-radius:16px 16px 0 0;overflow:hidden;box-shadow:0 -10px 30px rgba(0,0,0,.6)}\n"
            + "body[engagement-panel-open] ytm-engagement-panel:not(.is-shorts-style) .engagement-panel-content-wrapper,"
            + "body[engagement-panel-open] ytm-engagement-panel:not(.is-shorts-style) .engagement-panel-section-list-header{animation:garbiFadeUp .5s .12s cubic-bezier(.2,0,0,1) both}\n"
            + "ytm-engagement-panel.garbi-closing{animation:garbiPanelOut .26s cubic-bezier(.4,0,1,1) both!important}\n";

    /** Reproductor incrustado: solo la imagen y los subtítulos; ningún botón, título ni logo de YouTube. */
    static final String PLAYER_CSS =
            "html,body{background:#000!important}\n"
            + "html:not(.garbi-reveal) body *{visibility:hidden!important}\n"
            + "html:not(.garbi-reveal) video,html:not(.garbi-reveal) .ytp-caption-window-container,html:not(.garbi-reveal) .ytp-caption-window-container *{visibility:visible!important}\n"
            + "html:not(.garbi-reveal) .html5-video-player>:not(.html5-video-container):not(.ytp-caption-window-container){display:none!important}\n"
            + ".html5-video-player,.html5-video-container{background:#000!important;cursor:default!important}\n"
            // página de vídeo de YouTube usada como motor (vídeos que no se dejan insertar): solo el vídeo, a pantalla completa
            + "html:has(ytm-app) #player-container-id,html:has(ytm-app) .player-container,html:has(ytm-app) #player{position:fixed!important;left:0!important;top:0!important;"
            + "width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;min-height:0!important;padding:0!important;margin:0!important;"
            + "transform:none!important;z-index:2147483000!important}\n"
            + "html:has(ytm-app) #movie_player,html:has(ytm-app) .html5-video-player,html:has(ytm-app) .html5-video-container{position:absolute!important;left:0!important;top:0!important;"
            + "width:100%!important;height:100%!important;max-width:none!important;max-height:none!important;transform:none!important}\n"
            + "html:has(ytm-app) video{position:absolute!important;width:100%!important;height:100%!important;left:0!important;top:0!important;"
            + "max-width:none!important;max-height:none!important;transform:none!important;object-fit:contain!important}\n"
            + "html:has(ytm-app),html:has(ytm-app) body{overflow:hidden!important}\n"
            // lo mismo con la página de ordenador
            + "ytd-app #player-container-outer,ytd-app #player-container-inner,ytd-app #player-container,ytd-app #ytd-player,ytd-app #full-bleed-container,ytd-app #player-full-bleed-container"
            + "{position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;"
            + "min-height:0!important;padding:0!important;margin:0!important;transform:none!important;z-index:2147483000!important}\n"
            + "ytd-app #movie_player,ytd-app .html5-video-container{width:100%!important;height:100%!important}\n"
            + "ytd-app video{width:100%!important;height:100%!important;left:0!important;top:0!important;object-fit:contain!important}\n"
            + "html:has(ytd-app),html:has(ytd-app) body{overflow:hidden!important}\n";

    enum Mode { NONE, EXPANDED, MINI, FULL }
    static final int R_BROWSE = 0, R_WATCH = 1, R_PLAYER = 2, R_COMMENTS = 3;

    // ---- vistas
    private YtWebView web, watch, player, comments;
    private View root, splash, snack, playerBox, playerTouch, ctrl, spinner, miniOverlay, miniCtrl, miniTouch, pill,
            upNext, sheetRoot, dim, loadCover, shortsCover;
    private LinearLayout sheet;
    private ImageButton btnPlay, btnFull, btnCc, miniPlay, pillPlay;
    private TextView snackText, snackBtn, timeText, speedPill, scrubTime, upNextText, pillTitle, skipBtn;
    private View scrubBox, gestInd, shortsDl;
    private ImageButton shortsCast, btnCast;
    private Cast cast;
    private DlSheet dlSheet;

    // ---- enlace con la hoja de descargas
    LinearLayout dlSheetView() { return sheet; }
    void dlShowSheet() { ui.removeCallbacks(hideCtrlR); showSheet(); }
    void dlClose() { closeSettings(); }
    boolean dlSheetOpen() { return sheetRoot.getVisibility() == View.VISIBLE; }
    void dlSnack(String m) { snack(m, null, null, false); }
    private SummaryView summary;
    /** Abrir el vídeo desde el resumen. */
    void summaryOpen(String id) { openWatch(id, 0); }
    private ExtrasSheet extras;
    private ExtrasSheet extras() { if (extras == null) extras = new ExtrasSheet(this); return extras; }
    /** Salto pedido desde «Capítulos» o «Transcripción». */
    void extrasSeek(double t) { if (mode != Mode.NONE) { seekTo(t); showCtrl(true); } }
    /** Por dónde va el vídeo que se está viendo (para «Aquí» al recortar); -1 si no es ese vídeo. */
    double dlCurPos(String vid) { return mode != Mode.NONE && vid != null && vid.equals(curId) ? curTime() : -1; }
    void dlDone(String m) { snack(m, "VER", this::openDownloads, false); }

    // ---- «Descargar grabando» (vídeos que YouTube no deja bajar desde fuera de su página)
    private eus.garbi.dl.Recorder rec;
    private TextView recBadge;

    boolean canRecord(String id) { return (watchEng || deskEng) && mode != Mode.NONE && id != null && id.equals(curId) && rec == null; }

    void startRecDownload() {
        if (!canRecord(curId)) { snack(I18n.t("Abre el vídeo y deja que empiece a verse para poder grabarlo"), null, null, false); return; }
        final String vid = curId;
        final double dur = pD;
        rec = new eus.garbi.dl.Recorder(this, title, new eus.garbi.dl.Recorder.Listener() {
            @Override public void onProgress(int pct) { ui.post(() -> { if (recBadge != null) recBadge.setText(I18n.t("Descargando grabando… ") + pct + I18n.t("%  ·  toca para cancelar")); }); }
            @Override public void onDone(java.io.File out, String error) {
                ui.post(() -> {
                    rec = null;
                    if (recBadge != null) { ((ViewGroup) recBadge.getParent()).removeView(recBadge); recBadge = null; }
                    if (out != null) dlDone(I18n.t("Descargado: ") + out.getName());
                    else if (!I18n.t("Cancelado").equals(error)) snack(I18n.t("No se pudo grabar: ") + error, null, null, false);
                    if (out != null && vid.equals(curId)) player.evaluateJavascript("(function(){var p=document.getElementById('movie_player');try{p.seekTo(0,true);p.pauseVideo();}catch(e){}})()", null);
                });
            }
        });
        recBadge = new TextView(this);
        recBadge.setText(I18n.t("Descargando grabando… 0%  ·  toca para cancelar"));
        recBadge.setTextColor(0xFFFFFFFF);
        recBadge.setTextSize(12);
        recBadge.setPadding((int) dp(12), (int) dp(6), (int) dp(12), (int) dp(6));
        android.graphics.drawable.GradientDrawable bgd = new android.graphics.drawable.GradientDrawable();
        bgd.setColor(0xCCCC0000); bgd.setCornerRadius(dp(14));
        recBadge.setBackground(bgd);
        recBadge.setElevation(dp(8));
        recBadge.setOnClickListener(v -> player.evaluateJavascript("window.__garbiRec&&__garbiRec.stop(false)", null));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        bl.topMargin = (int) dp(8);
        ((ViewGroup) playerBox).addView(recBadge, bl);
        snack(I18n.t("Se reproduce deprisa y en silencio hasta el final para guardarlo"), null, null, false);
        player.evaluateJavascript("window.__garbiRec?__garbiRec.start(" + JSONObject.quote(vid) + "):''", v -> {
            if (v == null || v.equals("null") || v.equals("\"\"")) { /* sin grabador en la página */ }
        });
        recDur = dur;
    }
    private double recDur;
    private DownloadsView downloads;
    private LocalPlayer localPlayer;
    private AppChrome chrome;
    private ImageButton miniPP, miniX;
    private VoiceScreen voiceScreen;

    private void legacyVoice(int rc) {
        Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, App.prefs.getString("voiceLang", "es-ES"))
                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, I18n.t("Escuchando…"));
        try { startActivityForResult(i, rc); } catch (Exception e) { snack(I18n.t("Este móvil no tiene búsqueda por voz"), null, null, false); }
    }
    private LoginScreen login;
    DebugPanel dbg;
    private ShareSheet shareSheet;
    /** Página con una hoja propia abierta («Guardar en…», ⓘ…): atrás la cierra. */
    private WebView pageSheetIn;

    void loadInBrowse(String url) { web.loadUrl(url); }

    // ---- cambio de pestaña con fundido: la página se va, se cambia por debajo y vuelve cuando ya tiene contenido
    private boolean navWaiting;
    private SkeletonView navSkel;
    // si la página tarda (Suscripciones, con mala conexión…), en vez de negro se ve el esqueleto de la lista
    private final Runnable navSkelShow = () -> {
        if (!navWaiting) return;
        if (navSkel == null) {
            navSkel = new SkeletonView(this);
            navSkel.feedTop = 108;
            ((ViewGroup) root).addView(navSkel, 0, new FrameLayout.LayoutParams(-1, -1));
        }
        navSkel.setVisibility(View.VISIBLE);
        navSkel.setAlpha(0f);
        navSkel.animate().alpha(1f).setDuration(160).start();
        navSkel.start();
    };
    private final Runnable navReveal = () -> {
        this.navWaiting = false;
        this.ui.removeCallbacks(this.navSkelShow);
        if (navSkel != null && navSkel.getVisibility() == View.VISIBLE) {
            final SkeletonView k = navSkel;
            this.ui.postDelayed(() -> { if (!this.navWaiting) { k.stop(); k.animate().cancel(); k.setVisibility(View.GONE); } }, 260);
        }
        web.animate().cancel();
        web.animate().alpha(1f).setDuration(240).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    };

    /** Carga a página completa sin que se vea la anterior mientras tanto: la página se esconde y vuelve con un fundido
     *  cuando la nueva ya está (para entrar y salir de la pantalla de inicio de sesión sin que asome nada por detrás). */
    private boolean loginCover;
    void coverLoad(String url) {
        ui.removeCallbacks(navReveal);
        ui.removeCallbacks(navSkelShow);
        web.animate().cancel();
        web.setAlpha(0f);
        navWaiting = true;
        loginCover = true;
        if (chrome != null && !isYouTube(FilterEngine.hostOf(url))) chrome.setEnabled(false);     // en la página de Google no hay barras
        web.loadUrl(url);
        ui.postDelayed(navReveal, 6000);
    }

    private void fadeNav(Runnable nav) {
        ui.removeCallbacks(navReveal);
        ui.removeCallbacks(navSkelShow);
        web.animate().cancel();
        web.animate().alpha(0f).setDuration(110).withEndAction(() -> {
            navWaiting = true;
            nav.run();
            ui.postDelayed(navSkelShow, 280);
            ui.postDelayed(navReveal, 6000);
        }).start();
    }

    /** A Inicio sin recargar (como al tocar un enlace de la página). */
    private void goHome() { fadeNav(this::goHomeNow); }

    private void goHomeNow() {
        web.evaluateJavascript("(function(){try{var a=document.createElement('a');a.href='/';a.style.display='none';"
                + "(document.querySelector('ytm-app')||document.body).appendChild(a);a.click();setTimeout(function(){a.remove()},50);"
                + "setTimeout(function(){if(location.pathname!=='/')location.href='https://m.youtube.com/';},900);}catch(e){location.href='https://m.youtube.com/';}})()", null);
    }

    /** La portada (la del buscador), esté donde esté la app: cierra lo que haya encima y, si no está ya en ella, la carga. */
    void showSearchHome() {
        try {
            if (appSettings != null) appSettings.closeAll();
            if (shorts) closeShorts();
            if (mode == Mode.EXPANDED || mode == Mode.FULL) { if (mode == Mode.FULL) exitFull(); minimize(true); }
            pendingGateId = null;
            anonHome();
        } catch (Exception ignored) { }
    }

    /** Sin sesión, «Inicio» es siempre la portada del buscador. Si ya se está en ella, solo sube arriba; si no, se carga
     *  escondida (sin que se vean los rectángulos grises de carga) y aparece con un fundido cuando ya está lista. */
    void anonHome() {
        if (web.getUrl() == null) { coverLoad(HOME); return; }
        web.evaluateJavascript("(function(){return location.hostname.indexOf('youtube.com')>=0&&location.pathname==='/'&&!location.hash"
                + "&&!!document.querySelector('ytm-search-bar-entry-point-view-model,[class*=\"search-bar-entry-point\"],#garbi-ah')})()", v -> {
            if ("true".equals(v)) return;                     // ya está en la portada del buscador: no se toca nada
            else {
                resetVisitor();
                // también lo que YouTube guarda en la propia página (copias en caché y datos del visitante)
                web.evaluateJavascript("try{navigator.serviceWorker.getRegistrations().then(function(r){r.forEach(function(x){x.unregister()})});caches.keys().then(function(k){k.forEach(function(n){caches.delete(n)})});}catch(e){}", null);
                try { android.webkit.WebStorage ws = android.webkit.WebStorage.getInstance(); ws.deleteOrigin("https://m.youtube.com"); ws.deleteOrigin("https://www.youtube.com"); } catch (Exception ignored) { }
                ui.postDelayed(() -> coverLoad(HOME), 120);
            }
        });
    }

    /** Olvida el «visitante» anónimo de YouTube (lo que usa para recomendar vídeos sin cuenta): así la portada vuelve a ser la del buscador. */
    private void resetVisitor() {
        try {
            CookieManager cm = CookieManager.getInstance();
            for (String n : new String[]{"VISITOR_INFO1_LIVE", "VISITOR_PRIVACY_METADATA", "YSC", "GPS", "__Secure-ROLLOUT_TOKEN", "__Secure-YEC"})
                for (String u : new String[]{"https://www.youtube.com", "https://m.youtube.com"}) {
                    cm.setCookie(u, n + "=; Domain=.youtube.com; Path=/; Max-Age=0; Secure");
                    cm.setCookie(u, n + "=; Path=/; Max-Age=0; Secure");
                }
            cm.flush();
        } catch (Exception ignored) { }
    }

    /** Pantalla de inicio de sesión con Google (desde Ajustes). */
    void openLogin() { if (appSettings != null) appSettings.closeAll(); login.show(null); }

    // ------------------------------------------------------------------ Modo Restringido (cookie PREF de YouTube, f2=8000000)
    private static String prefCookie() {
        String c = CookieManager.getInstance().getCookie("https://www.youtube.com");
        if (c == null) return "";
        for (String part : c.split(";\\s*")) if (part.startsWith("PREF=")) return part.substring(5);
        return "";
    }

    boolean restrictedOn() { return prefCookie().matches("(^|.*&)f2=8000000(&.*|$)"); }

    /** Aviso de Google «Antes de ir a YouTube» (privacidad y términos): se deja aceptado para que no vuelva a salir. */
    private void acceptConsent() {
        try {
            CookieManager cm = CookieManager.getInstance();
            String have = cm.getCookie("https://m.youtube.com");
            if (have != null && have.contains("SOCS=CAI")) return;
            String socs = "SOCS=CAISNQgDEitib3FfaWRlbnRpdHlmcm9udGVuZHVpc2VydmVyXzIwMjMwODI5LjA3X3AxGgJlcyACGgYIgJnPpwY";
            for (String dom : new String[]{".youtube.com", ".google.com"}) {
                String u = "https://www" + dom;
                cm.setCookie(u, socs + "; Domain=" + dom + "; Path=/; Max-Age=34128000; Secure; SameSite=Lax");
                cm.setCookie(u, "CONSENT=YES+cb; Domain=" + dom + "; Path=/; Max-Age=34128000; Secure");
            }
            cm.flush();
        } catch (Exception ignored) { }
    }

    /** Idioma de YouTube (cookie PREF, hl=…): el mismo que el de la app. */
    void setYtLang(String hl) {
        try {
            java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
            for (String kv : prefCookie().split("&")) { int i = kv.indexOf('='); if (i > 0) m.put(kv.substring(0, i), kv.substring(i + 1)); }
            if (hl.equals(m.get("hl"))) return;
            m.put("hl", hl);
            StringBuilder sb = new StringBuilder();
            for (java.util.Map.Entry<String, String> e : m.entrySet()) { if (sb.length() > 0) sb.append('&'); sb.append(e.getKey()).append('=').append(e.getValue()); }
            String v = "PREF=" + sb + "; Domain=.youtube.com; Path=/; Max-Age=63072000; Secure";
            CookieManager cm = CookieManager.getInstance();
            cm.setCookie("https://www.youtube.com", v);
            cm.setCookie("https://m.youtube.com", v);
            cm.flush();
        } catch (Exception ignored) { }
    }

    /** Cambia el idioma de la app (y de YouTube) y reinicia para que todo se pinte en él. */
    void setAppLang(String code) {
        if (code == null || code.equals(I18n.lang())) return;
        App.prefs.edit().putString("appLang", code).commit();
        setYtLang("zh".equals(code) ? "zh-CN" : code);
        appSnack(I18n.t("La app se reiniciará para aplicar el idioma"));
        ui.postDelayed(this::restartApp, 900);
    }

    void setRestricted(boolean on) {
        java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
        for (String kv : prefCookie().split("&")) {
            int i = kv.indexOf('=');
            if (i > 0) m.put(kv.substring(0, i), kv.substring(i + 1));
        }
        if (on) m.put("f2", "8000000"); else m.remove("f2");
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : m.entrySet()) { if (sb.length() > 0) sb.append('&'); sb.append(e.getKey()).append('=').append(e.getValue()); }
        String v = "PREF=" + sb + "; Domain=.youtube.com; Path=/; Max-Age=63072000; Secure";
        CookieManager cm = CookieManager.getInstance();
        cm.setCookie("https://www.youtube.com", v);
        cm.setCookie("https://m.youtube.com", v);
        cm.flush();
        App.prefs.edit().putBoolean("restricted", on).apply();
        web.reload();
        appSnack(on ? I18n.t("Modo Restringido activado") : I18n.t("Modo Restringido desactivado"));
    }

    // ------------------------------------------------------------------ red: datos móviles o Wi-Fi
    boolean onMeteredNetwork() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            return cm != null && cm.isActiveNetworkMetered();
        } catch (Exception e) { return false; }
    }

    /** Calidad que se pide: la elegida, o 480p como mucho con el ahorro de datos y datos móviles. */
    String prefQuality() {
        if (!App.prefs.contains("qMaxInit")) {      // una vez: quien tenía «Automática» pasa a «Máxima posible»
            android.content.SharedPreferences.Editor ed = App.prefs.edit().putBoolean("qMaxInit", true);
            if ("auto".equals(App.prefs.getString("quality", "auto")) && "auto".equals(App.prefs.getString("qWifi", "auto")) && "auto".equals(App.prefs.getString("qMobile", "auto"))) ed.putString("quality", "max");
            ed.apply();
        }
        String q = App.prefs.getString("quality", "auto");
        boolean metered = onMeteredNetwork();
        if ("auto".equals(q)) {
            String m = App.prefs.getString(metered ? "qMobile" : "qWifi", "auto");
            if ("high".equals(m)) q = "hd1080";
            else if ("saver".equals(m)) q = "large";
        }
        if (App.prefs.getBoolean("dataSaver", false) && metered) {
            int h = qHeight(q);
            if (h <= 0 || h > 480) return "large";
        }
        return q;
    }

    boolean feedPlayOn() {
        String f = App.prefs.getString("feedPlay", "on");
        return "on".equals(f) || ("wifi".equals(f) && !onMeteredNetwork());
    }

    // ------------------------------------------------------------------ Gestión del tiempo: descanso y hora de dormir
    private long useTickAt;
    private long pausedAt;
    private final Runnable useTick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.uptimeMillis();
            long dt = useTickAt == 0 ? 0 : Math.min(120000, now - useTickAt);
            useTickAt = now;
            String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(new java.util.Date());
            long today = day.equals(App.prefs.getString("todayDay", "")) ? App.prefs.getLong("todayMs", 0) : 0;
            long use = App.prefs.getLong("useMs", 0) + dt;
            App.prefs.edit().putString("todayDay", day).putLong("todayMs", today + dt).putLong("useMs", use).apply();
            try {
                JSONObject days = new JSONObject(App.prefs.getString("useDays", "{}"));
                days.put(day, days.optLong(day, 0) + dt);
                if (days.length() > 21) {
                    java.util.List<String> ks = new ArrayList<>();
                    for (java.util.Iterator<String> it = days.keys(); it.hasNext(); ) ks.add(it.next());
                    java.util.Collections.sort(ks);
                    for (int i = 0; i < ks.size() - 21; i++) days.remove(ks.get(i));
                }
                App.prefs.edit().putString("useDays", days.toString()).apply();
            } catch (Exception ignored) { }
            if (shorts) {
                long sh = (day.equals(App.prefs.getString("shortsDay", "")) ? App.prefs.getLong("shortsMs", 0) : 0) + dt;
                App.prefs.edit().putString("shortsDay", day).putLong("shortsMs", sh).apply();
                int lim = App.prefs.getInt("shortsLimit", 0);
                if (lim > 0 && sh >= lim * 60000L) {
                    closeShorts();
                    timeReminder(I18n.t("Has llegado a tu límite diario del feed de Shorts"), I18n.t("Hoy ya has visto Shorts durante ") + lim + I18n.t(" minutos. Puedes cambiar el límite en Configuración › Gestión del tiempo."));
                }
            }
            int br = App.prefs.getInt("breakMin", 0);
            if (br > 0 && use >= br * 60000L) {
                App.prefs.edit().putLong("useMs", 0).apply();
                timeReminder(I18n.t("Es hora de tomarse un descanso"), I18n.t("Llevas ") + br + I18n.t(" minutos seguidos. Puedes cambiar este recordatorio en Configuración › Gestión del tiempo."));
            }
            String bed = App.prefs.getString("bedtime", "");
            if (!bed.isEmpty() && !day.equals(App.prefs.getString("bedShown", ""))) {
                java.util.Calendar c = java.util.Calendar.getInstance();
                int nowMin = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
                int bedMin = Integer.parseInt(bed.substring(0, 2)) * 60 + Integer.parseInt(bed.substring(3));
                int diff = ((nowMin - bedMin) + 1440) % 1440;
                if (diff < 180) {
                    App.prefs.edit().putString("bedShown", day).apply();
                    timeReminder(I18n.t("Es hora de dormir"), I18n.t("Son las ") + String.format(java.util.Locale.ROOT, "%02d:%02d", nowMin / 60, nowMin % 60) + I18n.t(". Mañana lo verás con más ganas."));
                }
            }
            ui.postDelayed(this, 30000);
        }
    };

    private void timeReminder(String title, String msg) {
        if (isFinishing()) return;
        try { ctlTarget().evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null); } catch (Exception ignored) { }
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title).setMessage(msg)
                .setNegativeButton(I18n.t("Configuración"), (d, w) -> { openAppSettings(); })
                .setPositiveButton(I18n.t("Descartar"), null)
                .show();
    }
    private boolean npShown;

    /** El marco propio va con la página de navegación (no con YouTube Music) */
    private long anonHomeAt;
    private void syncChrome() {
        if (chrome == null) return;
        chrome.setEnabled(!musicPage);
        String cu = web.getUrl();
        String ch = cu == null ? "" : FilterEngine.hostOf(cu);
        if (!ch.isEmpty() && !isYouTube(ch)) { chrome.setEnabled(false); return; }
        if (npShown) return;
        // sin sesión no existe la página «Tú» (la de YouTube): se vuelve a Inicio
        if (mainPath != null && (mainPath.startsWith("/feed/you") || mainPath.startsWith("/feed/library")) && !LoginScreen.loggedIn()
                && SystemClock.uptimeMillis() - anonHomeAt > 4000) {
            anonHomeAt = SystemClock.uptimeMillis();
            web.loadUrl(HOME);
            return;
        }
        if (cu != null) chrome.setUrl(cu);
        chrome.update(mainPath, web.getTitle());
    }

    // ---- cargas más bonitas: miniatura en vez de negro, y esqueleto de la página del vídeo
    private ImageView loadThumb, shortsThumb;
    private SkeletonView watchSkel;
    private final Runnable skelTimeout = () -> hideWatchSkel();
    private final Runnable skelLate = () -> hideWatchSkel();
    private boolean skelTitleSeen;

    /** Imagen a pantalla completa debajo de la ruedecilla de una tapa de carga (con un velo oscuro). */
    private ImageView coverThumb(FrameLayout cover, int scrim) {
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.addView(iv, 0, new FrameLayout.LayoutParams(-1, -1));
        View sc = new View(this);
        sc.setBackgroundColor(scrim);
        cover.addView(sc, 1, new FrameLayout.LayoutParams(-1, -1));
        return iv;
    }

    /** Miniatura de YouTube en una imagen (la primera calidad que exista), con un fundido suave. */
    private void loadThumbInto(ImageView iv, String id, String... qs) {
        iv.setTag(id);
        iv.setImageDrawable(null);
        iv.setAlpha(0f);
        if (id == null || !id.matches("[A-Za-z0-9_-]{11}")) return;
        bg.execute(() -> {
            for (String q : qs) {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://i.ytimg.com/vi/" + id + "/" + q + ".jpg").openConnection();
                    c.setConnectTimeout(6000); c.setReadTimeout(6000);
                    if (c.getResponseCode() != 200) continue;
                    Bitmap b;
                    try (InputStream in = c.getInputStream()) { b = android.graphics.BitmapFactory.decodeStream(in); }
                    if (b == null || b.getWidth() <= 130) continue;   // «no existe» = imagen gris pequeña
                    if (q.startsWith("hq") && b.getHeight() * 4 == b.getWidth() * 3) {
                        // las de 4:3 traen franjas negras arriba y abajo: fuera
                        int ch = b.getWidth() * 9 / 16;
                        b = Bitmap.createBitmap(b, 0, (b.getHeight() - ch) / 2, b.getWidth(), ch);
                    }
                    final Bitmap fb = b;
                    ui.post(() -> { if (id.equals(iv.getTag())) { iv.setImageBitmap(fb); iv.animate().alpha(1f).setDuration(220).start(); } });
                    return;
                } catch (Exception ignored) { }
            }
        });
    }

    private void showWatchSkel() {
        if (watchSkel == null) {
            watchSkel = new SkeletonView(this);
            watchSkel.setElevation(dp(2.5f));
            watchSkel.setClickable(false);
            ((ViewGroup) root).addView(watchSkel, new FrameLayout.LayoutParams(-1, -1));
            // sigue al reproductor: empieza justo debajo de él
            root.getViewTreeObserver().addOnPreDrawListener(() -> {
                if (watchSkel.getVisibility() == View.VISIBLE) {
                    if (mode != Mode.EXPANDED || inPip) hideWatchSkel();
                    else watchSkel.setTranslationY(playerBox.getY() + playerBox.getHeight());
                }
                return true;
            });
        }
        watchSkel.animate().cancel();
        skelHiding = false;
        watchSkel.setAlpha(1f);
        watchSkel.setVisibility(View.VISIBLE);
        watchSkel.start();
        skelTitleSeen = false;
        ui.removeCallbacks(skelLate);
        ui.removeCallbacks(skelTimeout);
        ui.postDelayed(skelTimeout, 6000);
    }

    private boolean skelHiding;
    private void hideWatchSkel() {
        ui.removeCallbacks(skelTimeout);
        if (watchSkel == null || watchSkel.getVisibility() != View.VISIBLE) return;
        // Fuera de la página del vídeo (ventanita, cerrado…) se quita de golpe. Antes se desvanecía, pero esta función se
        // llama en cada fotograma mientras el gris sigue a la vista y cada llamada reiniciaba el desvanecido: no terminaba
        // nunca y el gris se quedaba «congelado» en la parte de abajo.
        if (mode != Mode.EXPANDED || inPip) {
            watchSkel.animate().cancel();
            watchSkel.setVisibility(View.GONE); watchSkel.setAlpha(1f); watchSkel.stop();
            skelHiding = false;
            return;
        }
        if (skelHiding) return;                 // ya se está yendo: no se reinicia
        skelHiding = true;
        watchSkel.animate().cancel();
        watchSkel.animate().alpha(0f).setDuration(220).withEndAction(() -> { watchSkel.setVisibility(View.GONE); watchSkel.stop(); skelHiding = false; }).start();
    }
    private AppSettings appSettings;

    void openAppSettings() { if (appSettings == null) appSettings = new AppSettings(this, (ViewGroup) root); appSettings.open(); }
    void setAutoplay(boolean on) { autoplayNext = on; App.prefs.edit().putBoolean("autoplay", on).apply(); }
    boolean autoplayOn() { return autoplayNext; }
    void appSnack(String m) { snack(m, null, null, false); }

    /* PRUEBA TEMPORAL (textos de YouTube en cada idioma): botón flotante. Cada toque añade a un registro lo que se ve
       (rótulos de botones, menús y huecos de texto) y copia el registro entero. Mantener pulsado: vaciarlo. */
    private android.widget.TextView langBtn;
    private final StringBuilder langLog = new StringBuilder();
    private final java.util.HashSet<String> langSeen = new java.util.HashSet<>();
    private int langShots;
    void langProbeButton() {
        if (langBtn != null) { langBtn.bringToFront(); return; }
        langBtn = new android.widget.TextView(this);
        langBtn.setText("PRUEBA 0");
        langBtn.setTextColor(0xFFFFFFFF); langBtn.setTextSize(12); langBtn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        int pd = (int) (9 * getResources().getDisplayMetrics().density);
        langBtn.setPadding(pd, pd, pd, pd);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xE61565C0); bg.setCornerRadius(pd * 2);
        langBtn.setBackground(bg); langBtn.setElevation(300f);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        lp.leftMargin = pd / 2;
        addContentView(langBtn, lp);
        langBtn.setOnClickListener(v -> langProbe());
        langBtn.setOnLongClickListener(v -> { langLog.setLength(0); langSeen.clear(); langShots = 0; langBtn.setText("PRUEBA 0"); appSnack("Registro vaciado"); return true; });
    }
    void langProbe() {
        String js;
        try (java.io.InputStream in = getAssets().open("lang_probe.js")) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            js = bo.toString("UTF-8");
        } catch (Exception e) { appSnack("No se ha podido leer la prueba"); return; }
        final Object[][] vs = {{"VÍDEO/SHORT", watch}, {"COMENTARIOS", comments}, {"NAVEGACIÓN", web}};
        final int shot = ++langShots;
        if (langLog.length() == 0) langLog.append("PRUEBA DE IDIOMA · app ").append(I18n.lang()).append(" · YouTube ").append(I18n.hl()).append("\n");
        final int[] left = {vs.length};
        for (Object[] o : vs) {
            final String name = (String) o[0]; final YtWebView w = (YtWebView) o[1];
            Runnable done = () -> { if (--left[0] == 0) {
                if (langLog.length() > 180000) langLog.setLength(180000);
                try { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Prueba de idioma", langLog.toString())); } catch (Exception ignored) { }
                langBtn.setText("PRUEBA " + shot);
                appSnack("Captura " + shot + " añadida y copiada");
            } };
            if (w == null || !w.isShown()) { done.run(); continue; }
            try {
                w.evaluateJavascript(js, v -> {
                    String r = v;
                    try { r = new org.json.JSONTokener(v).nextValue().toString(); } catch (Exception ignored) { }
                    StringBuilder nw = new StringBuilder();          // solo las líneas que no han salido ya en capturas anteriores
                    for (String ln : r.split("\n")) { if (ln.startsWith("url ") || langSeen.add(ln)) nw.append(ln).append('\n'); }
                    langLog.append("\n######## CAPTURA ").append(shot).append(" · ").append(name).append(" ########\n").append(nw);
                    done.run();
                });
            } catch (Exception e) { done.run(); }
        }
    }

    private final Map<String, String> dislikeCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Set<String> dislikePending = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    /** 6300 → «6,3 K», como lo escribe YouTube. */
    static String fmtCount(long n) {
        if (n < 1000) return String.valueOf(n);
        java.text.DecimalFormat one = new java.text.DecimalFormat("0.#", java.text.DecimalFormatSymbols.getInstance(new Locale("es", "ES")));
        if (n < 10_000) return one.format(Math.floor(n / 100.0) / 10.0) + " K";
        if (n < 1_000_000) return (n / 1000) + " K";
        if (n < 10_000_000) return one.format(Math.floor(n / 100_000.0) / 10.0) + " M";
        return (n / 1_000_000) + " M";
    }

    /** Lo descargado se ve en el reproductor de la app (sin internet). */
    void openLocal(java.io.File f) { openLocalList(java.util.Collections.singletonList(f), 0, false); }

    /** Lo descargado, seguido: empieza por «start» y continúa con el resto de la lista (en orden o barajada). */
    void openLocalList(java.util.List<java.io.File> list, int start, boolean shuffle) {
        if (localPlayer == null) localPlayer = new LocalPlayer(this, (ViewGroup) root, new LocalPlayer.Host() {
            @Override public void localSnack(String msg, String action, Runnable onAction) { snack(msg, action, onAction, false); }
            @Override public void localOpening() { if (mode != Mode.NONE) closePlayer(); if (shorts) closeShorts(); }
            @Override public void localState() { ui.post(MainActivity.this::onPlaybackChanged); }
        });
        localPlayer.open(list, start, shuffle);
    }

    private boolean localOn() { return localPlayer != null && localPlayer.isOpen(); }

    void openDownloads() { if (downloads == null) downloads = new DownloadsView(this, (ViewGroup) root); downloads.open(); }
    private ImageView scrubThumb, gestIcon;
    private android.widget.ProgressBar gestBar;

    // ---- funciones heredadas del reproductor de Cinubo
    static final class Seg { double s, e; String cat; boolean done; }
    private final List<Seg> segs = new ArrayList<>();
    private Seg skipShown;
    private double resumeAt = -1;
    private boolean pLive;
    private boolean resumeChecked;
    private long lastSave;
    private String sbSpec = "";
    private final android.util.LruCache<String, Bitmap> sheetCache = new android.util.LruCache<>(10);
    private final java.util.concurrent.ExecutorService bg = java.util.concurrent.Executors.newFixedThreadPool(2);
    private String thumbWant = "";
    private YtSeekBar seek;
    private TextView liveBtn;
    private int liveHeadPrev = -1, liveHeadCnt = 0;
    private boolean liveBehind = false, liveShownBehind = true, pLiveDvr = true;

    private void noDvrMsg() { snack(I18n.t("Este directo no permite retroceder ni avanzar"), null, null, false); }
    private SeekRipple ripple;
    private FrameLayout fullscreen;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private ValueCallback<Uri[]> fileCallback;

    // ---- estado general
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile String expectedUrl;
    private volatile long expectedAt;
    private String injectJs, ytCss, playerHtml, playerCtlJs;
    private boolean errHandled, coverPending;
    private boolean splashGone, started, inPip, pipAudio, docStart;
    private long splashStart;
    private final List<Animator> splashAnims = new ArrayList<>();
    private final Runnable hideSnack = this::hideSnackNow;

    // ---- estado del reproductor
    private Mode mode = Mode.NONE;
    private String curId = "", nextId = "", title = "", author = "";
    private double pT, pD, pLf, pRate = 1;
    private boolean pPlaying, ccOn, audioOnly, playerReady, longPressing, upNextCancelled, endedHandled;
    private int pSt = -1;
    private long pAt;
    private boolean autoplayNext = true;

    // ---- páginas: navegación (siempre quieta) y página del vídeo (capa aparte)
    private volatile String mainPath = "";          // ruta de la página de navegación
    private volatile String watchPath = "";
    private String watchId = "";                    // vídeo cargado en la página del vídeo
    private boolean watchShown;                     // la capa de la página del vídeo está a la vista
    private volatile boolean fallback;              // vídeo no incrustable: se ve con el reproductor de su página
    private volatile boolean musicPage;             // YouTube Music: usa su propio reproductor (con carátula)
    private String fallbackId = "";
    private boolean mainPlaying, watchPlaying;      // reproducción en YouTube Music / en el modo de reserva
    private String mainTitle = "", watchTitle = "";
    private ValueAnimator enterAnim;
    private volatile boolean shorts;                // la capa muestra Shorts (con su propio reproductor)
    private boolean shortsPlaying;
    private String shortsTitle = "", shortsPath = "";
    private final Runnable shortsCoverTimeout = this::hideShortsCover;

    // ---- geometría
    private int W, H;
    private float y0, frac, miniW, radius;
    private int cornerX = 1, cornerY = 1;
    private float dragMx = Float.NaN, dragMy;
    private ValueAnimator fracAnim;
    private OrientationEventListener orientListener;
    private boolean lockedPortraitAfterFull;

    private final Runnable hideCtrlR = () -> showCtrl(false);
    private final Runnable hideMiniCtrlR = () -> fade(miniCtrl, false);
    private final Runnable tick = new Runnable() {
        @Override public void run() { updateTime(); ui.postDelayed(this, 100); }
    };

    private final BroadcastReceiver pipReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (A_PIP_TOGGLE.equals(i.getAction())) toggle();
            else if (A_PIP_AUDIO.equals(i.getAction())) {
                pipAudio = true;
                if (mode != Mode.NONE) audioOnly = true;
                moveTaskToBack(true);
            }
        }
    };

    // ======================================================================== arranque

    @SuppressLint({"SetJavaScriptEnabled", "UnspecifiedRegisterReceiverFlag"})
    @Override
    protected void onCreate(Bundle state) {
        if (Th.light) setTheme(R.style.Theme_Garbi_Light);      // tema claro: también las páginas de YouTube pasan a su versión clara
        super.onCreate(state);
        setContentView(R.layout.main);
        I18n.apply(findViewById(android.R.id.content));
        root = findViewById(R.id.root);
        web = findViewById(R.id.web);
        watch = findViewById(R.id.watch);
        comments = findViewById(R.id.comments);
        player = findViewById(R.id.player);
        splash = findViewById(R.id.splash);
        if (Th.light) splash.setBackgroundColor(0xFFFFFFFF);      // la entrada, sobre claro
        snack = findViewById(R.id.snack);
        snackText = findViewById(R.id.snackText);
        snackBtn = findViewById(R.id.snackBtn);
        fullscreen = findViewById(R.id.fullscreen);
        playerBox = findViewById(R.id.playerBox);
        playerTouch = findViewById(R.id.playerTouch);
        ctrl = findViewById(R.id.ctrl);
        spinner = findViewById(R.id.spinner);
        loadCover = findViewById(R.id.loadCover);
        shortsCover = findViewById(R.id.shortsCover);
        loadThumb = coverThumb((FrameLayout) loadCover, 0x59000000);
        login = new LoginScreen(this, (ViewGroup) root);
        web.setBackgroundColor(Th.c(0xFF0F0F0F));      // el hueco bajo las páginas, del color del fondo de la app
        root.setBackgroundColor(Th.c(0xFF0F0F0F));
        dbg = new DebugPanel(this, (FrameLayout) root);
        startHangWatch();
        ui.postDelayed(stateGuard, 3000);
        acceptConsent();
        setYtLang(I18n.hl());
        // versión nueva publicada: se mira una vez al día y, la primera vez que aparece cada versión, se dice una sola vez
        ui.postDelayed(() -> Updater.check(false, () -> runOnUiThread(() -> {
            if (!Updater.available() || Updater.latest().equals(App.prefs.getString("updTold", ""))) return;
            App.prefs.edit().putString("updTold", Updater.latest()).apply();
            appSnack(I18n.t("Hay una versión nueva: ") + Updater.latest() + " · " + I18n.t("Configuración › Actualizaciones"));
        })), 9000);
        new Thread(() -> { try { eus.garbi.dl.DownloadService.root(); } catch (Exception ignored) { } }).start();   // carpeta antigua → «YouTxuf»
        shareSheet = new ShareSheet(this, (ViewGroup) root);
        chromeHost = new AppChrome.Host() {
            @Override public void loadBrowse(String url) {
                fadeNav(() -> loadBrowseNow(url));
            }
            void loadBrowseNow(String url) {
                // dentro de YouTube se navega sin recargar (como al tocar un enlace); si no, carga normal
                web.evaluateJavascript("(function(u){try{var a=document.createElement('a');a.href=u;a.style.display='none';"
                        + "(document.querySelector('ytm-app')||document.body).appendChild(a);a.click();setTimeout(function(){a.remove()},50);"
                        + "setTimeout(function(){if(location.href.split('#')[0]!==a.href)location.href=u;},900);}catch(e){location.href=u;}})(" + JSONObject.quote(url) + ")", null);
            }
            @Override public void loadFull(String url) { DebugPanel.log("search " + url); web.loadUrl(url); }
            @Override public void openLink(String url) { DebugPanel.log("enlace escrito " + url); handleIntent(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
            @Override public void browseJs(String js) { web.evaluateJavascript(js, null); }
            @Override public void openShortsFeed() {
                web.evaluateJavascript("(function(){var a=document.querySelector('a[href^=\"/shorts/\"]');return a?a.getAttribute('href'):''})()", v -> {
                    String h = unquote(v);
                    if (h.startsWith("/shorts/")) openShorts(h.substring(8).replaceAll("[/?#].*$", ""));
                    else openShorts("");
                });
            }
            @Override public void openNotifications() { web.evaluateJavascript("window.__garbiNotifs&&__garbiNotifs()", null); }
            @Override public void openAppSettings() { MainActivity.this.openAppSettings(); }
            @Override public void goBack() { onBackPressed(); }
            @Override public void shareUrl(String url, String t) {
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url).putExtra(Intent.EXTRA_SUBJECT, t);
                try { startActivity(Intent.createChooser(i, I18n.t("Compartir"))); } catch (Exception ignored) { }
            }
            @Override public void openOfficial(String what) {
                Intent i = getPackageManager().getLaunchIntentForPackage("com.google.android.youtube");
                if (i != null && officialYoutubeActive()) { try { startActivity(i); return; } catch (Exception ignored) { } }
                openInChrome("upload".equals(what) || "live".equals(what) ? "https://studio.youtube.com" : "https://www.youtube.com");
            }
            @Override public void toast(String m) { snack(m, null, null, false); }
            @Override public void startVoice(int rc) {
                if (VoiceScreen.available(MainActivity.this)) {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        voiceScreen.show(q -> chrome.onVoiceResult(q));
                        return;
                    }
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7304);
                    return;
                }
                legacyVoice(rc);
            }
        };
        chrome = new AppChrome(this, (ViewGroup) root, chromeHost);
        voiceScreen = new VoiceScreen(this, (ViewGroup) root);
        shortsThumb = coverThumb((FrameLayout) shortsCover, 0x33000000);
        btnPlay = findViewById(R.id.btnPlay);
        btnFull = findViewById(R.id.btnFull);
        btnCc = findViewById(R.id.btnCc);
        timeText = findViewById(R.id.timeText);
        liveBtn = findViewById(R.id.liveBtn);
        liveBtn.setOnClickListener(v -> goLive());
        speedPill = findViewById(R.id.speedPill);
        scrubTime = findViewById(R.id.scrubTime);
        dlSheet = new DlSheet(this);
        findViewById(R.id.btnDl).setOnClickListener(v -> { engineMaxQuality(); dlSheet.open(curId, title); });
        cast = new Cast(this, (ViewGroup) root, this);
        btnCast = findViewById(R.id.btnCast);
        btnCast.setOnClickListener(v -> cast.open(curId, title, author, curTime()));
        shortsCast = findViewById(R.id.shortsCast);
        shortsCast.setOnClickListener(v -> {
            String sp = shortsPath.startsWith("/shorts/") ? shortsPath : watchPath;
            String sid = sp.startsWith("/shorts/") ? sp.substring(8).replaceAll("[/?#].*$", "") : "";
            cast.open(sid, shortsTitle, "", 0);
        });
        castStateChanged();
        shortsDl = findViewById(R.id.shortsDl);
        shortsDl.setOnClickListener(v -> {
            String sp = shortsPath.startsWith("/shorts/") ? shortsPath : watchPath;
            String sid = sp.startsWith("/shorts/") ? sp.substring(8).replaceAll("[/?#].*$", "") : "";
            dlSheet.open(sid, shortsTitle);
        });
        scrubBox = findViewById(R.id.scrubBox);
        scrubThumb = findViewById(R.id.scrubThumb);
        skipBtn = findViewById(R.id.skipBtn);
        gestInd = findViewById(R.id.gestInd);
        gestIcon = findViewById(R.id.gestIcon);
        gestBar = findViewById(R.id.gestBar);
        skipBtn.setOnClickListener(v -> { if (skipShown != null) { skipShown.done = true; seekTo(skipShown.e); hideSkip(); } });
        pRateUser = App.prefs.getFloat("rate", 1f);
        upNext = findViewById(R.id.upNext);
        upNextText = findViewById(R.id.upNextText);
        seek = findViewById(R.id.seek);
        ripple = findViewById(R.id.ripple);
        miniOverlay = findViewById(R.id.miniOverlay);
        miniCtrl = findViewById(R.id.miniCtrl);
        miniTouch = findViewById(R.id.miniTouch);
        miniPlay = findViewById(R.id.miniPlay);
        // pausa y cerrar siempre a la vista en la ventanita (como en la app)
        {
            FrameLayout mo = findViewById(R.id.miniOverlay);
            miniPP = new ImageButton(this);
            miniX = new ImageButton(this);
            int[][] cfg = {{Gravity.TOP | Gravity.START}, {Gravity.TOP | Gravity.END}};
            ImageButton[] bs = {miniPP, miniX};
            for (int i = 0; i < 2; i++) {
                ImageButton b = bs[i];
                b.setImageResource(i == 0 ? R.drawable.ic_pause : R.drawable.ic_close);
                b.setBackgroundResource(0);
                b.setScaleType(ImageView.ScaleType.FIT_CENTER);
                b.setPadding((int) dp(7), (int) dp(7), (int) dp(7), (int) dp(7));
                b.setElevation(dp(2));
                b.setColorFilter(0xFFFFFFFF);
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                bg.setColor(0x4D000000);
                b.setBackground(bg);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) dp(30), (int) dp(30), cfg[i][0]);
                lp.setMargins((int) dp(2), (int) dp(2), (int) dp(2), (int) dp(2));
                mo.addView(b, lp);
            }
            miniPP.setOnClickListener(v -> findViewById(R.id.miniPlay).performClick());
            miniX.setOnClickListener(v -> closePlayer());
            miniCtrl.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                int vis = miniCtrl.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE;
                if (miniPP.getVisibility() != vis) { miniPP.setVisibility(vis); miniX.setVisibility(vis); }
            });
        }
        pill = findViewById(R.id.pill);
        pillTitle = findViewById(R.id.pillTitle);
        pillPlay = findViewById(R.id.pillPlay);
        sheetRoot = findViewById(R.id.sheetRoot);
        sheet = findViewById(R.id.sheet);
        if (Th.light) { themeSheet(); themeWindow(); }
        dim = findViewById(R.id.dim);

        autoplayNext = App.prefs.getBoolean("autoplay", true);
        injectJs = asset("inject.js");
        playerHtml = asset("player.html");
        StringBuilder sb = new StringBuilder();
        for (String s : YT_HIDE) sb.append(s).append("{display:none!important}\n");
        ytCss = sb.append(BLACK_CSS).append(SEARCH_CSS).toString();
        playerCtlJs = asset("player_ctl.js").replace("'__CSS__'", FilterEngine.json(ytCss + PLAYER_CSS)).replace("'__TR__'", I18n.jsMap()).replace("__HL__", I18n.hl());

        CookieManager.getInstance().setAcceptCookie(true);
        setupWeb(web, R_BROWSE);
        setupWeb(watch, R_WATCH);
        setupWeb(player, R_PLAYER);
        setupWeb(comments, R_COMMENTS);

        playerBox.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius); }
        });
        playerBox.setClipToOutline(true);
        ((ViewGroup) playerBox).setClipChildren(false);
        if (playerBox.getParent() instanceof ViewGroup) ((ViewGroup) playerBox.getParent()).setClipChildren(false);

        setupPlayerControls();
        setupPlayerGestures();
        setupMiniGestures();

        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != W || b - t != H) {
                W = r - l;
                H = b - t;
                if (!inPip) {
                    // el Short va a tamaño fijo de pantalla: si la ventana cambia (p. ej. al volver de la ventana flotante,
                    // que crece poco a poco) hay que volver a fijarlo, o se queda del tamaño de la ventana pequeña en una esquina
                    if (shorts) root.post(() -> fixShortsSize(false));
                    applyLayout();
                }
            }
        });

        IntentFilter f = new IntentFilter();
        f.addAction(A_PIP_TOGGLE);
        f.addAction(A_PIP_AUDIO);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(pipReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(pipReceiver, f);
        PlaybackService.ctl = this;
        // auriculares: al desconectarse (cable o bluetooth) se pausa lo que suene; al conectarse no se toca nada
        try {
            IntentFilter nf = new IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(noisyReceiver, nf, Context.RECEIVER_EXPORTED);
            else registerReceiver(noisyReceiver, nf);
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            final long regAt = SystemClock.elapsedRealtime();
            am.registerAudioDeviceCallback(new android.media.AudioDeviceCallback() {
                @Override public void onAudioDevicesAdded(android.media.AudioDeviceInfo[] ds) {
                    if (SystemClock.elapsedRealtime() - regAt < 1500) return;      // los que ya estaban al abrir la app
                    for (android.media.AudioDeviceInfo d : ds) if (isHeadset(d)) { PlaybackService.headsetConnectedAt = SystemClock.elapsedRealtime(); DebugPanel.log("auricular conectado: no se pausa"); }
                }
            }, ui);
        } catch (Exception e) { DebugPanel.log("auriculares: " + e); }

        orientListener = new OrientationEventListener(this) {
            @Override public void onOrientationChanged(int deg) {
                if (!lockedPortraitAfterFull || deg < 0) return;
                // el móvil vuelve a estar en vertical: se libera el giro automático
                if (deg < 20 || deg > 340) {
                    lockedPortraitAfterFull = false;
                    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                }
            }
        };

        if (state != null) web.restoreState(state);
        if (state == null || web.getUrl() == null) {
            startSplash();
            // Si la app se abre desde un enlace (o un aviso), el vídeo NO arranca debajo de la animación de entrada:
            // el enlace se guarda y se abre en cuanto la animación termina. Mientras, se prepara Inicio como siempre.
            Intent li = getIntent();
            boolean hold = li != null && (li.hasExtra("garbiNotif") || (Intent.ACTION_VIEW.equals(li.getAction()) && li.getData() != null) || Intent.ACTION_SEND.equals(li.getAction()));
            if (hold) pendingLaunch = li;
            if (hold || !handleIntent(li)) {
                // con la intro animada, Inicio espera a que pase la parte movida: cargar YouTube a la vez la hacía ir a tirones
                if (splashKind > 0) { pendingHome = true; ui.postDelayed(this::loadPendingHome, 3200); }
                else web.loadUrl(HOME);
            }
            // avisos de YouTube en el móvil (cada ~15 min, aunque la app esté cerrada)
            NotifJob.schedule(this);
            if (!App.prefs.contains("notifSeen")) bg.execute(() -> { try { NotifJob.check(getApplicationContext(), false); } catch (Throwable ignored) { } });
        } else {
            splash.setVisibility(View.GONE);
            splashGone = true;
        }
        if (splashGone) askNotifPermission();
        ui.post(tick);
        ui.post(pollPlayer);
    }

    /** Control del reproductor desde fuera (no depende de que Android ejecute scripts al cargar la página). */
    private final Runnable pollPlayer = new Runnable() {
        @Override public void run() {
            String u = player.getUrl();
            if (mode != Mode.NONE && u != null && (u.contains("youtube.com/embed/") || (watchEng && u.contains("m.youtube.com/watch")) || (deskEng && u.contains("www.youtube.com/watch")))) {
                player.evaluateJavascript("window.__garbiState?__garbiState():''", v -> {
                    String js = unquote(v);
                    if (js.isEmpty()) { player.evaluateJavascript(playerCtlJs, null); return; }
                    try { onPlayerPoll(new JSONObject(js)); } catch (Exception ignored) { }
                });
            }
            ui.postDelayed(this, 250);
        }
    };

    static String unquote(String v) {
        if (v == null) return "";
        try {
            Object o = new org.json.JSONTokener(v).nextValue();
            return o instanceof String ? (String) o : "";
        } catch (Exception e) { return ""; }
    }

    private void onPlayerPoll(JSONObject o) {
        if (mode == Mode.NONE) return;
        int err = o.optInt("err", 0);
        if (err != 0) { lastWhy = o.optString("why", "") + " " + o.optString("txt", ""); onPlayerError(err); return; }
        if (o.optBoolean("ready", false)) onPlayerState(o);
    }

    private String lastWhy = "";
    private View gate;
    private String pendingGateId;

    /** Aviso sobre el reproductor: este vídeo necesita sesión iniciada (YouTube no lo sirve sin ella). */
    private void showLoginGate(String why) {
        if (gate != null || mode == Mode.NONE) return;
        errHandled = true;
        ui.removeCallbacks(engineWatchdog);
        if (revealed) revealEngine(false);
        player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null);
        showCtrl(false);
        ctrl.setVisibility(View.GONE);
        spinner.setVisibility(View.GONE);
        hideWatchSkel();
        boolean age = why != null && (why.contains("AGE") || why.toLowerCase(Locale.ROOT).matches("(?s).*(edad|\\bage\\b|inadecuado|inappropriate).*"));
        float d = getResources().getDisplayMetrics().density;
        FrameLayout g = new FrameLayout(this);
        g.setBackgroundColor(0xE6000000);
        g.setClickable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding((int) (22 * d), (int) (10 * d), (int) (22 * d), (int) (10 * d));
        TextView ti = new TextView(this);
        ti.setText(age ? I18n.t("Vídeo con restricción de edad") : I18n.t("Este vídeo pide iniciar sesión"));
        ti.setTextColor(0xFFFFFFFF); ti.setTextSize(17); ti.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); ti.setGravity(Gravity.CENTER);
        col.addView(ti);
        TextView ms = new TextView(this);
        ms.setText(age ? I18n.t("YouTube solo lo reproduce con la sesión iniciada y la edad confirmada en la cuenta.") : I18n.t("YouTube solo lo reproduce con la sesión iniciada."));
        ms.setTextColor(0xFFC4C4C4); ms.setTextSize(13); ms.setGravity(Gravity.CENTER);
        ms.setPadding(0, (int) (6 * d), 0, (int) (14 * d));
        col.addView(ms);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        TextView in = new TextView(this);
        in.setText(I18n.t("Iniciar sesión")); in.setTextColor(0xFF0F0F0F); in.setTextSize(14); in.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); in.setGravity(Gravity.CENTER);
        in.setPadding((int) (18 * d), 0, (int) (18 * d), 0);
        android.graphics.drawable.GradientDrawable gi = new android.graphics.drawable.GradientDrawable(); gi.setCornerRadius(18 * d); gi.setColor(0xFFF1F1F1); in.setBackground(gi);
        in.setOnClickListener(v -> { String id = curId; closePlayer(); pendingGateId = id; openLogin(); });
        row.addView(in, new LinearLayout.LayoutParams(-2, (int) (36 * d)));
        TextView no = new TextView(this);
        no.setText(I18n.t("Cerrar")); no.setTextColor(0xFFF1F1F1); no.setTextSize(14); no.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); no.setGravity(Gravity.CENTER);
        no.setPadding((int) (18 * d), 0, (int) (18 * d), 0);
        android.graphics.drawable.GradientDrawable gn = new android.graphics.drawable.GradientDrawable(); gn.setCornerRadius(18 * d); gn.setColor(0x33FFFFFF); no.setBackground(gn);
        no.setOnClickListener(v -> closePlayer());
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, (int) (36 * d)); nl.leftMargin = (int) (10 * d);
        row.addView(no, nl);
        col.addView(row);
        g.addView(col, new FrameLayout.LayoutParams(-1, -1));
        g.setAlpha(0f);
        ((ViewGroup) playerBox).addView(g, new FrameLayout.LayoutParams(-1, -1));
        g.animate().alpha(1f).setDuration(200).start();
        gate = g;
    }

    private void hideGate() {
        if (gate == null) return;
        try { ((ViewGroup) playerBox).removeView(gate); } catch (Exception ignored) { }
        gate = null;
    }

    private void onPlayerError(int code) {
        if (errHandled || mode == Mode.NONE) return;
        // con la página escondida ya reproduciendo, un aviso suelto de YouTube no saca el vídeo del reproductor
        if ((watchEng || deskEng) && (pD > 0 || revealed)) return;
        errHandled = true;
        // 2: id no válido · 100: no existe · 101/150/152/153: no se permite fuera de YouTube
        if (code == 2 || code == 100) { snack(I18n.t("Vídeo no disponible"), null, null, false); closePlayer(); }
        else if (code == 9001 && !LoginScreen.loggedIn()) {
            // sin sesión, YouTube pide iniciarla (vídeos con restricción de edad…): se explica con un aviso claro, con su botón
            showLoginGate(lastWhy);
        }
        else if (code == 9001) {
            // YouTube pide algo (edad, aviso…): se enseña su página en el reproductor para que lo hagas tú
            if (watchEng) { errHandled = false; if (!revealed) revealEngine(true); }
            else nextEngine();
        }
        else nextEngine();
    }

    // ======================================================================== reproductor propio (vídeos que YouTube no deja insertar)

    private boolean directMode, directTried, watchEng, watchEngTried, deskEng, deskEngTried, revealed;
    private String mobileUa;
    private final Runnable engineWatchdog = () -> {
        // la página escondida no ha llegado a reproducir nada: siguiente forma
        if (!(watchEng || deskEng) || mode == Mode.NONE || pD > 0 || errHandled) return;
        if (watchEng && !revealed) revealEngine(true);   // que lo veas tú: aviso de YouTube para aceptar
        else { errHandled = true; nextEngine(); }
    };

    /** Página escondida a la vista: así puedes aceptar el aviso de YouTube («puede ser inapropiado», edad…) tú mismo. */
    /** Con la página escondida, para descargar se le pide la mejor calidad: así pide (y se apuntan) sus enlaces. */
    private void engineMaxQuality() {
        if (!(watchEng || deskEng)) return;
        player.evaluateJavascript("(function(){var p=document.getElementById('movie_player');if(!p)return;"
                + "try{var l=p.getAvailableQualityLevels()||[];var q=l[0];if(q){p.setPlaybackQualityRange(q,q);if(p.setPlaybackQuality)p.setPlaybackQuality(q);}}catch(e){}})()", null);
    }

    /** Películas compradas (con protección anticopia): carga la duración pero se queda en 0:00 con la imagen en negro. */
    private long stuckSince;
    private String drmToldFor = "", drmSuspect = "";

    private void checkDrmStuck(JSONObject o) {
        if (revealed || rec != null || casting || directMode || !pPlaying) { stuckSince = 0; return; }
        double d = o.optDouble("d", 0), t = o.optDouble("t", 0);
        if (d <= 0 || t > 0.5) { stuckSince = 0; return; }
        long now = SystemClock.uptimeMillis();
        if (stuckSince == 0) { stuckSince = now; return; }
        if (now - stuckSince < 10000) return;
        stuckSince = 0;
        // la película no arranca: la página de ordenador es la única que sirve las películas compradas
        if (!deskEngTried) { drmSuspect = curId; watchEngTried = true; directTried = true; errHandled = false; startDeskEngine(curId); return; }
        if (curId.equals(drmToldFor)) return;
        drmToldFor = curId;
        final String id = curId;
        snack(I18n.t("Este vídeo tiene protección anticopia (películas compradas) y el móvil no deja verlo dentro de otra app"), I18n.t("ABRIR EN YOUTUBE"), () -> openInYoutubeApp(id), false);
    }

    private void openInYoutubeApp(String id) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:" + id));
            i.setPackage("com.google.android.youtube");
            pause();
            startActivity(i);
        } catch (Exception e) {
            snack(I18n.t("No está instalada la app oficial de YouTube"), null, null, false);
        }
    }

    private void revealEngine(boolean on) {
        if (revealed == on) return;
        revealed = on;
        player.evaluateJavascript("window.__garbiReveal&&__garbiReveal(" + on + ")", null);
        if (on) {
            ui.removeCallbacks(engineWatchdog);
            loadCover.animate().cancel();
            loadCover.setVisibility(View.GONE);
            showCtrl(false);
            ctrl.setVisibility(View.GONE);
            snack(I18n.t("Acepta el aviso de YouTxuf en el reproductor para ver el vídeo"), null, null, false);
        } else {
            showCtrl(true);
        }
    }

    private void setPlayerUa(boolean desktop) {
        WebSettings ws = player.getSettings();
        if (mobileUa == null) mobileUa = ws.getUserAgentString();
        String want = mobileUa;
        if (desktop) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Chrome/([\\d.]+)").matcher(mobileUa);
            String ver = m.find() ? m.group(1) : "131.0.0.0";
            want = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + ver + " Safari/537.36";
        }
        if (!want.equals(ws.getUserAgentString())) ws.setUserAgentString(want);
    }

    /** Última forma dentro de la app: la página de YouTube de ordenador (películas y vídeos que el móvil no deja ver). */
    private void startDeskEngine(String id) {
        deskEngTried = true;
        deskEng = true;
        watchEng = false;
        directMode = false;
        directLive = false;
        errHandled = false;
        playerReady = true;
        setPlayerUa(true);
        int t = (int) Math.max(0, pT);
        player.loadUrl("https://www.youtube.com/watch?v=" + Uri.encode(id) + (t > 0 ? "&t=" + t + "s" : "") + "&bpctr=9999999999&has_verified=1");
        ui.removeCallbacks(engineWatchdog);
        ui.postDelayed(engineWatchdog, 20000);
    }

    /** Siguiente forma de reproducir dentro de la app: página de YouTube como motor → lectura directa → (último recurso) página de YouTube. */
    private void nextEngine() {
        if (mode == Mode.NONE || curId.isEmpty()) return;
        if (!watchEngTried) startWatchEngine(curId);
        else if (!directTried) startDirect(curId);
        else if (!deskEngTried) startDeskEngine(curId);
        else if (curId.equals(drmSuspect) && !curId.equals(drmToldFor)) {
            // película protegida que no arranca en ninguna forma: a la app oficial
            drmToldFor = curId;
            final String id = curId;
            snack(I18n.t("Este vídeo tiene protección anticopia (películas compradas) y el móvil no deja verlo dentro de otra app"), I18n.t("ABRIR EN YOUTUBE"), () -> openInYoutubeApp(id), false);
        }
        else { deskEng = false; setPlayerUa(false); useFallback(); }
    }

    /** El vídeo se carga en la página normal de YouTube (allí siempre se deja ver, con tu sesión),
     *  pero escondida: solo se usa su vídeo, y se maneja con nuestro reproductor y nuestros controles. */
    private void startWatchEngine(String id) {
        watchEngTried = true;
        watchEng = true;
        directMode = false;
        directLive = false;
        errHandled = false;
        playerReady = true;
        int t = (int) Math.max(0, pT);
        setPlayerUa(false);
        player.loadUrl(watchUrl(id, t));
        ui.removeCallbacks(engineWatchdog);
        ui.postDelayed(engineWatchdog, 8000);
    }
    private volatile boolean directLive;

    /** YouTube no deja insertar el vídeo: se leen sus formatos y se reproducen en nuestro propio reproductor. */
    private void startDirect(String id) {
        directTried = true;
        final double start = Math.max(0, pT);
        bg.execute(() -> {
            try {
                org.schabi.newpipe.extractor.stream.StreamInfo info = eus.garbi.dl.Extract.info(id);
                JSONObject cfg = directCfg(info, start);
                ui.post(() -> {
                    if (!id.equals(curId) || mode == Mode.NONE) return;
                    if (cfg == null) { nextEngine(); return; }
                    directMode = true;
                    watchEng = false;
                    setPlayerUa(false);
                    errHandled = false;
                    playerReady = true;
                    directLive = cfg.optBoolean("live", false);
                    String html = asset("direct.html").replace("__CFG__", cfg.toString())
                            .replace("/*__HLSJS__*/", directLive ? asset("hls.light.min.js").replace("</script", "<\\/script") : "");
                    String base = "https://www.youtube.com/embed/" + id + "?garbi=direct";
                    player.loadDataWithBaseURL(base, html, "text/html", "utf-8", base);
                });
            } catch (Throwable e) {
                ui.post(() -> { if (id.equals(curId) && mode != Mode.NONE) nextEngine(); });
            }
        });
    }

    private JSONObject directCfg(org.schabi.newpipe.extractor.stream.StreamInfo info, double start) throws Exception {
        // directo que no se deja insertar: se reproduce su emisión HLS en nuestro reproductor
        org.schabi.newpipe.extractor.stream.StreamType stt = info.getStreamType();
        if ((stt == org.schabi.newpipe.extractor.stream.StreamType.LIVE_STREAM || stt == org.schabi.newpipe.extractor.stream.StreamType.AUDIO_LIVE_STREAM)
                && info.getHlsUrl() != null && !info.getHlsUrl().isEmpty()) {
            String upl0 = info.getUploaderName() == null ? "" : info.getUploaderName();
            return new JSONObject().put("id", info.getId()).put("title", info.getName()).put("author", upl0).put("dur", 0)
                    .put("start", 0).put("live", true).put("hls", info.getHlsUrl())
                    .put("videos", new org.json.JSONArray().put(new JSONObject().put("q", "auto").put("h", 0).put("url", info.getHlsUrl())))
                    .put("def", "auto").put("audio", JSONObject.NULL).put("subs", new org.json.JSONArray()).put("sb", "");
        }
        String pq = prefQuality();
        int prefH = qHeight(pq);
        if (prefH <= 0) prefH = 1080;
        org.json.JSONArray vids = new org.json.JSONArray();
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        List<org.schabi.newpipe.extractor.stream.VideoStream> vl = new ArrayList<>();
        for (org.schabi.newpipe.extractor.stream.VideoStream v : info.getVideoOnlyStreams()) {
            if (v.getDeliveryMethod() != org.schabi.newpipe.extractor.stream.DeliveryMethod.PROGRESSIVE_HTTP) continue;
            String c = v.getCodec() == null ? "" : v.getCodec();
            if (!(c.startsWith("avc1") || c.startsWith("vp9") || c.startsWith("vp09"))) continue;
            vl.add(v);
        }
        // primero H.264 (lo decodifica cualquier móvil), luego VP9
        vl.sort((x, y) -> x.getHeight() != y.getHeight() ? y.getHeight() - x.getHeight()
                : (y.getCodec() != null && y.getCodec().startsWith("avc1") ? 1 : 0) - (x.getCodec() != null && x.getCodec().startsWith("avc1") ? 1 : 0));
        String def = null;
        for (org.schabi.newpipe.extractor.stream.VideoStream v : vl) {
            if (!seen.add(v.getHeight())) continue;
            String q = hQuality(v.getHeight());
            vids.put(new JSONObject().put("q", q).put("h", v.getHeight()).put("url", v.getContent()));
            if (def == null && v.getHeight() <= prefH) def = q;
        }
        String audio = null;
        int best = -1;
        for (org.schabi.newpipe.extractor.stream.AudioStream a : info.getAudioStreams()) {
            if (a.getDeliveryMethod() != org.schabi.newpipe.extractor.stream.DeliveryMethod.PROGRESSIVE_HTTP) continue;
            boolean orig = a.getAudioTrackType() == null || a.getAudioTrackType().name().equals("ORIGINAL");
            int score = (a.getFormat() == org.schabi.newpipe.extractor.MediaFormat.M4A ? 1000 : 0) + a.getAverageBitrate() + (orig ? 5000 : 0);
            if (score > best) { best = score; audio = a.getContent(); }
        }
        if (vids.length() == 0) {
            // sin pistas separadas: el formato combinado (imagen + sonido)
            for (org.schabi.newpipe.extractor.stream.VideoStream v : info.getVideoStreams()) {
                if (v.getDeliveryMethod() != org.schabi.newpipe.extractor.stream.DeliveryMethod.PROGRESSIVE_HTTP) continue;
                vids.put(new JSONObject().put("q", hQuality(v.getHeight())).put("h", v.getHeight()).put("url", v.getContent()));
                audio = null;
                break;
            }
        }
        if (vids.length() == 0) return null;
        if (def == null) def = vids.getJSONObject(vids.length() - 1).getString("q");
        org.json.JSONArray subs = new org.json.JSONArray();
        java.util.Set<String> sl = new java.util.HashSet<>();
        for (org.schabi.newpipe.extractor.stream.SubtitlesStream st : info.getSubtitles()) {
            String lc = st.getLanguageTag() + (st.isAutoGenerated() ? "-auto" : "");
            if (st.getContent() == null || !sl.add(lc)) continue;
            String u = st.getContent();
            u = u.contains("fmt=") ? u.replaceAll("fmt=[a-z0-9]+", "fmt=vtt") : u + "&fmt=vtt";
            subs.put(new JSONObject().put("languageCode", lc).put("url", u));
        }
        String upl = info.getUploaderName() == null ? "" : info.getUploaderName();
        return new JSONObject().put("id", info.getId()).put("title", info.getName()).put("author", upl).put("dur", info.getDuration())
                .put("start", start).put("videos", vids).put("def", def).put("audio", audio == null ? JSONObject.NULL : audio).put("subs", subs).put("sb", "");
    }

    static int qHeight(String q) {
        switch (q) {
            case "hd2160": return 2160; case "hd1440": return 1440; case "hd1080": return 1080; case "hd720": return 720;
            case "large": return 480; case "medium": return 360; case "small": return 240; case "tiny": return 144;
            default: return 0;
        }
    }

    static String hQuality(int h) {
        if (h >= 2160) return "hd2160"; if (h >= 1440) return "hd1440"; if (h >= 1080) return "hd1080"; if (h >= 720) return "hd720";
        if (h >= 480) return "large"; if (h >= 360) return "medium"; if (h >= 240) return "small"; return "tiny";
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void setupWeb(YtWebView w, int role) {
        boolean isPlayer = role == R_PLAYER;
        WebSettings ws = w.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setSupportMultipleWindows(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        ws.setSupportZoom(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setGeolocationEnabled(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        ws.setUserAgentString(ws.getUserAgentString().replace("; wv)", ")").replaceAll("Version/\\d+\\.\\d+ ", ""));
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) ws.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.setBackgroundColor(0xFF000000);
        w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        w.addJavascriptInterface(new Bridge(role), "GarbiBridge");
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            try {
                Set<String> all = new HashSet<>();
                all.add("*");
                WebViewCompat.addDocumentStartJavaScript(w, injectJs, all);
                if (role == R_BROWSE) docStart = true;
            } catch (Exception ignored) { }
        }
        w.setWebViewClient(new Client(role));
        if (isPlayer) {
            w.setVerticalScrollBarEnabled(false);
            w.setHorizontalScrollBarEnabled(false);
            w.setWebChromeClient(new WebChromeClient() {
                @Override public boolean onCreateWindow(WebView v, boolean d, boolean g, Message m) { return false; }
                @Override public void onPermissionRequest(PermissionRequest r) { grantDrm(r); }
                @Override public Bitmap getDefaultVideoPoster() { return blackPoster(); }
            });
        } else {
            w.setWebChromeClient(new Chrome());
            if (role == R_BROWSE) w.setDownloadListener(this::download);
        }
    }

    /** Películas y vídeos con protección (Widevine): se permite solo eso y solo a YouTube. */
    static void grantDrm(PermissionRequest r) {
        String host = r.getOrigin() == null ? "" : String.valueOf(r.getOrigin().getHost());
        boolean yt = host.equals("youtube.com") || host.endsWith(".youtube.com");
        for (String res : r.getResources()) {
            if (yt && PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID.equals(res)) { r.grant(new String[]{PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID}); return; }
        }
        r.deny();
    }

    // ======================================================================== utilidades visuales

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
    static float lerp(float a, float b, float f) { return a + (b - a) * f; }
    static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    private void gradientText(TextView t) {
        t.post(() -> {
            float w = t.getPaint().measureText(t.getText().toString());
            t.getPaint().setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{0xFFFFFFFF, 0xFFFFC2CC, 0xFFFF8A3D}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            t.invalidate();
        });
    }

    private void fade(View v, boolean show) {
        v.animate().cancel();
        if (show) {
            if (v.getVisibility() != View.VISIBLE) { v.setAlpha(0f); v.setVisibility(View.VISIBLE); }
            v.animate().alpha(1f).setDuration(160).start();
        } else if (v.getVisibility() == View.VISIBLE) {
            v.animate().alpha(0f).setDuration(200).withEndAction(() -> v.setVisibility(View.GONE)).start();
        }
    }

    static String fmtTime(double s) {
        if (!(s >= 0) || Double.isInfinite(s)) s = 0;
        long t = (long) s;
        long h = t / 3600, m = (t % 3600) / 60, sec = t % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec) : String.format(Locale.ROOT, "%d:%02d", m, sec);
    }

    private void startSplash() {
        splashStart = SystemClock.uptimeMillis();
        // «Neón pirata» pasa a ser la animación de entrada (se puede cambiar manteniendo pulsado el logo de arriba)
        if (!App.prefs.getBoolean("splashNeonDefault", false))
            App.prefs.edit().putInt("splashAnim", 6).putBoolean("splashNeonDefault", true).apply();
        // «Bloques de juguete» pasa a ser la animación de entrada (se puede cambiar igual que las demás)
        if (!App.prefs.getBoolean("splashBloquesDefault", false))
            App.prefs.edit().putInt("splashAnim", 9).putBoolean("splashBloquesDefault", true).apply();
        // «Neón pirata» vuelve a ser la predeterminada (se puede cambiar a «Bloques de juguete» en Configuración)
        if (!App.prefs.getBoolean("splashNeon2Default", false))
            App.prefs.edit().putInt("splashAnim", 6).putBoolean("splashNeon2Default", true).apply();
        { int sk = App.prefs.getInt("splashAnim", 6); if (sk != SPLASH_RANDOM && !splashValid(sk)) App.prefs.edit().putInt("splashAnim", 6).apply(); }    // las demás animaciones se han quitado
        splashKind = App.prefs.getInt("splashAnim", 6);
        if (splashKind == SPLASH_RANDOM) splashKind = randomSplash();      // «Aleatoria»: una distinta cada vez que se abre
        if (splashKind > 0) {
            // animación en 3D (WebView con su sonido); la bandera clásica se queda oculta
            findViewById(R.id.splashLogo).setVisibility(View.GONE);
            findViewById(R.id.glow).setVisibility(View.GONE);
            findViewById(R.id.splLine).setVisibility(View.GONE);
            splashWeb = makeSplashWeb(splashKind, () -> { splashAnimDone = true; if (splashAppReady) dismissSplash(); });
            ((ViewGroup) splash).addView(splashWeb, 0, new FrameLayout.LayoutParams(-1, -1));
            ui.postDelayed(this::dismissSplash, 10000);
            return;
        }
        FlagSplashView logo = findViewById(R.id.splashLogo);
        View glow = findViewById(R.id.glow), line = findViewById(R.id.splLine), lineIn = findViewById(R.id.splLineIn);
        PathInterpolator ease = new PathInterpolator(0.2f, 0f, 0f, 1f);
        logo.start();
        // línea de carga fina bajo el logo: solo si la app tarda más que la animación
        line.setAlpha(0f);
        line.animate().alpha(1f).setStartDelay(FlagSplashView.duration() + 500).setDuration(400).start();
        ObjectAnimator run = ObjectAnimator.ofFloat(lineIn, View.TRANSLATION_X, -dp(26), dp(72));
        run.setDuration(900);
        run.setRepeatCount(ValueAnimator.INFINITE);
        run.setInterpolator(new AccelerateDecelerateInterpolator());
        run.start();
        splashAnims.add(run);
        glow.setAlpha(0f); glow.setScaleX(0.6f); glow.setScaleY(0.6f);
        glow.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(1100).setInterpolator(ease).start();
        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(glow,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.12f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.12f));
        pulse.setStartDelay(1100);
        pulse.setDuration(1400);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setInterpolator(new AccelerateDecelerateInterpolator());
        pulse.start();
        splashAnims.add(pulse);
        ui.postDelayed(this::dismissSplash, 8000);
    }

    private boolean pendingHome;
    private void loadPendingHome() {
        if (!pendingHome) return;
        pendingHome = false;
        if (web.getUrl() == null) web.loadUrl(HOME);
    }

    private int splashKind;
    private WebView splashWeb;
    private boolean splashAnimDone, splashAppReady;
    private Intent pendingLaunch;      // enlace que espera a que acabe la animación de entrada
    static final int SPLASH_RANDOM = -1;
    private View splashDlg, splashPrev;
    private Runnable splashPrevClose;

    /** Una animación al azar, distinta de la última que salió. */
    private int randomSplash() {
        int last = App.prefs.getInt("splashLast", 0), k;
        do { k = SPLASH_KINDS[(int) (Math.random() * SPLASH_KINDS.length)]; } while (k == last && SPLASH_KINDS.length > 1);
        App.prefs.edit().putInt("splashLast", k).apply();
        return k;
    }

    static String splashName(int k) { return k == SPLASH_RANDOM ? I18n.t("Aleatoria") : SPLASH_NAMES[Math.max(0, Math.min(SPLASH_NAMES.length - 1, k))]; }

    /** Atrás con la ventana de animaciones (o una vista previa) abierta: solo la cierra. */
    private boolean closeSplashChooser() {
        if (splashPrev != null) { if (splashPrevClose != null) splashPrevClose.run(); return true; }
        if (splashDlg != null) { ((ViewGroup) root).removeView(splashDlg); splashDlg = null; return true; }
        return false;
    }

    static final int[] SPLASH_KINDS = {6, 9, 10, 11, 13, 14, 17, 18, 20, 21, 22};      // 12 Pinball, 15 Sónar, 16 Forja y 19 Telón, quitadas
    static boolean splashValid(int k) { for (int v : SPLASH_KINDS) if (v == k) return true; return false; }
    static final String[] SPLASH_NAMES = {I18n.t("Bandera pirata (clásica)"), I18n.t("Neón"), I18n.t("Tormenta"), I18n.t("Cofre del tesoro"), I18n.t("Ensamblaje"), I18n.t("Mapa del tesoro"), I18n.t("Neón pirata"), I18n.t("Reflejo"), I18n.t("Cortocircuito"), I18n.t("Bloques de juguete"),
            I18n.t("Catalejo"), I18n.t("Tele antigua"), I18n.t("Pinball"), I18n.t("Plastilina"), I18n.t("Libro desplegable"), I18n.t("Sónar"), I18n.t("Forja"), I18n.t("Globos"), I18n.t("Constelación"), I18n.t("Telón"), I18n.t("Plantilla y espray"), I18n.t("Tostadora"), I18n.t("Vaho")};

    /** WebView con una de las animaciones de assets/splash (con sonido). */
    private WebView makeSplashWeb(int kind, Runnable onDone) {
        WebView w = new WebView(this);
        // fondo mientras carga: el de la animación (con el tema claro, las oscuras se ven sobre blanco)
        w.setBackgroundColor(kind == 9 || kind == 13 || kind == 17 || kind == 21 ? 0xFFFFFFFF : kind == 14 ? 0xFFEFE4CD : Th.light ? 0xFFFFFFFF : 0xFF000000);
        WebSettings st = w.getSettings();
        st.setJavaScriptEnabled(true);
        st.setAllowFileAccess(true);
        st.setMediaPlaybackRequiresUserGesture(false);
        w.setVerticalScrollBarEnabled(false);
        w.setHorizontalScrollBarEnabled(false);
        w.addJavascriptInterface(new Object() {
            @JavascriptInterface public void done() { ui.post(onDone); }
            /** Pasada la mitad de la intro: ya se puede cargar Inicio por debajo. */
            @JavascriptInterface public void mid() { ui.post(MainActivity.this::loadPendingHome); }
        }, "SplashBridge");
        w.loadUrl("file:///android_asset/splash/index.html?a=" + kind + (Th.light ? "&light=1" : ""));
        return w;
    }

    /** Elegir animación de entrada (mantener pulsado el logo de YouTube de arriba). */
    void showSplashChooser() {
        float d = getResources().getDisplayMetrics().density;
        FrameLayout dlg = new FrameLayout(this);
        dlg.setBackgroundColor(0x99000000);
        dlg.setClickable(true);
        dlg.setElevation(d * 40);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Th.c(0xFF212121)); bg.setCornerRadius(d * 12);
        card.setBackground(bg);
        card.setPadding(0, (int) (d * 20), 0, (int) (d * 8));
        TextView title = new TextView(this);
        title.setText(I18n.t("Animación de entrada"));
        title.setTextColor(Th.c(0xFFF1F1F1)); title.setTextSize(18);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setPadding((int) (d * 24), 0, (int) (d * 24), (int) (d * 12));
        card.addView(title);
        int cur = App.prefs.getInt("splashAnim", 6);
        final java.util.ArrayList<TextView> dots = new java.util.ArrayList<>();
        for (int i = 0; i <= SPLASH_KINDS.length; i++) {      // la última fila es «Aleatoria»
            final int k = i == SPLASH_KINDS.length ? SPLASH_RANDOM : SPLASH_KINDS[i];
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding((int) (d * 24), (int) (d * 10), (int) (d * 12), (int) (d * 10));
            row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Th.c(0x22FFFFFF)), null, new android.graphics.drawable.ColorDrawable(Th.c(0xFFFFFFFF))));
            TextView dot = new TextView(this);
            dot.setText(k == cur ? "◉" : "○");
            dot.setTextColor(k == cur ? Th.c(0xFF3EA6FF) : Th.c(0xFFAAAAAA)); dot.setTextSize(18);
            dot.setTag(k); dots.add(dot);
            row.addView(dot, new LinearLayout.LayoutParams((int) (d * 34), -2));
            TextView nm = new TextView(this);
            nm.setText(splashName(k)); nm.setTextColor(Th.c(0xFFF1F1F1)); nm.setTextSize(15);
            row.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView see = new TextView(this);
            see.setText(I18n.t("Ver")); see.setTextColor(Th.c(0xFF3EA6FF)); see.setTextSize(14);
            see.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            see.setPadding((int) (d * 14), (int) (d * 8), (int) (d * 14), (int) (d * 8));
            see.setOnClickListener(v -> previewSplash(k));
            if (k != SPLASH_RANDOM) row.addView(see);      // «Aleatoria» no tiene vista previa
            row.setOnClickListener(v -> {
                App.prefs.edit().putInt("splashAnim", k).apply();
                // la ventana se queda abierta: solo cambia la marca
                if (appSettings != null) appSettings.refresh();      // el nombre elegido, al día en Configuración
                for (TextView t : dots) { boolean on = ((Integer) t.getTag()) == k; t.setText(on ? "◉" : "○"); t.setTextColor(on ? Th.c(0xFF3EA6FF) : Th.c(0xFFAAAAAA)); }
            });
            card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        int w = (int) Math.min(d * 340, getResources().getDisplayMetrics().widthPixels - d * 48);
        // la lista es larga: va dentro de un desplazable, con margen arriba y abajo
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(card, new android.widget.ScrollView.LayoutParams(-1, -2));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(w, -2, Gravity.CENTER);
        sl.topMargin = (int) (d * 48); sl.bottomMargin = (int) (d * 48);
        dlg.addView(sv, sl);
        dlg.setOnClickListener(v -> { ((ViewGroup) root).removeView(dlg); splashDlg = null; });
        if (splashDlg != null) ((ViewGroup) root).removeView(splashDlg);
        splashDlg = dlg;
        ((ViewGroup) root).addView(dlg, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Vista previa de una animación a pantalla completa (tocar para cerrar). */
    private void previewSplash(int kind) {
        final FrameLayout ov = new FrameLayout(this);
        ov.setBackgroundColor(Th.light ? 0xFFFFFFFF : 0xFF000000);
        ov.setElevation(getResources().getDisplayMetrics().density * 60);
        ov.setClickable(true);
        final Runnable close = () -> { if (splashPrev == ov) { splashPrev = null; splashPrevClose = null; } ov.animate().alpha(0f).setDuration(300).withEndAction(() -> {
            ((ViewGroup) root).removeView(ov);
            for (int i = 0; i < ov.getChildCount(); i++) if (ov.getChildAt(i) instanceof WebView) ((WebView) ov.getChildAt(i)).destroy();
        }).start(); };
        if (kind == 0) {
            FlagSplashView fv = new FlagSplashView(this);
            ov.addView(fv, new FrameLayout.LayoutParams(-1, -1));
            fv.start();
            ui.postDelayed(close, FlagSplashView.duration() + 500);
        } else {
            WebView w = makeSplashWeb(kind, () -> ui.postDelayed(close, 350));
            ov.addView(w, new FrameLayout.LayoutParams(-1, -1));
            w.setOnTouchListener((v, e) -> { if (e.getAction() == MotionEvent.ACTION_UP) close.run(); return true; });
        }
        ov.setOnClickListener(v -> close.run());
        splashPrev = ov; splashPrevClose = close;
        ((ViewGroup) root).addView(ov, new FrameLayout.LayoutParams(-1, -1));
    }

    private void maybeDismissSplash() {
        if (splashGone) return;
        if (splashKind > 0) { splashAppReady = true; if (splashAnimDone) dismissSplash(); return; }
        long left = FlagSplashView.duration() + 250 - (SystemClock.uptimeMillis() - splashStart);
        if (left > 0) ui.postDelayed(this::dismissSplash, left); else dismissSplash();
    }

    private void dismissSplash() {
        if (splashGone) return;
        splashGone = true;
        if (pendingLaunch != null) { final Intent pl = pendingLaunch; pendingLaunch = null; ui.post(() -> handleIntent(pl)); }   // el enlace con el que se abrió la app
        // sin sesión, lo primero y lo único que se ve al irse la intro es la pantalla de inicio de sesión (nunca Inicio por debajo)
        final boolean anonStart = login != null && !LoginScreen.loggedIn();
        // la primera vez, la bienvenida se coloca YA debajo de la intro: al desvanecerse la intro se ve la bienvenida,
        // no unos instantes de la pantalla de inicio de sesión (o de Inicio) antes de que aparezca
        final boolean firstRun = !App.prefs.getBoolean("welcome2Done", false);
        if (anonStart || firstRun) splash.setElevation(getResources().getDisplayMetrics().density * 120);
        if (anonStart) login.showNow(() -> { });
        if (firstRun) { openWelcome(true); if (!App.prefs.contains("appLang")) openLangPick(); }
        View lg = findViewById(R.id.splashLogo);
        lg.animate().scaleX(1.25f).scaleY(1.25f).setDuration(420).setInterpolator(new AccelerateInterpolator()).start();
        // Inicio entra acercándose un poco mientras se va la intro
        web.setScaleX(0.94f); web.setScaleY(0.94f); web.setAlpha(0.4f);
        web.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(60).setDuration(520).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
        splash.animate().alpha(0f).setStartDelay(80).setDuration(400).setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    splash.setVisibility(View.GONE);
                    if (splashWeb != null) { ((ViewGroup) splash).removeView(splashWeb); splashWeb.destroy(); splashWeb = null; }
                    for (Animator a : splashAnims) a.cancel();
                    splashAnims.clear();
                    // el permiso de avisos se pide cuando ya ha terminado la animación (no encima de ella)
                    // Lo que hay que conceder o configurar se pide SIEMPRE aquí, nada más acabar la animación, haya sesión o no
                    // (antes, sin sesión, solo salía al pulsar «Ahora no» y, si se iniciaba sesión, no salía nunca)
                    // La primera vez va todo seguido en la bienvenida (enlaces, avisos…); después, solo lo que siga pendiente
                    if (!firstRun) { maybeAskLinks(); ui.postDelayed(this::askNotifPermission, 500); }
                }).start();
    }

    /* Primera vez: lo primero que se ve al irse la intro es la lista de idiomas (encima de la bienvenida). Los textos
       salen en el idioma del móvil (o en inglés si no es uno de los de la app); cada idioma, en su propia lengua. */
    private View langPick;
    private static final String[] LANG_ORDER = {"eu", "es", "en", "zh", "hi", "fr"};
    void openLangPick() {
        if (langPick != null) return;
        final float d = getResources().getDisplayMetrics().density;
        final boolean lt = Th.light;
        final int bg = lt ? 0xFFFFFFFF : 0xFF0F0F0F, fg = lt ? 0xFF0F0F0F : 0xFFFFFFFF, mut = lt ? 0xFF606060 : 0xFFA8A8AD, line = lt ? 0xFFE5E5E5 : 0xFF2C2C2E, red = 0xFFD42A1F, ring = lt ? 0xFF909090 : 0xFF6B6B70;
        final android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setBackgroundColor(bg); box.setClickable(true); box.setElevation(115 * d);      // sobre la bienvenida (110), bajo la intro (120)
        final android.widget.LinearLayout col = new android.widget.LinearLayout(this);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (28 * d);
        col.setPadding(pad, (int) (64 * d), pad, (int) (32 * d));
        android.widget.LinearLayout brand = new android.widget.LinearLayout(this);
        brand.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.ImageView logo = new android.widget.ImageView(this);
        try { logo.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName())); } catch (Exception ignored) { }
        brand.addView(logo, new android.widget.LinearLayout.LayoutParams((int) (30 * d), (int) (30 * d)));
        android.widget.TextView bn = new android.widget.TextView(this);
        bn.setText("YouTxuf"); bn.setTextColor(fg); bn.setTextSize(22); bn.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        bn.setPadding((int) (10 * d), 0, 0, 0);
        brand.addView(bn);
        col.addView(brand);
        android.widget.TextView h = new android.widget.TextView(this);
        h.setText(I18n.t("Elige tu idioma")); h.setTextColor(fg); h.setTextSize(30); h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        android.widget.LinearLayout.LayoutParams hp = new android.widget.LinearLayout.LayoutParams(-1, -2); hp.topMargin = (int) (28 * d);
        col.addView(h, hp);
        android.widget.TextView sub = new android.widget.TextView(this);
        sub.setText(I18n.t("Podrás cambiarlo cuando quieras en Configuración.")); sub.setTextColor(mut); sub.setTextSize(15);
        android.widget.LinearLayout.LayoutParams sp = new android.widget.LinearLayout.LayoutParams(-1, -2); sp.topMargin = (int) (8 * d); sp.bottomMargin = (int) (14 * d);
        col.addView(sub, sp);
        final android.widget.LinearLayout list = new android.widget.LinearLayout(this);
        list.setOrientation(android.widget.LinearLayout.VERTICAL);
        final String[] chosen = {I18n.lang()};
        final java.util.List<String> codes = java.util.Arrays.asList(I18n.CODES);
        final Runnable[] paint = new Runnable[1];
        final android.widget.TextView[] names = new android.widget.TextView[LANG_ORDER.length];
        final android.widget.TextView[] marks = new android.widget.TextView[LANG_ORDER.length];
        for (int i = 0; i < LANG_ORDER.length; i++) {
            final String code = LANG_ORDER[i];
            android.widget.LinearLayout row = new android.widget.LinearLayout(this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setMinimumHeight((int) (64 * d));
            row.setPadding((int) (4 * d), 0, (int) (4 * d), 0);
            android.widget.TextView n = new android.widget.TextView(this);
            n.setText(I18n.NAMES[codes.indexOf(code)]); n.setTextColor(fg); n.setTextSize(19);
            row.addView(n, new android.widget.LinearLayout.LayoutParams(0, -2, 1f));
            android.widget.TextView m = new android.widget.TextView(this);
            m.setGravity(android.view.Gravity.CENTER); m.setTextColor(0xFFFFFFFF); m.setTextSize(14); m.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            row.addView(m, new android.widget.LinearLayout.LayoutParams((int) (26 * d), (int) (26 * d)));
            names[i] = n; marks[i] = m;
            row.setContentDescription(I18n.NAMES[codes.indexOf(code)]);
            row.setOnClickListener(v -> { chosen[0] = code; paint[0].run(); });
            list.addView(row, new android.widget.LinearLayout.LayoutParams(-1, -2));
            View ln = new View(this); ln.setBackgroundColor(line);
            list.addView(ln, new android.widget.LinearLayout.LayoutParams(-1, Math.max(1, (int) d)));
        }
        paint[0] = () -> {
            for (int i = 0; i < LANG_ORDER.length; i++) {
                boolean on = LANG_ORDER[i].equals(chosen[0]);
                names[i].setTypeface(on ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                if (on) g.setColor(red); else { g.setColor(0x00000000); g.setStroke((int) (2 * d), ring); }
                marks[i].setBackground(g); marks[i].setText(on ? "\u2713" : "");
            }
        };
        paint[0].run();
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.setOverScrollMode(View.OVER_SCROLL_NEVER); sc.setVerticalScrollBarEnabled(false);
        sc.addView(list);
        col.addView(sc, new android.widget.LinearLayout.LayoutParams(-1, 0, 1f));
        android.widget.TextView go = new android.widget.TextView(this);
        go.setText(I18n.t("Continuar")); go.setTextColor(0xFFFFFFFF); go.setTextSize(16); go.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        go.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable gb = new android.graphics.drawable.GradientDrawable(); gb.setColor(red); gb.setCornerRadius(27 * d);
        go.setBackground(gb);
        android.widget.LinearLayout.LayoutParams gp = new android.widget.LinearLayout.LayoutParams(-1, (int) (54 * d)); gp.topMargin = (int) (16 * d);
        col.addView(go, gp);
        go.setOnClickListener(v -> {
            String code = chosen[0];
            App.prefs.edit().putString("appLang", code).commit();
            if (code.equals(I18n.lang())) {          // el mismo idioma en el que ya está: se sigue con la bienvenida
                final View lp = langPick; langPick = null;
                if (lp != null) lp.animate().alpha(0f).setDuration(220).withEndAction(() -> { try { ((ViewGroup) lp.getParent()).removeView(lp); } catch (Exception ignored) { } }).start();
            } else {                                 // otro idioma: se guarda y la app vuelve a arrancar ya en él
                setYtLang("zh".equals(code) ? "zh-CN" : code);
                go.setEnabled(false);
                ui.postDelayed(this::restartApp, 150);
            }
        });
        box.addView(col, new android.widget.FrameLayout.LayoutParams(-1, -1));
        ((ViewGroup) root).addView(box, new android.widget.FrameLayout.LayoutParams(-1, -1));
        langPick = box;
    }

    Welcome welcome;
    void openWelcome() { openWelcome(false); }
    void openWelcome(boolean instant) {
        App.prefs.edit().putBoolean("linkWizShown", true).putLong("askLinksAt", System.currentTimeMillis()).apply();   // el asistente va dentro
        lastLinkState = linkState();
        if (welcome == null) welcome = new Welcome(this, (ViewGroup) root);
        welcome.show(instant);
    }
    boolean needsNotifPermission() { return Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED; }
    void requestNotifPermission() { if (needsNotifPermission()) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 9); else if (welcome != null) welcome.onNotifAnswered(); }

    private void askNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !isFinishing() && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 9);
    }

    private void snack(String msg, String action, Runnable onAction, boolean chromeIcon) {
        if (inPip) return;
        ui.removeCallbacks(hideSnack);
        snackText.setText(msg);
        ((ImageView) findViewById(R.id.snackIcon)).setImageResource(chromeIcon ? R.drawable.ic_open : R.drawable.ic_logo);
        if (action != null) {
            snackBtn.setText(action);
            snackBtn.setVisibility(View.VISIBLE);
            snackBtn.setOnClickListener(v -> { hideSnackNow(); onAction.run(); });
        } else snackBtn.setVisibility(View.GONE);
        if (snack.getVisibility() != View.VISIBLE) {
            snack.setVisibility(View.VISIBLE);
            snack.setAlpha(0f);
            snack.setTranslationY(dp(90));
        }
        snack.animate().cancel();
        snack.animate().alpha(1f).translationY(0).setDuration(380).setInterpolator(new android.view.animation.OvershootInterpolator(1.1f)).start();
        ui.postDelayed(hideSnack, action != null ? 6000 : 2600);
    }

    private void hideSnackNow() {
        ui.removeCallbacks(hideSnack);
        if (snack.getVisibility() != View.VISIBLE) return;
        snack.animate().cancel();
        snack.animate().alpha(0f).translationY(dp(90)).setDuration(240).setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> snack.setVisibility(View.GONE)).start();
    }

    // ======================================================================== geometría del reproductor

    private float expHpx, lastPb = -1;
    private boolean watchPanelOpen;   // alto real del hueco del vídeo en la página (0 = 16:9)

    private float expH() {
        float def = W * 9f / 16f;
        return expHpx > 0 ? expHpx : def;
    }

    private float[] miniRect() {
        float base = Math.min(W, H);
        if (miniW <= 0) miniW = base * 0.52f;
        float mw = clamp(miniW, base * 0.34f, base * 0.85f);
        float mh = mw * expH() / Math.max(1, W);
        float m = dp(10);
        float mx = cornerX == 1 ? W - mw - m : m;
        float my = cornerY == 1 ? H - mh - dp(72) : dp(58);
        if (!Float.isNaN(dragMx)) { mx = dragMx; my = dragMy; }
        return new float[]{mx, my, mw, mh};
    }

    /** Coloca todo según el modo actual. */
    private void applyLayout() {
        if (W == 0 || H == 0) return;
        if (mode == Mode.NONE) {
            playerBox.setVisibility(View.GONE);
            miniOverlay.setVisibility(View.GONE);
            if (!fallback && !shorts) hideWatchLayer(false);
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) playerBox.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.START;
        if (mode == Mode.FULL) {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            playerBox.setLayoutParams(lp);
            playerBox.setScaleX(1f); playerBox.setScaleY(1f);
            playerBox.setTranslationX(0); playerBox.setTranslationY(0);
            radius = 0;
            playerBox.invalidateOutline();
            miniOverlay.setVisibility(View.GONE);
            playerBox.setVisibility(audioOnly ? View.VISIBLE : View.VISIBLE);
            return;
        }
        lp.width = W;
        lp.height = Math.round(expH());
        playerBox.setLayoutParams(lp);
        applyFrac(mode == Mode.MINI ? 1f : 0f);
    }

    private void applyFrac(float f) {
        frac = f;
        float[] r = miniRect();
        float s = lerp(1f, r[2] / Math.max(1, W), f);
        playerBox.setPivotX(0);
        playerBox.setPivotY(0);
        playerBox.setScaleX(s);
        playerBox.setScaleY(s);
        playerBox.setTranslationX(lerp(0, r[0], f));
        playerBox.setTranslationY(lerp(y0, r[1], f));
        radius = lerp(0, dp(12), f) / s;
        playerBox.invalidateOutline();
        // abierto del todo: sin recorte, para que el círculo de la barra se vea entero (sobresale por abajo)
        boolean clip = f > 0.001f;
        if (playerBox.getClipToOutline() != clip) playerBox.setClipToOutline(clip);
        playerBox.setElevation(lerp(dp(4), dp(14), f));
        // la página del vídeo baja con el reproductor (como en la app); al llegar abajo deja de dibujarse
        if (f < 0.999f) {
            if (watch.getVisibility() != View.VISIBLE) watch.setVisibility(View.VISIBLE);
            watchShown = true;
            watch.setTranslationY(f * H);
        } else if (mode == Mode.MINI) {
            watch.setTranslationY(H);
            if (watch.getVisibility() == View.VISIBLE) watch.setVisibility(View.INVISIBLE);
            watchShown = false;
        }
        if (f > 0.02f && ctrl.getVisibility() == View.VISIBLE) showCtrl(false);
        if (mode == Mode.MINI && f >= 1f && !audioOnly && !inPip) {
            FrameLayout.LayoutParams ol = (FrameLayout.LayoutParams) miniOverlay.getLayoutParams();
            ol.width = Math.round(r[2]);
            ol.height = Math.round(r[3]);
            ol.gravity = Gravity.TOP | Gravity.START;
            miniOverlay.setLayoutParams(ol);
            miniOverlay.setTranslationX(r[0]);
            miniOverlay.setTranslationY(r[1]);
            miniOverlay.setVisibility(View.VISIBLE);
        } else miniOverlay.setVisibility(View.GONE);
    }

    private void animateFrac(float target, long ms, Runnable end) {
        if (fracAnim != null) fracAnim.cancel();
        fracAnim = ValueAnimator.ofFloat(frac, target);
        fracAnim.setDuration(ms);
        fracAnim.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        fracAnim.addUpdateListener(a -> applyFrac((float) a.getAnimatedValue()));
        fracAnim.addListener(new AnimatorListenerAdapter() {
            boolean cancelled;
            @Override public void onAnimationCancel(Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(Animator a) { if (!cancelled && end != null) end.run(); }
        });
        fracAnim.start();
    }

    // ======================================================================== abrir / minimizar / ampliar / cerrar

    // ---- vigilante de cuelgues: si la pantalla se queda congelada más de 3 s, apunta qué estaba haciendo la app
    private static volatile long uiBeat;
    private static boolean hangWatch;
    private void startHangWatch() {
        try {
            java.io.File f = new java.io.File(getFilesDir(), "hang.txt");
            if (f.exists()) {
                byte[] b = new byte[(int) Math.min(f.length(), 6000)];
                try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { int n = in.read(b); DebugPanel.log("CUELGUE ANTERIOR:\n" + new String(b, 0, Math.max(0, n), "UTF-8")); }
                f.delete();
            }
        } catch (Exception ignored) { }
        if (hangWatch) return;
        hangWatch = true;
        uiBeat = SystemClock.uptimeMillis();
        final Handler main = new Handler(Looper.getMainLooper());
        final java.io.File out = new java.io.File(getFilesDir(), "hang.txt");
        Thread t = new Thread(() -> {
            long reported = 0;
            while (true) {
                try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
                main.post(() -> uiBeat = SystemClock.uptimeMillis());
                long late = SystemClock.uptimeMillis() - uiBeat;
                if (late > 3500 && uiBeat != reported) {
                    reported = uiBeat;
                    StringBuilder sb = new StringBuilder("parada de " + late + " ms\n");
                    for (StackTraceElement e : Looper.getMainLooper().getThread().getStackTrace()) sb.append("  ").append(e).append('\n');
                    try (java.io.FileOutputStream o = new java.io.FileOutputStream(out)) { o.write(sb.toString().getBytes("UTF-8")); } catch (Exception ignored) { }
                    DebugPanel.log("CUELGUE: " + sb);
                }
            }
        }, "hang-watch");
        t.setDaemon(true);
        t.start();
    }

    /** Vigilante: cada medio segundo comprueba que el reproductor está donde le toca según su estado. Si una animación se
     *  quedó a medias (vídeo a medio subir, ventanita con la página gris debajo…), lo coloca en su sitio. */
    private int noneTicks;
    private final Runnable stateGuard = new Runnable() {
        @Override public void run() {
            ui.postDelayed(this, 500);
            try {
                // vigilancia: con un Short abierto y la app a la vista, que ocupe siempre la pantalla (cada 3 s se mira también la página)
                if (shorts && !inPip && mode == Mode.NONE && dragging == 0 && hasWindowFocus()) fixShortsSize(true, false);
                syncAudioSaver();
                if (chatOpen && (mode != Mode.EXPANDED || inPip)) closeComments();      // el chat va pegado al vídeo abierto
                if (locked && ((mode != Mode.EXPANDED && mode != Mode.FULL) || inPip)) setLocked(false, false);
                if ((enterAnim != null && enterAnim.isRunning()) || (fracAnim != null && fracAnim.isRunning()) || dragging != 0 || inPip) return;
                if (mode == Mode.EXPANDED) {
                    noneTicks = 0;
                    boolean off = frac > 0.001f || Math.abs(playerBox.getScaleX() - 1f) > 0.01f || Math.abs(watch.getTranslationY()) > 1 || Math.abs(playerBox.getTranslationY() - y0) > 1 || playerBox.getVisibility() != View.VISIBLE;
                    if (off) {
                        DebugPanel.log("guard EXPANDED: frac=" + frac + " sc=" + playerBox.getScaleX() + " watchY=" + watch.getTranslationY() + " boxY=" + playerBox.getTranslationY());
                        playerBox.animate().cancel(); watch.animate().cancel();
                        playerBox.setVisibility(View.VISIBLE); playerBox.setAlpha(1f);
                        applyFrac(0f);
                        watch.setTranslationY(0);
                    }
                } else if (mode == Mode.MINI) {
                    noneTicks = 0;
                    if (frac < 0.999f) { DebugPanel.log("guard MINI: frac=" + frac); applyFrac(1f); }
                } else if (mode == Mode.NONE) {
                    if (watchSkel != null && watchSkel.getVisibility() == View.VISIBLE) hideWatchSkel();
                    if (playerBox.getVisibility() == View.VISIBLE && !fallback && !shorts) {
                        if (++noneTicks >= 3) { DebugPanel.log("guard NONE: caja a la vista"); playerBox.animate().cancel(); playerBox.setVisibility(View.GONE); playerBox.setAlpha(1f); miniOverlay.setVisibility(View.GONE); noneTicks = 0; }
                    } else noneTicks = 0;
                }
            } catch (Exception ignored) { }
        }
    };

    private final Runnable settleEnter = () -> {
        if (mode != Mode.EXPANDED || (enterAnim != null && enterAnim.isRunning()) || (fracAnim != null && fracAnim.isRunning()) || this.dragging != 0) return;
        if (Math.abs(watch.getTranslationY()) > 1 || Math.abs(playerBox.getTranslationY() - y0) > 1) {
            DebugPanel.log("enter stuck: watchY=" + watch.getTranslationY() + " boxY=" + playerBox.getTranslationY() + " y0=" + y0);
            watch.animate().cancel();
            watch.animate().translationY(0).setDuration(160).start();
            playerBox.animate().translationY(y0).setDuration(160).start();
        }
    };

    /** Se abre un vídeo (desde la página): reproductor a pantalla de vídeo, como en la app. */
    private void openVideo(String id, int t) {
        if (id == null || id.isEmpty()) return;
        boolean same = id.equals(curId) && mode != Mode.NONE;
        if (!same) loadInPlayer(id, t);
        if (!same) ui.post(() -> { if (mode == Mode.EXPANDED && id.equals(curId)) showWatchSkel(); });
        upNext.setVisibility(View.GONE);
        if (mode == Mode.EXPANDED || mode == Mode.FULL) return;
        if (audioOnly) { audioOnly = false; hidePill(); playerBox.setAlpha(1f); }
        if (mode == Mode.MINI) {
            mode = Mode.EXPANDED;
            miniOverlay.setVisibility(View.GONE);
            miniCtrl.setVisibility(View.GONE);
            applyLayoutKeepFrac();
            animateFrac(0f, 360, () -> { dragMx = Float.NaN; updatePip(); });
        } else {
            mode = Mode.EXPANDED;
            if (fracAnim != null) fracAnim.cancel();
            frac = 0;
            // animaciones de un cierre anterior que aún estuvieran en marcha: se cortan (al acabar escondían el vídeo nuevo)
            playerBox.animate().cancel();
            watch.animate().cancel();
            playerBox.setScaleX(1f); playerBox.setScaleY(1f);
            playerBox.setVisibility(View.VISIBLE);
            playerBox.setAlpha(1f);
            applyLayout();
            // el vídeo y su página suben juntos desde abajo
            if (enterAnim != null) enterAnim.cancel();
            enterAnim = ValueAnimator.ofFloat(1f, 0f);
            enterAnim.setDuration(340);
            enterAnim.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
            enterAnim.addUpdateListener(a -> {
                float e = (float) a.getAnimatedValue();
                playerBox.setTranslationY(y0 + e * (H - y0));
                watch.setTranslationY(e * H);
            });
            watch.setVisibility(View.VISIBLE);
            watchShown = true;
            playerBox.setTranslationY(H);
            watch.setTranslationY(H);
            enterAnim.start();
            // los controles no salen encima de la portada mientras carga: aparecen al tocar
            // red de seguridad: si la subida se queda a medias por lo que sea, se coloca en su sitio
            ui.postDelayed(settleEnter, 700);
        }
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) goFullLayout();
        updatePip();
    }

    static String embedUrl(String id, int t) {
        return "https://www.youtube.com/embed/" + id.replaceAll("[^A-Za-z0-9_-]", "")
                + "?autoplay=1&playsinline=1&controls=0&rel=0&iv_load_policy=3&disablekb=1&fs=0&cc_load_policy=0&hl=" + I18n.hl() + "&enablejsapi=1"
                + (t > 0 ? "&start=" + t : "");
    }

    // ---- solo comentarios (desde una notificación), sin abrir el vídeo

    static final String COMMENTS_CSS =
            "html,body{background:#0f0f0f!important}\n"
            + "ytm-mobile-topbar-renderer,header.mobile-topbar-header,#header-bar,ytm-pivot-bar-renderer,.player-container,#player-container-id,"
            + "ytm-single-column-watch-next-results-renderer,.watch-below-the-player,ytm-companion-slot,ytm-promoted-sparkles-web-renderer"
            + "{visibility:hidden!important}\n"
            + "ytm-engagement-panel{visibility:visible!important;top:0!important;bottom:0!important;height:auto!important;max-height:none!important;"
            + "transform:none!important}\n"
            + "ytm-engagement-panel *{visibility:visible}\n"
            + "html:not(.garbi-cready) body::after{content:'';position:fixed;left:50%;top:45%;width:28px;height:28px;margin:-14px;border-radius:50%;"
            + "border:2px solid rgba(255,255,255,.15);border-top-color:#fff;animation:garbiSp .8s linear infinite;z-index:9}\n"
            + "@keyframes garbiSp{to{transform:rotate(360deg)}}\n"
            + ".garbi-mine{background:rgba(255,255,255,.08)!important;border-radius:14px!important;padding:12px 12px 8px!important;"
            + "margin:4px 12px 8px 0!important;box-sizing:border-box!important}\n"
            + ".garbi-hl-label{font-size:13px;font-weight:500;color:#f1f1f1;padding:10px 12px 4px;visibility:visible!important}\n";

    private FrameLayout commentsCover;

    /** Tapa negra con ruedecilla encima de la capa de comentarios mientras la página se prepara. */
    private void showCommentsCover() {
        if (commentsCover == null) {
            commentsCover = new FrameLayout(this);
            commentsCover.setBackgroundColor(Th.c(0xFF0F0F0F));
            commentsCover.setClickable(true);
            commentsCover.setElevation(dp(17));
            MinimalSpinner sp = new MinimalSpinner(this, null);
            FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams((int) dp(34), (int) dp(34), Gravity.CENTER);
            commentsCover.addView(sp, sl);
            ((ViewGroup) root).addView(commentsCover, new FrameLayout.LayoutParams(-1, -1));
        }
        commentsCover.animate().cancel();
        commentsCover.setAlpha(1f);
        commentsCover.setVisibility(View.VISIBLE);
        commentsCover.setTranslationY(H > 0 ? H : dp(800));
        commentsCover.animate().translationY(0).setDuration(300).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
        ui.removeCallbacks(commentsCoverTimeout);
        ui.postDelayed(commentsCoverTimeout, 15000);
    }

    private final Runnable commentsCoverTimeout = this::hideCommentsCover;

    private void hideCommentsCover() {
        if (commentsCover == null || commentsCover.getVisibility() != View.VISIBLE) return;
        ui.removeCallbacks(commentsCoverTimeout);
        commentsCover.animate().cancel();
        commentsCover.animate().alpha(0f).setDuration(220).withEndAction(() -> commentsCover.setVisibility(View.GONE)).start();
    }

    private FrameLayout homeCover;
    private final Runnable homeCoverTimeout = this::hideHomeCover;

    /** Recarga de Inicio: pantalla negra con ruedecilla justo encima de la página hasta que sale el contenido nuevo. */
    private void reloadHome() {
        if (homeCover == null) {
            homeCover = new FrameLayout(this);
            homeCover.setBackgroundColor(Th.c(0xFF0F0F0F));
            homeCover.setClickable(true);
            MinimalSpinner sp = new MinimalSpinner(this, null);
            homeCover.addView(sp, new FrameLayout.LayoutParams((int) dp(34), (int) dp(34), Gravity.CENTER));
            ViewGroup pa = (ViewGroup) web.getParent();
            pa.addView(homeCover, pa.indexOfChild(web) + 1, new FrameLayout.LayoutParams(-1, -1));
            homeCover.setElevation(web.getElevation());
            homeCover.setTranslationZ(web.getTranslationZ());
        }
        homeCover.animate().cancel();
        homeCover.setAlpha(0f);
        homeCover.setVisibility(View.VISIBLE);
        homeCover.animate().alpha(1f).setDuration(150).withEndAction(() -> { try { web.reload(); } catch (Exception ignored) {} }).start();
        ui.removeCallbacks(homeCoverTimeout);
        ui.postDelayed(homeCoverTimeout, 12000);
    }

    private void hideHomeCover() {
        if (homeCover == null || homeCover.getVisibility() != View.VISIBLE) return;
        ui.removeCallbacks(homeCoverTimeout);
        homeCover.animate().cancel();
        homeCover.animate().alpha(0f).setDuration(220).withEndAction(() -> homeCover.setVisibility(View.GONE)).start();
    }

    private long lastSkip = 0;

    /** Deslizamiento sintético hacia arriba sobre la página de Shorts. */
    private void swipeShortUp() {
        if (watch == null || watch.getWidth() == 0) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastSkip < 1500) return;
        lastSkip = now;
        final float x = watch.getWidth() * 0.5f, y0 = watch.getHeight() * 0.72f, y1 = watch.getHeight() * 0.18f;
        final long down = now;
        MotionEvent d = MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y0, 0);
        d.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        watch.dispatchTouchEvent(d); d.recycle();
        final int steps = 8;
        for (int i = 1; i <= steps; i++) {
            final int k = i;
            ui.postDelayed(() -> {
                long t = down + k * 16L;
                float y = y0 + (y1 - y0) * k / steps;
                MotionEvent m = MotionEvent.obtain(down, t, k == steps ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE, x, y, 0);
                m.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
                watch.dispatchTouchEvent(m); m.recycle();
            }, k * 16L);
        }
    }

    /** Los directos no tienen comentarios sino chat: se abre el chat en directo debajo del vídeo, que sigue viéndose. */
    private boolean chatOpen;

    private void commentsTop(int top) {
        for (View v : new View[]{comments, commentsCover}) {
            if (v == null) continue;
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            if (lp.topMargin != top) { lp.topMargin = top; v.setLayoutParams(lp); }
        }
    }

    /** La página del chat es la de ordenador: sin esto se pinta a 980 puntos de ancho y encogida (letra diminuta).
     *  Con el ancho del móvil se ve a tamaño normal. */
    private void chatViewport(boolean chat) {
        WebSettings ws = comments.getSettings();
        ws.setUseWideViewPort(!chat);
        ws.setLoadWithOverviewMode(!chat);
        ws.setTextZoom(100);
    }

    private boolean chatShown;
    private final Runnable chatRevealR = this::revealChat;

    /** El chat se carga escondido (fuera de la pantalla, por abajo) y sube cuando ya está pintado: ni pantalla negra
     *  ni nada que tape el vídeo, que sigue en su sitio todo el rato. */
    private void openLiveChat(String id) {
        if (mode != Mode.EXPANDED) return;
        if (chatOpen && comments.getVisibility() == View.VISIBLE) return;
        chatOpen = true;
        chatShown = false;
        hideCommentsCover();
        comments.animate().cancel();
        comments.setTranslationY(Math.max(H, dp(1400)));
        commentsTop(Math.max(0, Math.round(playerBox.getY() + playerBox.getHeight())));
        chatViewport(true);
        comments.stopLoading();
        comments.loadUrl("https://www.youtube.com/live_chat?v=" + Uri.encode(id) + "&is_popout=1" + (Th.light ? "" : "&dark_theme=1"));
        comments.setVisibility(View.VISIBLE);
        DebugPanel.log("chat en directo: " + id);
        snack(I18n.t("Abriendo el chat…"), null, null, false);
        ui.removeCallbacks(chatRevealR);
        ui.postDelayed(chatRevealR, 5000);      // por si la página del chat no avisa de que ya está
    }

    private void revealChat() {
        ui.removeCallbacks(chatRevealR);
        if (!chatOpen || chatShown || comments.getVisibility() != View.VISIBLE) return;
        chatShown = true;
        hideSnackNow();
        comments.animate().cancel();
        comments.animate().translationY(0).setDuration(300).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    }

    private void openComments(String id, String lc, String q, boolean reply) {
        showCommentsCover();
        chatOpen = false;
        commentsTop(0);
        chatViewport(false);
        comments.stopLoading();
        comments.loadUrl(watchUrl(id, 0) + (lc.isEmpty() ? "" : "&lc=" + Uri.encode(lc)) + (q.isEmpty() ? "" : "&gq=" + Uri.encode(q))
                + (reply ? "&gr=1" : ""));
        comments.animate().cancel();
        comments.setTranslationY(0);
        comments.setVisibility(View.VISIBLE);
    }

    private void closeComments() {
        chatOpen = false;
        ui.removeCallbacks(chatRevealR);
        if (comments.getVisibility() != View.VISIBLE) return;
        if (commentsCover != null && commentsCover.getVisibility() == View.VISIBLE) {
            ui.removeCallbacks(commentsCoverTimeout);
            commentsCover.animate().cancel();
            commentsCover.animate().translationY(H > 0 ? H : dp(800)).setDuration(240).withEndAction(() -> commentsCover.setVisibility(View.GONE)).start();
        }
        comments.animate().cancel();
        comments.animate().translationY(H > 0 ? H : dp(800)).setDuration(260).setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> { comments.setVisibility(View.GONE); comments.loadUrl("about:blank"); }).start();
    }

    static String watchUrl(String id, int t) {
        // bpctr/has_verified: sin la pantalla de «este contenido puede ser inapropiado» (ya lo aceptas tú al abrirlo)
        return "https://m.youtube.com/watch?v=" + Uri.encode(id) + (t > 1 ? "&t=" + t + "s" : "") + "&bpctr=9999999999&has_verified=1";
    }

    /** Abre un vídeo elegido en la página de navegación, que se queda tal cual debajo. */
    private void openWatch(String id, int t) {
        if (chrome != null && mainPath != null && mainPath.startsWith("/results")) chrome.noteSearchVideo(id);
        if (id == null || id.isEmpty()) return;
        if (shorts) { shorts = false; shortsPlaying = false; shortsCover.setVisibility(View.GONE); watchId = ""; }
        if (fallback) endFallback(false);
        if (!id.equals(watchId)) {
            watchId = id;
            watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pauseAll()", null);
            watch.loadUrl(watchUrl(id, t));
        }
        openVideo(id, t);
    }

    /** Abre un Short en su capa (la página de navegación se queda quieta), con negro y ruedecilla mientras carga. */
    private void openShorts(String id) {
        if (id == null) return;
        if (mode != Mode.NONE) closePlayer();
        if (fallback) endFallback(true);
        shorts = true;
        shortsPlaying = false;
        watchId = "";
        if (!App.prefs.getBoolean("rotateShorts", false)) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        {
            String dd = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(new java.util.Date());
            int lim = App.prefs.getInt("shortsLimit", 0);
            if (lim > 0 && dd.equals(App.prefs.getString("shortsDay", "")) && App.prefs.getLong("shortsMs", 0) >= lim * 60000L)
                ui.post(() -> { closeShorts(); appSnack(I18n.t("Hoy ya has llegado a tu límite del feed de Shorts")); });
        }
        watchPath = "/shorts/" + id;
        watch.animate().cancel();
        watch.loadUrl("https://m.youtube.com/shorts/" + Uri.encode(id));
        if (!id.isEmpty()) loadThumbInto(shortsThumb, id, "oardefault", "oar2", "hq720", "hqdefault");
        freezeWatchSize(true);
        shortsVr[2] = 0;
        shortsCast.setVisibility(View.VISIBLE);
        watch.setVisibility(View.VISIBLE);
        watchShown = true;
        shortsCover.animate().cancel();
        shortsCover.setAlpha(1f);
        shortsCover.setVisibility(View.VISIBLE);
        ui.removeCallbacks(shortsCoverTimeout);
        ui.postDelayed(shortsCoverTimeout, 12000);
        // sube desde abajo, como un vídeo
        watch.setTranslationY(H);
        shortsCover.setTranslationY(H);
        PathInterpolator ease = new PathInterpolator(0.2f, 0f, 0f, 1f);
        watch.animate().translationY(0).setDuration(320).setInterpolator(ease).start();
        shortsCover.animate().translationY(0).setDuration(320).setInterpolator(ease).start();
        onPlaybackChanged();
    }

    /** Al pasar a otro Short: si tarda en empezar, se ve su miniatura en vez del negro. */
    private void onShortChanged(String path) {
        String nid = path.replaceFirst("^/shorts/", "").replaceAll("[/?#].*$", "");
        ui.postDelayed(() -> {
            if (!shorts || inPip || shortsPlaying || !path.equals(shortsPath) || shortsCover.getVisibility() == View.VISIBLE) return;
            loadThumbInto(shortsThumb, nid, "oardefault", "oar2", "hq720", "hqdefault");
            shortsCover.animate().cancel();
            shortsCover.setTranslationY(0);
            shortsCover.setAlpha(0f);
            shortsCover.setVisibility(View.VISIBLE);
            shortsCover.animate().alpha(1f).setDuration(120).start();
            ui.removeCallbacks(shortsCoverTimeout);
            ui.postDelayed(shortsCoverTimeout, 6000);
        }, 250);
    }

    private void hideShortsCover() {
        ui.removeCallbacks(shortsCoverTimeout);
        if (shortsCover.getVisibility() != View.VISIBLE) return;
        shortsCover.animate().cancel();
        shortsCover.animate().alpha(0f).setDuration(220).withEndAction(() -> shortsCover.setVisibility(View.GONE)).start();
    }

    private void closeShorts() {
        if (!shorts) return;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        shortsDl.setVisibility(View.GONE);
        shortsCast.setVisibility(View.GONE);
        freezeWatchSize(false);
        watch.setScaleX(1f); watch.setScaleY(1f); watch.setTranslationX(0);
        shorts = false;
        shortsPlaying = false;
        ui.removeCallbacks(shortsCoverTimeout);
        watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pauseAll()", null);
        AccelerateInterpolator acc = new AccelerateInterpolator();
        shortsCover.animate().cancel();
        if (shortsCover.getVisibility() == View.VISIBLE)
            shortsCover.animate().translationY(H).setDuration(260).setInterpolator(acc).withEndAction(() -> shortsCover.setVisibility(View.GONE)).start();
        watch.animate().cancel();
        watch.animate().translationY(H).setDuration(260).setInterpolator(acc).withEndAction(() -> {
            if (shorts) return;
            watch.setVisibility(View.INVISIBLE);
            watchShown = false;
            if (mode == Mode.NONE && !fallback) { watchBlank(); watchId = ""; watchPath = ""; }
        }).start();
        onPlaybackChanged();
    }

    private void hideWatchLayer(boolean animate) {
        if (watch.getVisibility() != View.VISIBLE) { watchShown = false; return; }
        if (animate) {
            watch.animate().translationY(H).setDuration(280).setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> { watch.setVisibility(View.INVISIBLE); watchShown = false; }).start();
        } else {
            watch.setTranslationY(H);
            watch.setVisibility(View.INVISIBLE);
            watchShown = false;
        }
    }

    private void applyLayoutKeepFrac() {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) playerBox.getLayoutParams();
        lp.width = W;
        lp.height = Math.round(expH());
        lp.gravity = Gravity.TOP | Gravity.START;
        playerBox.setLayoutParams(lp);
        applyFrac(frac);
    }

    /** Vídeos vistos en esta sesión, para el botón «anterior». */
    private final java.util.ArrayDeque<String> prevIds = new java.util.ArrayDeque<>();
    private boolean goingBack;

    /** Anterior: si llevas más de 5 s, vuelve al principio; si no, al vídeo de antes. */
    private void playPrev() {
        if (curTime() > 5 || prevIds.isEmpty()) { seekTo(0); return; }
        String p = prevIds.pop();
        goingBack = true;
        if (mode == Mode.EXPANDED || mode == Mode.FULL) {
            watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.go(" + FilterEngine.json(p) + ")", null);
            loadInPlayer(p, 0);
        } else openWatch(p, 0);
        goingBack = false;
    }

    private void loadInPlayer(String id, int t) {
        hideGate();
        if (!id.equals(curId) && !curId.isEmpty() && !goingBack) { prevIds.push(curId); while (prevIds.size() > 50) prevIds.removeLast(); }
        if (!id.equals(curId)) { expHpx = 0; directTried = false; watchEngTried = false; deskEngTried = false; }
        if (!id.equals(curId) && !curId.isEmpty()) savePos();
        curId = id;
        // con la tele conectada, el vídeo nuevo sustituye al que se estaba emitiendo
        if (casting && cast != null && cast.connected()) {
            if (!id.equals(cast.castingVid())) cast.send(id, "", "", Math.max(0, t));
            loadCastThumb(id);
        }
        segs.clear();
        seek.setSegments(null);
        hideSkip();
        sbSpec = "";
        resumeChecked = false;
        pLive = false;
        pLiveDvr = true;
        liveBehind = false;
        liveHeadPrev = -1; liveHeadCnt = 0;
        resumeAt = t > 0 ? -1 : savedPos(id);
        fetchSegments(id);
        pT = t; pD = 0; pLf = 0; pPlaying = true; pSt = -1; pAt = SystemClock.uptimeMillis();
        endedHandled = false;
        loopOn = false;
        upNextCancelled = false;
        errHandled = false;
        seek.setProgress(0);
        seek.setBuffered(0);
        spinner.setVisibility(View.GONE);
        // mientras carga: la miniatura del vídeo (oscurecida) y la ruedecilla
        if (!id.equals(loadThumb.getTag())) loadThumbInto(loadThumb, id, "maxresdefault", "sddefault", "hqdefault");
        loadCover.animate().cancel();
        loadCover.setAlpha(1f);
        loadCover.setVisibility(View.VISIBLE);
        ui.removeCallbacks(coverTimeout);
        ui.postDelayed(coverTimeout, 15000);
        boolean wasDirect = directMode || watchEng || deskEng;
        if (deskEng) setPlayerUa(false);
        watchEng = false;
        deskEng = false;
        if (revealed) { revealed = false; ctrl.setVisibility(View.VISIBLE); }
        ui.removeCallbacks(engineWatchdog);
        directMode = false;
        directLive = false;
        if (!wasDirect && playerReady && player.getUrl() != null && player.getUrl().contains("youtube.com/embed/")) {
            player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.load(" + FilterEngine.json(id) + "," + t + ")", null);
        } else {
            // la página del reproductor de YouTube, cargada directamente (sin página intermedia)
            playerReady = false;
            player.onResume();
            Map<String, String> hd = new HashMap<>();
            hd.put("Referer", "https://m.youtube.com/");
            player.loadUrl(embedUrl(id, t), hd);
        }
        if (ccOn) ui.postDelayed(() -> player.evaluateJavascript("window.__garbiCtl&&(__garbiCtl.ccTr&&__garbiCtl.ccTr(" + App.prefs.getBoolean("capTranslate", true) + "),__garbiCtl.cc(true))", null), 2500);
    }

    private final Runnable coverTimeout = this::hideCover;

    private void hideCover() {
        ui.removeCallbacks(coverTimeout);
        if (loadCover.getVisibility() != View.VISIBLE) return;
        loadCover.animate().cancel();
        loadCover.animate().alpha(0f).setDuration(280).withEndAction(() -> loadCover.setVisibility(View.GONE)).start();
    }

    /** Minimiza (arrastrar hacia abajo, atrás, flecha): el vídeo se encoge a la ventanita flotante. */
    private void minimize(boolean unused) {
        if (mode == Mode.FULL) { exitFull(); return; }
        if (mode != Mode.EXPANDED) return;
        if (gate != null) { closePlayer(); return; }       // con el aviso de «inicia sesión» no hay nada que dejar en ventanita
        if (enterAnim != null) enterAnim.cancel();
        mode = Mode.MINI;
        showCtrl(false);
        upNext.setVisibility(View.GONE);
        animateFrac(1f, 320, () -> { applyFrac(1f); updatePip(); });
    }

    /** Amplía desde la ventanita: vuelve la página del vídeo y el vídeo crece. */
    private void expand() {
        if (mode != Mode.MINI) return;
        mode = Mode.EXPANDED;
        miniOverlay.setVisibility(View.GONE);
        miniCtrl.setVisibility(View.GONE);
        // la página del vídeo sigue cargada: solo vuelve a subir (si cambió de vídeo, se pone al día)
        if (!curId.equals(watchId)) { watchId = curId; watch.loadUrl(watchUrl(curId, 0)); }
        watch.setVisibility(View.VISIBLE);
        animateFrac(0f, 340, () -> { dragMx = Float.NaN; updatePip(); });
    }

    private void closePlayer() {
        hideWatchSkel();
        hideGate();
        if (fracAnim != null) fracAnim.cancel();
        if (mode == Mode.NONE) return;
        if (casting) {   // quitar el reproductor = dejar de emitir en la tele
            exitCastMode(false);
            if (cast != null) { String dn = cast.deviceName(); cast.stop(); snack(I18n.t("Has dejado de enviar a ") + dn, null, null, false); }
        }
        savePos();
        hideSkip();
        if (enterAnim != null) enterAnim.cancel();
        player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null);
        Mode was = mode;
        mode = Mode.NONE;
        audioOnly = false;
        hidePill();
        miniOverlay.setVisibility(View.GONE);
        upNext.setVisibility(View.GONE);
        if (was == Mode.FULL) exitFullLayout();
        if (!shorts) hideWatchLayer(was == Mode.EXPANDED || was == Mode.FULL);
        playerBox.animate().scaleX(playerBox.getScaleX() * 0.85f).scaleY(playerBox.getScaleY() * 0.85f).alpha(0f)
                .setDuration(200).withEndAction(() -> {
                    playerBox.setVisibility(View.GONE);
                    playerBox.setAlpha(1f);
                    loadCover.setVisibility(View.GONE);
                    player.loadUrl("about:blank");
                    playerReady = false;
                    curId = "";
                    dragMx = Float.NaN;
                    if (mode == Mode.NONE && !fallback && !shorts) { watchBlank(); watchId = ""; }
                }).start();
        pPlaying = false;
        onPlaybackChanged();
    }

    // ---- pantalla completa (girar el móvil o botón)

    private void enterFull() {
        if (mode == Mode.NONE || mode == Mode.FULL) return;
        if (mode == Mode.MINI) { expand(); }
        lockedPortraitAfterFull = false;
        orientListener.disable();
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    private void exitFull() {
        lockedPortraitAfterFull = true;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if (orientListener.canDetectOrientation()) orientListener.enable();
    }

    // ---- zoom de la imagen (solo en pantalla completa)
    private float zoomS = 1f, zoomX, zoomY;

    private void applyZoom() {
        float mx = (zoomS - 1f) * playerBox.getWidth() / 2f, my = (zoomS - 1f) * playerBox.getHeight() / 2f;
        zoomX = clamp(zoomX, -mx, mx);      // sin dejar huecos negros en los bordes
        zoomY = clamp(zoomY, -my, my);
        player.setScaleX(zoomS); player.setScaleY(zoomS);
        player.setTranslationX(zoomX); player.setTranslationY(zoomY);
    }

    private void resetZoom() {
        if (zoomS == 1f && zoomX == 0 && zoomY == 0) return;
        zoomS = 1f; zoomX = 0; zoomY = 0;
        player.animate().scaleX(1f).scaleY(1f).translationX(0).translationY(0).setDuration(160).start();
    }

    private void goFullLayout() {
        resetZoom();
        mode = Mode.FULL;
        immersive(true);
        btnFull.setImageResource(R.drawable.ic_fullscreen_exit);
        miniOverlay.setVisibility(View.GONE);
        applyLayout();
        playerBox.setAlpha(0.6f);
        playerBox.animate().alpha(1f).setDuration(220).start();
    }

    private void exitFullLayout() {
        resetZoom();
        immersive(false);
        android.view.WindowManager.LayoutParams wl = getWindow().getAttributes();
        wl.screenBrightness = -1f;
        getWindow().setAttributes(wl);
        btnFull.setImageResource(R.drawable.ic_fullscreen);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (inPip) return;
        boolean land = c.orientation == Configuration.ORIENTATION_LANDSCAPE;
        root.post(() -> {
            W = root.getWidth();
            H = root.getHeight();
            if (shorts) freezeWatchSize(true);
            if (land && (mode == Mode.EXPANDED || mode == Mode.FULL)) goFullLayout();
            else if (!land && mode == Mode.FULL) {
                mode = Mode.EXPANDED;
                exitFullLayout();
                applyLayout();
            } else applyLayout();
        });
    }

    // ======================================================================== controles del reproductor

    private void setupPlayerControls() {
        btnPlay.setOnClickListener(v -> {
            if (pSt == 0) { seekTo(0); play(); } else toggle();
            btnPlay.setScaleX(0.75f); btnPlay.setScaleY(0.75f);
            btnPlay.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new OvershootInterpolator(3f)).start();
            bumpCtrl();
        });
        findViewById(R.id.btnDown).setOnClickListener(v -> minimize(true));
        btnFull.setOnClickListener(v -> { if (mode == Mode.FULL) exitFull(); else enterFull(); });
        btnCc.setOnClickListener(v -> { setCc(!ccOn); bumpCtrl(); });
        findViewById(R.id.btnSettings).setOnClickListener(v -> openSettings());
        findViewById(R.id.btnNext).setOnClickListener(v -> playNext());
        findViewById(R.id.btnBack10).setOnClickListener(v -> playPrev());
        ImageButton btnAuto = findViewById(R.id.btnAuto);
        btnAuto.setImageResource(autoplayNext ? R.drawable.ic_autoplay_on : R.drawable.ic_autoplay_off);
        btnAuto.setOnClickListener(v -> {
            setAutoplay(!autoplayNext);
            btnAuto.setImageResource(autoplayNext ? R.drawable.ic_autoplay_on : R.drawable.ic_autoplay_off);
            snack(autoplayNext ? I18n.t("La reproducción automática está activada") : I18n.t("La reproducción automática está desactivada"), null, null, false);
            ui.removeCallbacks(hideCtrlR);
            if (pPlaying && ctrlHideMs() > 0) ui.postDelayed(hideCtrlR, ctrlHideMs());
        });
        findViewById(R.id.upNextCancel).setOnClickListener(v -> { upNextCancelled = true; fade(upNext, false); showCtrl(true); });
        seek.setListener(new YtSeekBar.Listener() {
            @Override public void onScrubStart() {
                ui.removeCallbacks(hideCtrlR);
                scrubBox.setVisibility(View.VISIBLE);
                scrubThumb.setVisibility(sbSpec.isEmpty() ? View.GONE : View.VISIBLE);
                scrubThumb.setImageDrawable(null);
            }
            @Override public void onScrub(float f) {
                scrubTime.setText(fmtTime(f * pD) + " / " + fmtTime(pD));
                showThumb(f * pD);
            }
            @Override public void onScrubEnd(float f) {
                scrubBox.setVisibility(View.GONE);
                thumbWant = "";
                seekTo(f * pD);
                bumpCtrl();
            }
        });
        // mini
        miniPlay.setOnClickListener(v -> { toggle(); bumpMiniCtrl(); });
        findViewById(R.id.miniExpand).setOnClickListener(v -> expand());
        findViewById(R.id.miniClose).setOnClickListener(v -> closePlayer());
        findViewById(R.id.miniAudio).setOnClickListener(v -> setAudioOnly(true));
        findViewById(R.id.miniNext).setOnClickListener(v -> { playNext(); bumpMiniCtrl(); });
        pillPlay.setOnClickListener(v -> toggle());
        findViewById(R.id.pillVideo).setOnClickListener(v -> setAudioOnly(false));
        findViewById(R.id.pillClose).setOnClickListener(v -> closePlayer());
        dim.setOnClickListener(v -> closeSettings());
    }

    private void showCtrl(boolean show) {
        ui.removeCallbacks(hideCtrlR);
        if (revealed || locked) show = false;
        if (show && (mode == Mode.EXPANDED || mode == Mode.FULL) && !inPip) {
            fade(ctrl, true);
            seek.setInteractive(true);
            if (pPlaying && ctrlHideMs() > 0) ui.postDelayed(hideCtrlR, ctrlHideMs());
        } else {
            fade(ctrl, false);
            seek.setInteractive(false);
        }
    }

    private void bumpCtrl() {
        ui.removeCallbacks(hideCtrlR);
        if (pPlaying && ctrlHideMs() > 0) ui.postDelayed(hideCtrlR, ctrlHideMs());
    }

    private void bumpMiniCtrl() {
        ui.removeCallbacks(hideMiniCtrlR);
        ui.postDelayed(hideMiniCtrlR, 2500);
    }

    private void seekTo(double t) {
        t = Math.max(0, pD > 0 ? Math.min(t, pD - 0.5) : t);
        pT = t;
        pAt = SystemClock.uptimeMillis();
        if (casting) { cast.seek(t); updateTime(); return; }
        if (pLive && !pLiveDvr) { noDvrMsg(); return; }
        if (pLive) { liveBehind = t < pD - 12; liveHeadCnt = -3; }
        player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.seek(" + t + ")", null);
        updateTime();
    }

    private void setRate(double r) {
        player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.rate(" + r + ")", null);
    }

    private void setCc(boolean on) {
        ccOn = on;
        btnCc.setAlpha(on ? 1f : 0.55f);
        player.evaluateJavascript("window.__garbiCtl&&(__garbiCtl.ccTr&&__garbiCtl.ccTr(" + App.prefs.getBoolean("capTranslate", true) + "),__garbiCtl.cc(" + on + ",true))", null);
        snack(on ? I18n.t("Subtítulos activados") : I18n.t("Subtítulos desactivados"), null, null, false);
    }

    private double curTime() {
        double t = pT;
        if (pPlaying && pSt == 1) t += (SystemClock.uptimeMillis() - pAt) / 1000.0 * pRate;
        return pD > 0 ? Math.min(t, pD) : t;
    }

    private void updateTime() {
        if (mode == Mode.NONE || pD <= 0) return;
        double t = curTime();
        if (!seek.isScrubbing()) seek.setProgress((float) (t / pD));
        seek.setLocked(pLive && !pLiveDvr, this::noDvrMsg);
        if (pLive) {
            // directo: azul si vas por detrás, rojo si vas al ritmo de la emisión
            // estable: pasa a «por detrás» solo si retrocedes (o llevas mucho rato en pausa) y vuelve con «Ir al directo»
            double dif = pD - t;
            if (liveHeadCnt >= 2) liveBehind = liveHeadPrev == 0;          // dato de YouTube, confirmado dos veces seguidas
            else if (liveHeadCnt == 0 && liveHeadPrev < 0) { if (dif > 45) liveBehind = true; else if (dif < 6) liveBehind = false; }
            boolean behind = liveBehind;
            seek.setPlayedColor(behind ? 0xFF3EA6FF : 0xFFFF0000);
            if (liveBtn.getVisibility() != View.VISIBLE || behind != liveShownBehind) {
                liveShownBehind = behind;
                android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
                dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                dot.setColor(behind ? 0xFFFF0000 : 0xFFFF0000);
                int sz = (int) dp(behind ? 10 : 8);
                dot.setSize(sz, sz);
                liveBtn.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
                liveBtn.setText(behind ? I18n.t("Ir al directo") : I18n.t("En directo"));
                android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
                pill.setCornerRadius(dp(14));
                pill.setColor(behind ? 0x99000000 : 0x00000000);
                liveBtn.setBackground(pill);
                liveBtn.setClickable(behind);
                liveBtn.setVisibility(View.VISIBLE);
            }
            if (timeText.getVisibility() != View.GONE) timeText.setVisibility(View.GONE);
        } else {
            seek.setPlayedColor(0xE6FFFFFF);
            if (liveBtn.getVisibility() != View.GONE) liveBtn.setVisibility(View.GONE);
            if (timeText.getVisibility() != View.VISIBLE) timeText.setVisibility(View.VISIBLE);
            if (ctrl.getVisibility() == View.VISIBLE) timeText.setText(fmtTime(t) + " / " + fmtTime(pD));
        }
    }

    /** «Ir al directo»: salta al punto más reciente de la emisión. */
    private void goLive() {
        if (!pLive) return;
        liveBehind = false;
        liveHeadCnt = -3;
        player.evaluateJavascript("window.__garbiCtl&&(__garbiCtl.live?__garbiCtl.live():__garbiCtl.seek(1e9))", null);
        pT = pD;
        pAt = SystemClock.uptimeMillis();
        updateTime();
        showCtrl(true);
    }

    String dbgNext() { return "actual=" + curId + " siguiente=" + nextId + " autoplay=" + autoplayNext; }

    // vídeo abierto desde una lista de reproducción (…&list=…): la página del vídeo lo pregunta para seguir esa lista
    private volatile String listVid = "", listId = "";
    private volatile String seqVid = "", seqSp = "", seqP = "", diagVid = "", diagStr = "";
    private volatile String nextVid = "", nextJson = "";
    void noteList(String vid, String list) { listVid = vid == null ? "" : vid; listId = list == null ? "" : list; }

    private String nextFor = "";
    private int nextWait = 0;
    private void playNext() {
        // el siguiente tiene que ser el de ESTE vídeo (no uno que quedara del anterior); si la página aún lo está
        // preguntando a YouTube, se espera un momento en vez de coger uno cualquiera
        String n = curId.equals(nextFor) ? nextId : "";
        if (n == null || n.isEmpty()) {
            if (nextWait < 7 && !curId.isEmpty()) { nextWait++; final String c = curId; ui.postDelayed(() -> { if (c.equals(curId)) playNext(); }, 450); return; }
            nextWait = 0;
            snack(I18n.t("No hay siguiente vídeo"), null, null, false); return;
        }
        nextWait = 0;
        upNext.setVisibility(View.GONE);
        nextId = "";
        // la página del vídeo apunta que este lo pone la app (no lo has elegido tú): así no abre un Mix por su cuenta
        watch.evaluateJavascript("try{sessionStorage.setItem('garbiAuto'," + FilterEngine.json(n) + ")}catch(e){}", null);
        if ((mode == Mode.EXPANDED || mode == Mode.FULL) && watchPath.startsWith("/watch")) {
            // en la página del vídeo (así cambian también la descripción y los comentarios)
            watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.go(" + FilterEngine.json(n) + ")", null);
        } else {
            loadInPlayer(n, 0);
            watchId = n;
            watch.loadUrl(watchUrl(n, 0));   // al día por detrás, para ampliar sin esperas
        }
    }

    private boolean loopOn;      // repetir el vídeo entero (se apaga al abrir otro)
    private long loopAt;

    private void onEnded() {
        if (rec != null) return;   // grabando para descargar: no pasar al siguiente
        if (loopOn && !pLive && mode != Mode.NONE) {
            long nowMs = SystemClock.uptimeMillis();
            if (nowMs - loopAt < 2000) return;      // ya se ha mandado volver al principio: se espera a que arranque
            loopAt = nowMs;
            player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.seekPlay(0)", null); pT = 0; pAt = nowMs; return;
        }
        if (endedHandled) return;
        endedHandled = true;
        btnPlay.setImageResource(R.drawable.ic_replay);
        if (!autoplayNext || nextId.isEmpty() || upNextCancelled) { showCtrl(true); return; }
        if (mode == Mode.MINI || audioOnly || inPip || !started) { playNext(); return; }
        // cuenta atrás "Siguiente vídeo en 5"
        showCtrl(false);
        upNext.setVisibility(View.VISIBLE);
        upNext.setAlpha(0f);
        upNext.animate().alpha(1f).setDuration(200).start();
        final int[] n = {5};
        Runnable r = new Runnable() {
            @Override public void run() {
                if (upNextCancelled || upNext.getVisibility() != View.VISIBLE) return;
                if (n[0] <= 0) { playNext(); return; }
                upNextText.setText(I18n.t("Siguiente vídeo en ") + n[0]);
                n[0]--;
                ui.postDelayed(this, 1000);
            }
        };
        r.run();
    }

    // ---- gestos en el reproductor grande: tocar, doble toque ±10 s, mantener = 2x (con otro dedo, 4x), arrastrar abajo = minimizar, arriba = pantalla completa

    private long seekAccumUntil;

    @SuppressLint("ClickableViewAccessibility")
    private void setupPlayerGestures() {
        final float slop = ViewConfiguration.get(this).getScaledTouchSlop();
        GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapUp(MotionEvent e) {
                if (SystemClock.uptimeMillis() < seekAccumUntil) { doubleSeek(e, true); return true; }
                return false;
            }

            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (SystemClock.uptimeMillis() < seekAccumUntil) return true;
                if (mode == Mode.MINI) return true;
                showCtrl(ctrl.getVisibility() != View.VISIBLE);
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                float x = e.getX(), w = playerBox.getWidth();
                if (x > w * 0.35f && x < w * 0.65f) { toggle(); return true; }   // centro: pausa
                doubleSeek(e, SystemClock.uptimeMillis() < seekAccumUntil);
                return true;
            }

            @Override public void onLongPress(MotionEvent e) {
                if (dragging != 0 || pSt != 1) return;
                longPressing = true;
                setRate(2);
                speedPill.setText("2×  ›››");
                speedPill.setVisibility(View.VISIBLE);
                speedPill.setAlpha(0f);
                speedPill.setTranslationY(-dp(10));
                speedPill.animate().alpha(1f).translationY(0).setDuration(200).start();
                playerTouch.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            }
        });
        final float[] start = new float[2];
        final VelocityTracker[] vt = new VelocityTracker[1];
        // pellizco en pantalla completa: zoom libre de la imagen (hasta ×5), que se mueve con los dos dedos
        final ScaleGestureDetector pinch = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            float lx, ly;
            @Override public boolean onScaleBegin(ScaleGestureDetector d) { lx = d.getFocusX(); ly = d.getFocusY(); return mode == Mode.FULL; }
            @Override public boolean onScale(ScaleGestureDetector d) {
                float w = playerBox.getWidth(), h = playerBox.getHeight(), cx = w / 2f, cy = h / 2f;
                float ns = clamp(zoomS * d.getScaleFactor(), 1f, 5f), k = ns / zoomS;
                float fx = d.getFocusX(), fy = d.getFocusY();
                // el punto que hay entre los dedos se queda quieto, y además la imagen sigue el arrastre
                zoomX = fx - cx - (lx - cx - zoomX) * k;
                zoomY = fy - cy - (ly - cy - zoomY) * k;
                lx = fx; ly = fy;
                zoomS = ns;
                applyZoom();
                return true;
            }
            @Override public void onScaleEnd(ScaleGestureDetector d) {
                if (zoomS < 1.06f) resetZoom();
                else snack(I18n.t("Zoom ×") + String.format(Locale.ROOT, "%.1f", zoomS).replace('.', ',') + I18n.t(" · junta los dedos para quitarlo"), null, null, false);
            }
        });
        playerTouch.setOnTouchListener((v, e) -> {
            if (mode == Mode.MINI || mode == Mode.NONE) return false;
            if (revealed) return false;   // los toques van a la página de YouTube (aceptar el aviso)
            // manteniendo pulsado (2×): un segundo dedo lo pone a 4×; al levantarlo vuelve a 2×
            if (longPressing && e.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) {
                setRate(4);
                speedPill.setText("4×  ››››››");
                playerTouch.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                return true;
            }
            if (longPressing && e.getActionMasked() == MotionEvent.ACTION_POINTER_UP) {
                if (e.getPointerCount() - 1 <= 1) { setRate(2); speedPill.setText("2×  ›››"); }
                return true;
            }
            if (longPressing && e.getActionMasked() == MotionEvent.ACTION_MOVE) return true;
            pinch.onTouchEvent(e);
            if (mode == Mode.FULL && (e.getPointerCount() > 1 || pinch.isInProgress())) {
                if (dragging == 2) endSwipeSeek(false);
                if (dragging != 0) { dragging = 0; hideGest(); }
                MotionEvent c = MotionEvent.obtain(e);
                c.setAction(MotionEvent.ACTION_CANCEL);
                gd.onTouchEvent(c);
                c.recycle();
                return true;
            }
            if (vt[0] == null) vt[0] = VelocityTracker.obtain();
            vt[0].addMovement(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    start[0] = e.getRawX(); start[1] = e.getRawY();
                    dragging = 0;
                    gestKind = 0;
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - start[0], dy = e.getRawY() - start[1];
                    // deslizar en horizontal: avanzar o retroceder con precisión, viendo el minuto al que vas
                    if (dragging == 0 && !longPressing && Math.abs(dx) > slop * 2f && Math.abs(dx) > Math.abs(dy) * 1.6f
                            && pD > 0 && !(pLive && !pLiveDvr) && App.prefs.getBoolean("swipeSeek", true)) {
                        dragging = 2;
                        swipeBase = curTime();
                        swipeX0 = e.getRawX();
                        MotionEvent c = MotionEvent.obtain(e);
                        c.setAction(MotionEvent.ACTION_CANCEL);
                        gd.onTouchEvent(c);
                        c.recycle();
                        showCtrl(false);
                        scrubBox.setVisibility(View.VISIBLE);
                        scrubThumb.setVisibility(sbSpec.isEmpty() ? View.GONE : View.VISIBLE);
                        scrubThumb.setImageDrawable(null);
                    }
                    if (dragging == 2) { moveSwipeSeek(e.getRawX()); return true; }
                    if (dragging == 0 && !longPressing && Math.abs(dy) > slop * 1.5f && Math.abs(dy) > Math.abs(dx)) {
                        dragging = dy > 0 ? 1 : -1;
                        if (mode == Mode.FULL) {
                            float fx = e.getX() / Math.max(1, playerBox.getWidth());
                            gestKind = fx < 0.4f ? 1 : fx > 0.6f ? 2 : 0;   // 1 brillo · 2 volumen · 0 salir
                            if (gestKind != 0) beginGest(gestKind);
                        }
                        MotionEvent c = MotionEvent.obtain(e);
                        c.setAction(MotionEvent.ACTION_CANCEL);
                        gd.onTouchEvent(c);
                        c.recycle();
                        showCtrl(false);
                    }
                    if (dragging == 1 && mode == Mode.EXPANDED) {
                        // el vídeo sigue al dedo y se va encogiendo
                        float[] r = miniRect();
                        float dist = Math.max(1, r[1] - y0);
                        applyFrac(clamp(dy / dist, 0f, 1f));
                    } else if (dragging != 0 && mode == Mode.FULL && gestKind != 0) {
                        moveGest(-dy / Math.max(1f, playerBox.getHeight() * 0.7f));
                    } else if (dragging != 0 && mode == Mode.FULL) {
                        playerBox.setTranslationY(dy * 0.25f);
                    } else if (dragging == -1 && mode == Mode.EXPANDED) {
                        playerBox.setTranslationY(y0 + dy * 0.15f);
                    }
                    if (dragging != 0) return true;
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (longPressing) {
                        longPressing = false;
                        setRate(pRateUser);
                        speedPill.animate().alpha(0f).setDuration(150).withEndAction(() -> speedPill.setVisibility(View.GONE)).start();
                    }
                    if (dragging == 2) {
                        endSwipeSeek(e.getActionMasked() == MotionEvent.ACTION_UP);
                        dragging = 0;
                        if (vt[0] != null) { vt[0].recycle(); vt[0] = null; }
                        return true;
                    }
                    if (dragging != 0) {
                        vt[0].computeCurrentVelocity(1000);
                        float vy = vt[0].getYVelocity();
                        float dy = e.getRawY() - start[1];
                        int d = dragging;
                        dragging = 0;
                        vt[0].recycle();
                        vt[0] = null;
                        if (mode == Mode.EXPANDED && d == 1) {
                            if (frac > 0.3f || vy > dp(900)) minimize(true);
                            else animateFrac(0f, 220, null);
                        } else if (mode == Mode.EXPANDED && d == -1) {
                            playerBox.animate().translationY(y0).setDuration(200).start();
                            if (dy < -dp(60)) enterFull();
                        } else if (mode == Mode.FULL && gestKind != 0) {
                            gestKind = 0;
                            hideGest();
                        } else if (mode == Mode.FULL) {
                            playerBox.animate().translationY(0).setDuration(200).start();
                            if (Math.abs(dy) > dp(70)) exitFull();
                        }
                        return true;
                    }
                    if (vt[0] != null) { vt[0].recycle(); vt[0] = null; }
                    break;
                }
            }
            gd.onTouchEvent(e);
            return true;
        });
    }

    // ---- deslizar en horizontal sobre el vídeo para buscar
    private double swipeBase, swipeTarget;
    private float swipeX0;

    private void moveSwipeSeek(float x) {
        // todo el ancho de la pantalla equivale a un tramo corto (más largo en vídeos largos), para poder afinar
        double span = pD < 600 ? 60 : pD < 3600 ? 120 : 240;
        double d = (x - swipeX0) / Math.max(1f, playerBox.getWidth()) * span;
        swipeTarget = Math.max(0, Math.min(pD - 1, swipeBase + d));
        double real = swipeTarget - swipeBase;
        long rs = Math.round(Math.abs(real));
        scrubTime.setText(fmtTime(swipeTarget) + "   " + (real >= 0 ? "+" : "−") + (rs >= 60 ? (rs / 60) + ":" + (rs % 60 < 10 ? "0" : "") + (rs % 60) : rs + " s"));
        showThumb(swipeTarget);
    }

    private void endSwipeSeek(boolean apply) {
        scrubBox.setVisibility(View.GONE);
        thumbWant = "";
        if (apply && Math.abs(swipeTarget - swipeBase) >= 1) seekTo(swipeTarget);
    }

    private int dragging, gestKind;
    private double pRateUser = 1;
    private float gestStart;

    // ---- brillo (izquierda) y volumen (derecha) deslizando, en pantalla completa
    private void beginGest(int kind) {
        if (kind == 1) {
            float b = getWindow().getAttributes().screenBrightness;
            if (b < 0) {
                try { b = android.provider.Settings.System.getInt(getContentResolver(), android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f; }
                catch (Exception ex) { b = 0.5f; }
            }
            gestStart = b;
            gestIcon.setImageResource(R.drawable.ic_brightness);
        } else {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            gestStart = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) / (float) am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
            gestIcon.setImageResource(R.drawable.ic_volume);
        }
        gestBar.setProgress((int) (gestStart * 100));
        ui.removeCallbacks(hideGestR);
        gestInd.animate().cancel();
        gestInd.setVisibility(View.VISIBLE);
        gestInd.setAlpha(0f);
        gestInd.animate().alpha(1f).setDuration(150).start();
    }

    private void moveGest(float delta) {
        float v = clamp(gestStart + delta, 0f, 1f);
        if (gestKind == 1) {
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.01f, v);
            getWindow().setAttributes(lp);
        } else if (gestKind == 2) {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
            am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, Math.round(v * max), 0);
        }
        gestBar.setProgress((int) (v * 100));
    }

    private final Runnable hideGestR = () -> gestInd.animate().alpha(0f).setDuration(220).withEndAction(() -> gestInd.setVisibility(View.GONE)).start();

    private void hideGest() { ui.removeCallbacks(hideGestR); ui.postDelayed(hideGestR, 500); }

    /** Cuánto tardan en esconderse los controles del reproductor (0 = nunca). */
    static long ctrlHideMs() { return App.prefs.getLong("ctrlHide", 3000); }

    private void doubleSeek(MotionEvent e, boolean accumulate) {
        float w = playerBox.getWidth();
        boolean right = e.getX() > w / 2f;
        ripple.show(right, e.getX(), e.getY(), accumulate);
        int sec = App.prefs.getInt("dtSeek", 10);
        seekTo(curTime() + (right ? sec : -sec));
        seekAccumUntil = SystemClock.uptimeMillis() + 700;
        showCtrl(false);
    }

    // ---- gestos en la ventanita: tocar = controles, doble toque = ampliar, arrastrar, pellizcar, lanzar fuera = cerrar

    @SuppressLint("ClickableViewAccessibility")
    private void setupMiniGestures() {
        final float slop = ViewConfiguration.get(this).getScaledTouchSlop();
        final float[] st = new float[4];
        final boolean[] moved = {false};
        final VelocityTracker[] vt = new VelocityTracker[1];
        ScaleGestureDetector sgd = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                miniW *= d.getScaleFactor();
                float base = Math.min(W, H);
                miniW = clamp(miniW, base * 0.34f, base * 0.85f);
                dragMx = Float.NaN;
                moved[0] = true;
                applyFrac(1f);
                return true;
            }
        });
        GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            // como en la app: un toque amplía; mantener pulsado enseña todos los botones
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (miniCtrl.getVisibility() == View.VISIBLE) { fade(miniCtrl, false); return true; }
                expand();
                return true;
            }
            @Override public void onLongPress(MotionEvent e) {
                if (miniCtrl.getVisibility() != View.VISIBLE) { fade(miniCtrl, true); bumpMiniCtrl(); }
            }
            @Override public boolean onDoubleTap(MotionEvent e) { expand(); return true; }
        });
        miniTouch.setOnTouchListener((v, e) -> {
            sgd.onTouchEvent(e);
            if (vt[0] == null) vt[0] = VelocityTracker.obtain();
            vt[0].addMovement(e);
            float[] r = miniRect();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    st[0] = e.getRawX(); st[1] = e.getRawY();
                    st[2] = r[0]; st[3] = r[1];
                    moved[0] = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (sgd.isInProgress() || e.getPointerCount() > 1) return true;
                    float dx = e.getRawX() - st[0], dy = e.getRawY() - st[1];
                    if (!moved[0] && Math.hypot(dx, dy) > slop) { moved[0] = true; fade(miniCtrl, false); }
                    if (moved[0]) {
                        dragMx = st[2] + dx;
                        // hacia abajo se puede sacar de la pantalla (para cerrarlo); hacia arriba, con tope
                        dragMy = Math.max(dp(4), st[3] + dy);
                        applyFrac(1f);
                        float off = dragMx < 0 ? -dragMx / r[2] : (dragMx + r[2] > W ? (dragMx + r[2] - W) / r[2] : 0);
                        float offY = dragMy + r[3] > H ? (dragMy + r[3] - H) / r[3] : 0;
                        playerBox.setAlpha(1f - clamp(Math.max(off - 0.2f, offY * 1.1f), 0f, 0.75f));
                        return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (moved[0] && !Float.isNaN(dragMx)) {
                        vt[0].computeCurrentVelocity(1000);
                        float vx = vt[0].getXVelocity(), vy = vt[0].getYVelocity();
                        snapMini(vx, vy);
                        vt[0].recycle();
                        vt[0] = null;
                        return true;
                    }
                    if (vt[0] != null) { vt[0].recycle(); vt[0] = null; }
                    break;
            }
            if (!moved[0]) gd.onTouchEvent(e);
            return true;
        });
    }

    private void snapMini(float vx, float vy) {
        float[] r = miniRect();
        float x = dragMx, y = dragMy;
        // arrastrar hacia abajo (o lanzarlo hacia abajo): se pausa y la ventana desaparece por abajo
        boolean downOut = y + r[3] > H + r[3] * 0.3f;
        boolean downFling = vy > dp(1500) && vy > Math.abs(vx) * 1.2f && y + r[3] > H - r[3] * 0.6f;
        if (downOut || downFling) {
            pause();
            miniOverlay.setVisibility(View.GONE);
            float startY = playerBox.getTranslationY();
            playerBox.animate().translationY(startY + (H - y) + dp(24)).alpha(0f).setDuration(240)
                    .setInterpolator(new AccelerateInterpolator()).withEndAction(this::closePlayer).start();
            return;
        }
        // lanzar a un lado o soltar medio fuera: cerrar
        if (x < -r[2] * 0.45f || x + r[2] > W + r[2] * 0.45f || Math.abs(vx) > dp(2200)) {
            float dir = (x + r[2] / 2f < W / 2f) ? -1 : 1;
            if (Math.abs(vx) > dp(2200)) dir = Math.signum(vx);
            playerBox.animate().translationX(dir < 0 ? -r[2] * 1.2f : W + r[2] * 0.2f).alpha(0f).setDuration(220)
                    .withEndAction(this::closePlayer).start();
            miniOverlay.setVisibility(View.GONE);
            pause();
            return;
        }
        cornerX = (x + r[2] / 2f < W / 2f) ? 0 : 1;
        cornerY = (y + r[3] / 2f < H / 2f) ? 0 : 1;
        final float fx = dragMx, fy = dragMy;
        dragMx = Float.NaN;
        float[] t = miniRect();
        dragMx = fx;
        dragMy = fy;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(320);
        a.setInterpolator(new OvershootInterpolator(1.0f));
        a.addUpdateListener(an -> {
            float k = (float) an.getAnimatedValue();
            dragMx = lerp(fx, t[0], k);
            dragMy = lerp(fy, t[1], k);
            applyFrac(1f);
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator an) { dragMx = Float.NaN; applyFrac(1f); }
        });
        playerBox.animate().alpha(1f).setDuration(150).start();
        a.start();
    }

    // ---- sin imagen, menos datos: en «Solo audio» o con la app en segundo plano / pantalla apagada no se ve el vídeo,
    //      así que se pide la calidad más baja (144p) y al volver la imagen se recupera la tuya
    //      Cambiar la calidad de un vídeo que está sonando obliga al reproductor a recargar y el sonido se corta un
    //      instante. Por eso, por defecto, el vídeo en curso NO se toca: la calidad mínima se pide al empezar el
    //      siguiente vídeo (ahí no se nota). «audioSaverNow» lo aplica también al momento, con ese corte.
    private boolean saverOn, saverUsed, saverApplied;

    private void syncAudioSaver() {
        boolean want = App.prefs.getBoolean("audioSaver", true) && mode != Mode.NONE && !casting && !fallback && !shorts
                && (audioOnly || (!started && !inPip));
        if (want == saverOn) return;
        saverOn = want;
        if (mode == Mode.NONE) { saverApplied = false; return; }
        if (want) {
            if (!App.prefs.getBoolean("audioSaverNow", false) || saverApplied) return;
            saverApplied = true; saverUsed = true;
            playerJs("__garbiExtra.quality('tiny')");
            DebugPanel.log("sin imagen: calidad mínima (al momento)");
        } else if (saverApplied) {
            // este vídeo estaba a 144p y vuelve la imagen: hay que subirla (aquí el corte no se puede evitar)
            saverApplied = false;
            playerJs("__garbiExtra.quality(" + FilterEngine.json(prefQuality()) + ")");
            DebugPanel.log("con imagen: calidad normal");
        }
    }

    // ---- candado: con la pantalla bloqueada los toques no hacen nada (ni pausar, ni saltar, ni salir)
    private boolean locked;
    private FrameLayout lockOv;
    private View lockPill;
    private final Runnable hideLockPill = () -> { if (lockPill != null) lockPill.animate().alpha(0f).setDuration(200).withEndAction(() -> { if (lockPill != null) lockPill.setVisibility(View.GONE); }).start(); };

    private void showLockPill() {
        if (lockPill == null) return;
        ui.removeCallbacks(hideLockPill);
        lockPill.animate().cancel();
        lockPill.setVisibility(View.VISIBLE);
        lockPill.animate().alpha(1f).setDuration(150).start();
        ui.postDelayed(hideLockPill, 2800);
    }

    private void setLocked(boolean on, boolean say) {
        if (on == locked) return;
        if (on && mode != Mode.EXPANDED && mode != Mode.FULL) return;
        locked = on;
        if (on) {
            showCtrl(false);
            if (lockOv == null) {
                lockOv = new FrameLayout(this);
                lockOv.setClickable(true);
                lockOv.setElevation(dp(30));
                LinearLayout pl = new LinearLayout(this);
                pl.setGravity(Gravity.CENTER_VERTICAL);
                pl.setPadding((int) dp(16), (int) dp(11), (int) dp(20), (int) dp(11));
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setColor(0xF0212121); bg.setCornerRadius(dp(26)); bg.setStroke((int) dp(1), 0x33FFFFFF);
                pl.setBackground(bg);
                ImageView ic = new ImageView(this);
                ic.setImageResource(R.drawable.ic_lock);
                pl.addView(ic, new LinearLayout.LayoutParams((int) dp(22), (int) dp(22)));
                TextView tx = new TextView(this);
                tx.setText(I18n.t("Toca aquí para desbloquear"));
                tx.setTextColor(0xFFF1F1F1); tx.setTextSize(14);
                tx.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
                tx.setPadding((int) dp(10), 0, 0, 0);
                pl.addView(tx);
                pl.setOnClickListener(v -> setLocked(false, true));
                FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                ll.bottomMargin = (int) dp(40);
                lockOv.addView(pl, ll);
                lockPill = pl;
                lockOv.setOnClickListener(v -> showLockPill());
            }
            if (lockOv.getParent() == null) ((ViewGroup) root).addView(lockOv, new FrameLayout.LayoutParams(-1, -1));
            lockPill.setAlpha(0f);
            showLockPill();
        } else {
            ui.removeCallbacks(hideLockPill);
            if (lockOv != null && lockOv.getParent() != null) ((ViewGroup) root).removeView(lockOv);
            if (say) { snack(I18n.t("Pantalla desbloqueada"), null, null, false); showCtrl(true); }
        }
    }

    // ---- copia de seguridad de los ajustes (a un archivo que eliges tú)
    static final int REQ_BACKUP_SAVE = 7310, REQ_BACKUP_OPEN = 7311;

    void backupSave() {
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE, "YouTxuf-ajustes-" + new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new java.util.Date()) + ".json");
            startActivityForResult(i, REQ_BACKUP_SAVE);
        } catch (Exception e) { snack(I18n.t("Este móvil no deja elegir dónde guardar"), null, null, false); }
    }

    void backupOpen() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_BACKUP_OPEN);
        } catch (Exception e) { snack(I18n.t("Este móvil no deja elegir el archivo"), null, null, false); }
    }

    /** Cierra y vuelve a abrir la app (los ajustes y el tema se leen al arrancar). */
    void restartApp() {
        try { CookieManager.getInstance().flush(); } catch (Exception ignored) { }
        try {
            // lo hace una pantalla en otro proceso: cierra este y vuelve a abrir la app (ver RestartActivity)
            startActivity(new Intent(this, RestartActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("pid", android.os.Process.myPid()));
            overridePendingTransition(0, 0);
            return;
        } catch (Exception ignored) { }
        try {
            Intent li = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (li != null) { li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); startActivity(li); }
        } catch (Exception ignored) { }
        finish();
        ui.postDelayed(() -> Runtime.getRuntime().exit(0), 150);
    }

    private AppChrome.Host chromeHost;

    /** Barras del sistema y fondo de la ventana, según el tema. */
    private void themeWindow() {
        int bgc = Th.light ? 0xFFF2F2F2 : 0xFF000000;
        getWindow().setStatusBarColor(bgc);
        getWindow().setNavigationBarColor(bgc);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(bgc));
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            int m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (c != null) c.setSystemBarsAppearance(Th.light ? m : 0, m);
        } else {
            View dv = getWindow().getDecorView();
            int f = dv.getSystemUiVisibility(), lf = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            dv.setSystemUiVisibility(Th.light ? (f | lf) : (f & ~lf));
        }
    }

    /** Hoja de abajo (menú del reproductor, descargas…): blanca en el tema claro. */
    private void themeSheet() {
        if (Th.light) {
            android.graphics.drawable.GradientDrawable sg = new android.graphics.drawable.GradientDrawable();
            sg.setColor(0xFFFFFFFF);
            float sr = getResources().getDisplayMetrics().density * 16;
            sg.setCornerRadii(new float[]{sr, sr, sr, sr, 0, 0, 0, 0});
            sheet.setBackground(sg);
        } else sheet.setBackgroundResource(R.drawable.sheet_bg);
    }

    /** Cambia entre tema oscuro y claro EN CALIENTE: sin cerrar la app ni parar el vídeo. Las barras y pantallas propias
     *  se vuelven a montar con los colores nuevos y las páginas de YouTube se recargan (son ellas las que eligen su tema al cargar). */
    void setThemeChoice(String t) {
        if (t.equals(App.prefs.getString("theme", "dark"))) return;
        App.prefs.edit().putString("theme", t).apply();
        Th.init();
        try {
            themeWindow();
            themeSheet();
            closeSettings();
            web.setBackgroundColor(Th.c(0xFF0F0F0F));
            root.setBackgroundColor(Th.c(0xFF0F0F0F));
            // barras de arriba y abajo
            if (chrome != null) {
                String av = chrome.avatarUrl();
                chrome.dispose();
                chrome = new AppChrome(this, (ViewGroup) root, chromeHost);
                if (av != null && !av.isEmpty()) chrome.setAvatar(av);
                syncChrome();
                chrome.applyPageClasses();
            }
            // tapas y esqueletos de carga
            if (commentsCover != null) { ((ViewGroup) root).removeView(commentsCover); commentsCover = null; }
            if (homeCover != null) { ((ViewGroup) homeCover.getParent()).removeView(homeCover); homeCover = null; }
            if (navSkel != null) navSkel.retheme();
            if (watchSkel != null) watchSkel.retheme();
            // ajustes abiertos: se quedan abiertos, ya con el tema nuevo
            if (appSettings != null && appSettings.isOpen()) appSettings.rethemeAtGeneral();
            // páginas: los estilos de la app cambian al momento, y la página se recarga para que YouTube cambie los suyos
            String js = "window.__garbiSetLight&&__garbiSetLight(" + Th.light + ")";
            web.evaluateJavascript(js, null);
            // si el panel de avisos estaba abierto debajo, se cierra antes de recargar (si no, la barra se quedaba en «Notificaciones»)
            if (npShown) { web.evaluateJavascript("window.__garbiCloseNotifs&&__garbiCloseNotifs()", null); npShown = false; chrome.setNotifsOpen(false); syncChrome(); }
            String cu = web.getUrl();
            if (cu != null && cu.startsWith("http")) coverLoad(cu);
            if (mode != Mode.NONE && !fallback && !shorts) { watch.evaluateJavascript(js, null); watch.reload(); }
        } catch (Exception e) { DebugPanel.log("tema: " + e); }
    }

    private void backupResult(int req, android.net.Uri uri) {
        if (uri == null) return;
        try {
            if (req == REQ_BACKUP_SAVE) {
                String ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                byte[] b = Backup.export(App.prefs, ver).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                try (java.io.OutputStream os = getContentResolver().openOutputStream(uri, "wt")) { if (os == null) throw new java.io.IOException("sin acceso"); os.write(b); }
                snack(I18n.t("Copia de los ajustes guardada"), null, null, false);
            } else {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                try (java.io.InputStream is = getContentResolver().openInputStream(uri)) {
                    if (is == null) throw new java.io.IOException("sin acceso");
                    byte[] buf = new byte[8192]; int n;
                    while ((n = is.read(buf)) > 0) { bo.write(buf, 0, n); if (bo.size() > 8 * 1024 * 1024) throw new java.io.IOException("archivo demasiado grande"); }
                }
                int n = Backup.restore(new String(bo.toByteArray(), java.nio.charset.StandardCharsets.UTF_8), App.prefs);
                snack(n + I18n.t(" ajustes restaurados. Reiniciando…"), null, null, false);
                // los ajustes se leen al arrancar: se reinicia la app para que valgan todos
                ui.postDelayed(this::restartApp, 1300);
            }
        } catch (Exception e) {
            DebugPanel.log("copia de seguridad: " + e);
            snack(req == REQ_BACKUP_SAVE ? I18n.t("No se ha podido guardar la copia") : I18n.t("Ese archivo no es una copia de los ajustes de YouTxuf"), null, null, false);
        }
    }

    // ---- solo audio

    private ObjectAnimator discAnim;

    private void setAudioOnly(boolean on) {
        if (mode == Mode.NONE) return;
        if (on && mode != Mode.MINI) {
            if (mode == Mode.FULL) { exitFull(); }
            minimize(true);
        }
        audioOnly = on;
        if (on) {
            // la imagen se va pero el reproductor sigue "visible" y sonando
            miniOverlay.setVisibility(View.GONE);
            miniCtrl.setVisibility(View.GONE);
            playerBox.animate().alpha(0f).setDuration(260).withEndAction(() -> playerBox.setAlpha(0.01f)).start();
            pillTitle.setText(title.isEmpty() ? I18n.t("Reproduciendo audio") : title);
            pillTitle.setSelected(true);
            pill.setVisibility(View.VISIBLE);
            pill.setAlpha(0f);
            pill.setTranslationX(dp(160));
            pill.animate().alpha(1f).translationX(0).setDuration(380).setInterpolator(new OvershootInterpolator(1.1f)).start();
            if (discAnim == null) {
                discAnim = ObjectAnimator.ofPropertyValuesHolder(findViewById(R.id.pillDisc),
                        PropertyValuesHolder.ofFloat(View.SCALE_X, 0.85f, 1.05f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.85f, 1.05f));
                discAnim.setDuration(700);
                discAnim.setRepeatMode(ValueAnimator.REVERSE);
                discAnim.setRepeatCount(ValueAnimator.INFINITE);
            }
            discAnim.start();
        } else {
            hidePill();
            playerBox.animate().alpha(1f).setDuration(300).start();
            applyFrac(1f);
        }
        updatePip();
    }

    private void hidePill() {
        if (discAnim != null) discAnim.cancel();
        if (pill.getVisibility() != View.VISIBLE) return;
        pill.animate().alpha(0f).translationX(dp(160)).setDuration(240).withEndAction(() -> pill.setVisibility(View.GONE)).start();
    }

    // ---- hoja de ajustes (velocidad, subtítulos, reproducción automática, solo audio)

    private void openSettings() {
        ui.removeCallbacks(hideCtrlR);
        sheet.removeAllViews();
        View handle = new View(this);
        handle.setBackgroundResource(R.drawable.handle);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams((int) dp(36), (int) dp(4));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        hl.bottomMargin = (int) dp(8);
        sheet.addView(handle, hl);
        addRow(R.drawable.ic_download, I18n.t("Descargar"), I18n.t("Vídeo o audio, en el formato que quieras"), () -> { engineMaxQuality(); dlSheet.open(curId, title); });
        addRow(R.drawable.ic_quality, I18n.t("Calidad"), qName(App.prefs.getString("quality", "auto")), this::openQuality);
        addRow(R.drawable.ic_speed, I18n.t("Velocidad de reproducción"), (pRateUser == 1 ? I18n.t("Normal") : (fmtRate(pRateUser))), this::openSpeeds);
        if (audioTracks.size() > 1)
            addRow(R.drawable.ic_audio, I18n.t("Pista de audio"), audioCur >= 0 && audioCur < audioTracks.size() ? audioTracks.get(audioCur) : I18n.t("Original"), this::openAudio);
        if (!pLive && !curId.isEmpty()) {
            addRow(R.drawable.ic_list, I18n.t("Capítulos"), I18n.t("Saltar a una parte del vídeo"), () -> extras().chapters(curId));
            addRow(R.drawable.ic_doc, I18n.t("Transcripción"), I18n.t("El texto del vídeo, con buscador"), () -> extras().transcript(curId));
        }
        addRow(R.drawable.ic_cc, I18n.t("Subtítulos"), ccOn ? I18n.t("Activados") : I18n.t("Desactivados"), () -> { setCc(!ccOn); closeSettings(); });
        addRow(R.drawable.ic_textsize, I18n.t("Estilo de subtítulos"), I18n.t("Tamaño, fondo y color"), this::openCapStyle);
        String fit = App.prefs.getString("fit", "contain");
        addRow(R.drawable.ic_fit, I18n.t("Ajuste de imagen"), fit.equals("cover") ? I18n.t("Rellenar") : fit.equals("fill") ? I18n.t("Estirar") : I18n.t("Ajustar"), this::openFit);
        addRow(R.drawable.ic_skip, I18n.t("Saltar patrocinios"), sbModeName(sbMode()), () -> {
            String m = sbMode(), nx = m.equals("btn") ? "auto" : m.equals("auto") ? "off" : "btn";
            App.prefs.edit().putString("sbMode", nx).apply();
            snack(nx.equals("btn") ? I18n.t("Te saldrá un botón para saltar los patrocinios") : nx.equals("auto") ? I18n.t("Los patrocinios se saltarán solos") : I18n.t("Patrocinios: sin aviso"), null, null, false);
            if (nx.equals("off")) hideSkip();
            closeSettings();
        });
        addRow(R.drawable.ic_play, I18n.t("Reproducción automática"), autoplayNext ? I18n.t("Activada") : I18n.t("Desactivada"), () -> {
            autoplayNext = !autoplayNext;
            App.prefs.edit().putBoolean("autoplay", autoplayNext).apply();
            snack(autoplayNext ? I18n.t("Reproducción automática activada") : I18n.t("Reproducción automática desactivada"), null, null, false);
            closeSettings();
        });
        if (!pLive) addRow(R.drawable.ic_repeat, I18n.t("Repetir el vídeo"), loopOn ? I18n.t("Activado: al acabar, vuelve a empezar") : I18n.t("Desactivado"), () -> {
            loopOn = !loopOn;
            snack(loopOn ? I18n.t("El vídeo se repetirá al terminar") : I18n.t("Repetición desactivada"), null, null, false);
            closeSettings();
        });
        addRow(R.drawable.ic_volume, I18n.t("Refuerzo de volumen"), boostPct <= 100 ? I18n.t("Normal") : boostPct + " %", this::openBoost);
        if (!pLive) addRow(R.drawable.ic_skip_next, I18n.t("Saltar silencios"), skipSilence() ? I18n.t("Activado") : I18n.t("Desactivado"), () -> {
            boolean on = !skipSilence();
            App.prefs.edit().putBoolean("skipSilence", on).apply();
            applyFx(true);
            snack(on ? I18n.t("Los silencios largos se pasarán deprisa") : I18n.t("Saltar silencios desactivado"), null, null, false);
            closeSettings();
        });
        addRow(R.drawable.ic_headphones, I18n.t("Solo audio"), I18n.t("Quitar la imagen y seguir escuchando"), () -> { closeSettings(); setAudioOnly(true); });
        addRow(R.drawable.ic_lock, I18n.t("Bloquear la pantalla"), I18n.t("Los toques no hacen nada hasta que la desbloquees"), () -> { closeSettings(); setLocked(true, true); });
        showSheet();
        // pistas de audio disponibles (para la próxima vez que se abra el menú)
        player.evaluateJavascript("window.__garbiInfo?__garbiInfo():''", v -> {
            try {
                JSONObject o = new JSONObject(unquote(v));
                audioTracks.clear();
                org.json.JSONArray at = o.optJSONArray("at");
                for (int i = 0; at != null && i < at.length(); i++) audioTracks.add(at.optString(i));
                audioCur = o.optInt("ati", -1);
                qualities.clear();
                org.json.JSONArray ql = o.optJSONArray("ql");
                for (int i = 0; ql != null && i < ql.length(); i++) qualities.add(ql.optString(i));
                if (sbSpec.isEmpty()) sbSpec = o.optString("sb", "");
            } catch (Exception ignored) { }
        });
    }

    private final List<String> audioTracks = new ArrayList<>(), qualities = new ArrayList<>();
    private int audioCur = -1;

    static String qName(String q) {
        switch (q) {
            case "hd2160": return "2160p (4K)";
            case "hd1440": return "1440p";
            case "hd1080": return "1080p";
            case "hd720": return "720p";
            case "large": return "480p";
            case "medium": return "360p";
            case "small": return "240p";
            case "tiny": return "144p";
            case "max": return I18n.t("Máxima posible");
            default: return I18n.t("Automática");
        }
    }

    private void sheetHead(String t) {
        sheet.removeAllViews();
        TextView head = new TextView(this);
        head.setText(t);
        head.setTextColor(Th.c(0xFFAAAAAA));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        head.setPadding((int) dp(20), (int) dp(6), 0, (int) dp(8));
        sheet.addView(head);
    }

    private void openQuality() {
        sheetHead(I18n.t("Calidad"));
        String cur = App.prefs.getString("quality", "auto");
        List<String> ql = new ArrayList<>(qualities);
        if (ql.isEmpty()) { ql.add("hd1080"); ql.add("hd720"); ql.add("large"); ql.add("medium"); ql.add("small"); }
        if (!ql.contains("auto")) ql.add("auto");
        ql.remove("max"); ql.add(0, "max");          // la más alta que tenga el vídeo; baja sola si tarda en cargar
        for (String q : ql) {
            addRow(q.equals(cur) ? R.drawable.ic_check : 0, qName(q), null, () -> {
                App.prefs.edit().putString("quality", q).apply();
                playerJs("__garbiExtra.quality(" + FilterEngine.json(q) + ")");
                snack(I18n.t("Calidad: ") + qName(q), null, null, false);
                closeSettings();
            });
        }
    }

    private void openAudio() {
        sheetHead(I18n.t("Pista de audio"));
        for (int i = 0; i < audioTracks.size(); i++) {
            final int k = i;
            addRow(i == audioCur ? R.drawable.ic_check : 0, audioTracks.get(i), null, () -> {
                audioCur = k;
                playerJs("__garbiExtra.audio(" + k + ")");
                closeSettings();
            });
        }
    }

    private void openFit() {
        sheetHead(I18n.t("Ajuste de imagen"));
        String cur = App.prefs.getString("fit", "contain");
        String[][] o = {{"contain", I18n.t("Ajustar"), I18n.t("Todo el vídeo, con bandas si hace falta")}, {"cover", I18n.t("Rellenar"), I18n.t("Sin bandas negras (recorta un poco)")},
                {"fill", I18n.t("Estirar"), I18n.t("Ocupa toda la pantalla (deforma)")}};
        for (String[] x : o) addRow(x[0].equals(cur) ? R.drawable.ic_check : 0, x[1], x[2], () -> { setFit(x[0]); closeSettings(); });
    }

    private void setFit(String f) {
        App.prefs.edit().putString("fit", f).apply();
        playerJs("__garbiExtra.fit(" + FilterEngine.json(f) + ")");
    }

    private void openCapStyle() {
        sheetHead(I18n.t("Estilo de subtítulos"));
        String size = App.prefs.getString("capSize", "normal"), bgS = App.prefs.getString("capBg", "trans"), col = App.prefs.getString("capColor", "white");
        String[][] sizes = {{"small", I18n.t("Pequeño")}, {"normal", I18n.t("Normal")}, {"large", I18n.t("Grande")}, {"xl", I18n.t("Muy grande")}};
        String[][] bgs = {{"none", I18n.t("Sin fondo")}, {"trans", I18n.t("Translúcido")}, {"black", I18n.t("Negro")}};
        String[][] cols = {{"white", I18n.t("Blanco")}, {"yellow", I18n.t("Amarillo")}};
        addRow(R.drawable.ic_textsize, I18n.t("Tamaño"), label(sizes, size), () -> cycle("capSize", sizes, size));
        addRow(R.drawable.ic_cc, I18n.t("Fondo"), label(bgs, bgS), () -> cycle("capBg", bgs, bgS));
        addRow(R.drawable.ic_cc, I18n.t("Color"), label(cols, col), () -> cycle("capColor", cols, col));
    }

    static String label(String[][] o, String k) { for (String[] x : o) if (x[0].equals(k)) return x[1]; return o[0][1]; }

    private void cycle(String key, String[][] o, String cur) {
        int i = 0;
        for (int k = 0; k < o.length; k++) if (o[k][0].equals(cur)) i = k;
        App.prefs.edit().putString(key, o[(i + 1) % o.length][0]).apply();
        applyCapStyle();
        if (!ccOn) setCc(true);
        openCapStyle();   // se queda abierto para ver el cambio
    }

    static String fmtRate(double r) {
        return (r == Math.floor(r) ? String.valueOf((int) r) : String.valueOf(r)).replace('.', ',') + "x";
    }

    // ---- sonido: refuerzo de volumen (solo mientras la app está abierta: al reabrirla vuelve a normal) y salto de silencios
    private int boostPct = 100;
    private boolean fxUsed;

    private boolean skipSilence() { return App.prefs.getBoolean("skipSilence", false); }

    /** Manda al reproductor el refuerzo y el salto de silencios elegidos. «say» = avisar si este vídeo no lo permite. */
    private void applyFx(boolean say) {
        boolean skip = skipSilence() && !pLive;
        if (boostPct <= 100 && !skip && !fxUsed) return;      // nunca se ha pedido nada: no se toca el sonido
        fxUsed = true;
        playerJs("__garbiExtra.fx(" + (boostPct / 100.0) + "," + skip + "," + say + ")");
    }

    private void openBoost() {
        sheet.removeAllViews();
        TextView head = new TextView(this);
        head.setText(I18n.t("Refuerzo de volumen"));
        head.setTextColor(Th.c(0xFFAAAAAA));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        head.setPadding((int) dp(20), (int) dp(6), 0, (int) dp(8));
        sheet.addView(head);
        int[] ps = {100, 150, 200, 300};
        for (int pc : ps) {
            addRow(pc == boostPct ? R.drawable.ic_check : 0, pc == 100 ? I18n.t("Normal (100 %)") : pc + " %", pc == 300 ? I18n.t("Para vídeos grabados muy bajo") : null, () -> {
                boostPct = pc;
                applyFx(true);
                closeSettings();
            });
        }
    }

    private void openSpeeds() {
        sheet.removeAllViews();
        double[] rs = {0.25, 0.5, 0.75, 1, 1.25, 1.5, 1.75, 2};
        TextView head = new TextView(this);
        head.setText(I18n.t("Velocidad de reproducción"));
        head.setTextColor(Th.c(0xFFAAAAAA));
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        head.setPadding((int) dp(20), (int) dp(6), 0, (int) dp(8));
        sheet.addView(head);
        for (double r : rs) {
            addRow(r == pRateUser ? R.drawable.ic_check : 0, r == 1 ? I18n.t("Normal") : fmtRate(r), null, () -> {
                pRateUser = r;
                App.prefs.edit().putFloat("rate", (float) r).apply();
                setRate(r);
                closeSettings();
            });
        }
    }

    private void addRow(int icon, String text, String sub, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding((int) dp(20), 0, (int) dp(20), 0);
        row.setMinimumHeight((int) dp(52));
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        row.setBackgroundResource(tv.resourceId);
        ImageView iv = new ImageView(this);
        if (icon != 0) { iv.setImageResource(icon); if (Th.light) iv.setColorFilter(Th.c(0xFFF1F1F1)); }
        row.addView(iv, new LinearLayout.LayoutParams((int) dp(24), (int) dp(24)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        cl.leftMargin = (int) dp(20);
        TextView t1 = new TextView(this);
        t1.setText(text);
        t1.setTextColor(Th.c(0xFFF1F1F1));
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        col.addView(t1);
        if (sub != null) {
            TextView t2 = new TextView(this);
            t2.setText(sub);
            t2.setTextColor(Th.c(0xFFAAAAAA));
            t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            col.addView(t2);
        }
        row.addView(col, cl);
        row.setOnClickListener(v -> action.run());
        sheet.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void showSheet() {
        if (sheetRoot.getVisibility() == View.VISIBLE) return;
        sheetRoot.setVisibility(View.VISIBLE);
        dim.setAlpha(0f);
        dim.animate().alpha(1f).setDuration(200).start();
        sheet.setTranslationY(dp(500));
        sheet.animate().translationY(0).setDuration(300).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    }

    private void closeSettings() {
        if (sheetRoot.getVisibility() != View.VISIBLE) return;
        dim.animate().alpha(0f).setDuration(180).start();
        sheet.animate().translationY(sheet.getHeight() + dp(20)).setDuration(220).setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> sheetRoot.setVisibility(View.GONE)).start();
        bumpCtrl();
    }

    // ======================================================================== estado (desde JS)

    private void onPlayerState(JSONObject o) {
        if (mode == Mode.NONE) return;
        if (revealed && o.optDouble("d", 0) > 0 && o.optDouble("t", 0) > 0.3) revealEngine(false);   // aceptado: vuelve a ser nuestro reproductor
        String id = o.optString("id", curId);
        if (!id.isEmpty() && !id.equals(curId)) return; // estado de un vídeo anterior
        checkDrmStuck(o);
        if (casting) {
            String tt0 = o.optString("title", "");
            if (!tt0.isEmpty()) title = tt0;
            author = o.optString("author", author);
            playerReady = true;
            if (o.optBoolean("p", false)) player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null);
            if (loadCover.getVisibility() == View.VISIBLE) loadCover.setVisibility(View.GONE);
            return;
        }
        boolean rawLive = o.optBoolean("live", false);
        // un directo sigue siéndolo aunque vayas por detrás (YouTube a veces deja de marcarlo): se queda fijo hasta cambiar de vídeo
        if (rawLive) pLive = true;
        if (rawLive || pLive) {
            pLiveDvr = o.optBoolean("dvr", true);
            // YouTube dice si estás en el momento actual del directo (lo mismo que usa su propia app)
            int hd = o.optInt("head", -1);
            if (hd >= 0) { if (hd == liveHeadPrev) liveHeadCnt++; else { liveHeadPrev = hd; liveHeadCnt = 1; } } else liveHeadCnt = 0;
        }
        int st = o.optInt("st", -1);
        pSt = st;
        pT = o.optDouble("t", pT);
        pD = o.optDouble("d", pD);
        pLf = o.optDouble("lf", 0);
        pRate = o.optDouble("rate", 1);
        if (!longPressing) pRateUser = pRate;
        pAt = SystemClock.uptimeMillis();
        boolean wasPlaying = pPlaying;
        pPlaying = o.optBoolean("p", false);
        String tt = o.optString("title", "");
        if (!tt.isEmpty()) title = tt;
        author = o.optString("author", author);
        playerReady = true;
        seek.setBuffered((float) pLf);
        if (o.optBoolean("css", false) && (st == 1 || st == 2 || st == 0) && loadCover.getVisibility() == View.VISIBLE
                && !coverPending) {
            coverPending = true;
            ui.postDelayed(() -> { coverPending = false; hideCover(); }, 350);
        }
        boolean covered = loadCover.getVisibility() == View.VISIBLE && loadCover.getAlpha() > 0.5f;
        spinner.setVisibility(!covered && st == 3 ? View.VISIBLE : View.GONE);
        if (st != 0) {
            endedHandled = false;
            int ic = pPlaying ? R.drawable.ic_pause : R.drawable.ic_play;
            btnPlay.setImageResource(ic);
            miniPlay.setImageResource(ic); if (miniPP != null) miniPP.setImageResource(ic);
            pillPlay.setImageResource(ic);
            if (upNext.getVisibility() == View.VISIBLE && st == 1) upNext.setVisibility(View.GONE);
        } else onEnded();
        if (wasPlaying != pPlaying) {
            if (pPlaying) bumpCtrl(); else showCtrl(true);
        }
        if (audioOnly && !title.contentEquals(pillTitle.getText())) pillTitle.setText(title);
        updateTime();
        onPlaybackChanged();
        afterState(st);
    }

    // ======================================================================== funciones heredadas de Cinubo

    /** Primera vez que suena: retomar, velocidad, calidad, imagen y subtítulos recordados; datos de la vista previa. */
    private void afterState(int st) {
        if (!resumeChecked && st == 1 && pD > 0 && pLive) {
            resumeChecked = true;                 // directo: nada de retomar ni guardar el minuto
            removePos(curId);
            if (pRateUser != 1) setRate(pRateUser);
            applyCapStyle();
        }
        if (!resumeChecked && st == 1 && pD > 0) {
            resumeChecked = true;
            double at = resumeAt;
            if (at > 15 && at < pD - 20 && App.prefs.getBoolean("resumeOn", true)) {
                seekTo(at);
                snack(I18n.t("Continuando desde ") + fmtTime(at), I18n.t("AL INICIO"), () -> seekTo(0), false);
            }
            if (pRateUser != 1) setRate(pRateUser);
            String q = saverOn ? "tiny" : prefQuality();       // sin imagen: la calidad mínima también en el vídeo siguiente
            if (!"auto".equals(q) || saverUsed) playerJs("__garbiExtra.quality(" + FilterEngine.json(q) + ")");   // tras un rato sin imagen hay que quitar el tope de 144p
            saverApplied = saverOn;
            saverUsed = saverOn;
            applyFx(false);
            String fit = App.prefs.getString("fit", "contain");
            if (!"contain".equals(fit)) playerJs("__garbiExtra.fit(" + FilterEngine.json(fit) + ")");
            applyCapStyle();
            player.evaluateJavascript("window.__garbiInfo?__garbiInfo():''", v -> {
                try { sbSpec = new JSONObject(unquote(v)).optString("sb", ""); } catch (Exception ignored) { }
            });
            updateSegMarks();
        }
        // guardar el minuto cada pocos segundos
        long now = SystemClock.uptimeMillis();
        if (pPlaying && !pLive && now - lastSave > 5000) { lastSave = now; savePos(); }
        checkSegments();
    }

    private void playerJs(String js) { player.evaluateJavascript("try{" + js + "}catch(e){}", null); }

    // ---- retomar donde lo dejaste
    private double savedPos(String id) {
        try {
            JSONObject o = new JSONObject(App.prefs.getString("resume", "{}")).optJSONObject(id);
            return o == null ? -1 : o.optDouble("t", -1);
        } catch (Exception e) { return -1; }
    }

    private void removePos(String id) {
        try {
            JSONObject all = new JSONObject(App.prefs.getString("resume", "{}"));
            if (all.has(id)) { all.remove(id); App.prefs.edit().putString("resume", all.toString()).apply(); }
        } catch (Exception ignored) { }
    }

    private void savePos() {
        if (curId.isEmpty() || pD <= 0 || pLive || !App.prefs.getBoolean("resumeOn", true)) return;
        try {
            JSONObject all = new JSONObject(App.prefs.getString("resume", "{}"));
            double t = curTime();
            if (t < 10 || t > pD - 30 || pD < 90) all.remove(curId);     // vídeos cortos o ya vistos: no se guardan
            else all.put(curId, new JSONObject().put("t", t).put("at", System.currentTimeMillis())
                    .put("d", pD).put("title", title == null ? "" : title).put("by", author == null ? "" : author));     // para la fila «Seguir viendo»
            if (all.length() > 300) {                                     // se quedan los 300 más recientes
                String oldest = null; long ot = Long.MAX_VALUE;
                for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
                    String k = it.next(); long a = all.optJSONObject(k) == null ? 0 : all.optJSONObject(k).optLong("at");
                    if (a < ot) { ot = a; oldest = k; }
                }
                if (oldest != null) all.remove(oldest);
            }
            App.prefs.edit().putString("resume", all.toString()).apply();
        } catch (Exception ignored) { }
    }

    // ---- SponsorBlock: el "saltar intro" de YouTube
    static final String[] SB_CATS = {"sponsor", "selfpromo", "interaction", "intro", "outro", "preview", "music_offtopic"};

    static String segName(String c) {
        switch (c) {
            case "sponsor": return "patrocinio";
            case "selfpromo": return I18n.t("autopromoción");
            case "interaction": return "recordatorio";
            case "intro": return "intro";
            case "outro": return "final";
            case "preview": return "avance";
            case "music_offtopic": return I18n.t("parte sin música");
            default: return "segmento";
        }
    }

    /** Patrocinios: «btn» (botón para saltar, por defecto), «auto» (solos) u «off». */
    static String sbMode() { return App.prefs.getString("sbMode", "btn"); }
    static String sbModeName(String m) { return m.equals("auto") ? I18n.t("Automático") : m.equals("off") ? I18n.t("Desactivado") : I18n.t("Con botón"); }

    static boolean autoCat(String c) { return c.equals("sponsor") || c.equals("selfpromo") || c.equals("interaction"); }

    private void fetchSegments(String id) {
        bg.execute(() -> {
            try {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] h = md.digest(id.getBytes(StandardCharsets.UTF_8));
                String prefix = String.format("%02x%02x", h[0], h[1]);
                StringBuilder cats = new StringBuilder("[");
                for (int i = 0; i < SB_CATS.length; i++) cats.append(i > 0 ? "," : "").append('"').append(SB_CATS[i]).append('"');
                cats.append(']');
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://sponsor.ajay.app/api/skipSegments/"
                        + prefix + "?categories=" + Uri.encode(cats.toString()) + "&actionTypes=" + Uri.encode("[\"skip\"]")).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                if (c.getResponseCode() != 200) return;
                String body;
                try (InputStream in = c.getInputStream()) {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    body = bo.toString("UTF-8");
                }
                org.json.JSONArray arr = new org.json.JSONArray(body);
                List<Seg> out = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject v = arr.getJSONObject(i);
                    if (!id.equals(v.optString("videoID"))) continue;
                    org.json.JSONArray sg = v.optJSONArray("segments");
                    for (int j = 0; sg != null && j < sg.length(); j++) {
                        JSONObject x = sg.getJSONObject(j);
                        org.json.JSONArray se = x.optJSONArray("segment");
                        if (se == null || se.length() < 2) continue;
                        Seg g = new Seg();
                        g.s = se.optDouble(0); g.e = se.optDouble(1); g.cat = x.optString("category");
                        if (g.e - g.s >= 1) out.add(g);
                    }
                }
                ui.post(() -> {
                    if (!id.equals(curId)) return;
                    segs.clear();
                    segs.addAll(out);
                    updateSegMarks();
                });
            } catch (Exception ignored) { }
        });
    }

    private void updateSegMarks() {
        if (pD <= 0 || segs.isEmpty() || sbMode().equals("off")) { seek.setSegments(null); return; }
        float[] f = new float[segs.size() * 2];
        for (int i = 0; i < segs.size(); i++) {
            f[i * 2] = (float) (segs.get(i).s / pD);
            f[i * 2 + 1] = (float) (Math.min(segs.get(i).e, pD) / pD);
        }
        seek.setSegments(f);
    }

    private void checkSegments() {
        if (segs.isEmpty() || mode == Mode.NONE || sbMode().equals("off")) { hideSkip(); return; }
        double t = curTime();
        Seg in = null;
        for (Seg g : segs) if (t >= g.s && t < g.e - 0.4) { in = g; break; }
        if (in == null) { hideSkip(); return; }
        if (!in.done && autoCat(in.cat) && sbMode().equals("auto") && pPlaying) {
            in.done = true;
            final Seg g = in;
            seekTo(g.e);
            hideSkip();
            snack(Character.toUpperCase(segName(g.cat).charAt(0)) + segName(g.cat).substring(1) + " saltado", "DESHACER", () -> seekTo(g.s), false);
            return;
        }
        if (skipShown != in && !inPip) {
            skipShown = in;
            skipBtn.setText(I18n.t("Saltar ") + segName(in.cat) + "  ⏭");
            skipBtn.setVisibility(View.VISIBLE);
            skipBtn.setAlpha(0f);
            skipBtn.setTranslationX(dp(16));
            skipBtn.animate().alpha(1f).translationX(0).setDuration(220).start();
        }
    }

    private void hideSkip() {
        if (skipShown == null && skipBtn.getVisibility() != View.VISIBLE) return;
        skipShown = null;
        skipBtn.animate().alpha(0f).setDuration(160).withEndAction(() -> skipBtn.setVisibility(View.GONE)).start();
    }

    // ---- vista previa al arrastrar la barra (miniaturas de YouTube)
    private void showThumb(double t) {
        if (sbSpec.isEmpty() || pD <= 0) return;
        try {
            String[] parts = sbSpec.split("\\|");
            int L = parts.length - 1;
            if (L < 1) return;
            String[] lv = parts[L].split("#");
            int w = Integer.parseInt(lv[0]), h = Integer.parseInt(lv[1]), count = Integer.parseInt(lv[2]);
            int cols = Integer.parseInt(lv[3]), rows = Integer.parseInt(lv[4]);
            double interval = Double.parseDouble(lv[5]);
            String name = lv[6], sigh = lv.length > 7 ? lv[7] : "";
            int idx = interval > 0 ? (int) Math.floor(t * 1000 / interval) : (int) Math.floor(t / pD * count);
            idx = Math.max(0, Math.min(count - 1, idx));
            int per = cols * rows, sheet = idx / per, cell = idx % per;
            String url = parts[0].replace("$L", String.valueOf(L - 1)).replace("$N", name.replace("$M", String.valueOf(sheet)));
            if (!sigh.isEmpty()) url += (url.contains("?") ? "&" : "?") + "sigh=" + sigh;
            final int x = (cell % cols) * w, y = (cell / cols) * h, fw = w, fh = h;
            final String u = url;
            thumbWant = u + "#" + cell;
            final String want = thumbWant;
            Bitmap cached = sheetCache.get(u);
            if (cached != null) { cropThumb(cached, x, y, fw, fh); return; }
            bg.execute(() -> {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
                    c.setConnectTimeout(6000);
                    Bitmap b = android.graphics.BitmapFactory.decodeStream(c.getInputStream());
                    if (b == null) return;
                    ui.post(() -> {
                        sheetCache.put(u, b);
                        if (want.equals(thumbWant)) cropThumb(b, x, y, fw, fh);
                    });
                } catch (Exception ignored) { }
            });
        } catch (Exception ignored) { }
    }

    private void cropThumb(Bitmap b, int x, int y, int w, int h) {
        try {
            if (x + w > b.getWidth() || y + h > b.getHeight()) return;
            scrubThumb.setImageBitmap(Bitmap.createBitmap(b, x, y, w, h));
            scrubThumb.setVisibility(View.VISIBLE);
        } catch (Exception ignored) { }
    }

    // ---- estilo de subtítulos
    private void applyCapStyle() {
        String size = App.prefs.getString("capSize", "normal"), bgS = App.prefs.getString("capBg", "trans"), col = App.prefs.getString("capColor", "white");
        String fs = size.equals("small") ? "5vh" : size.equals("large") ? "8.5vh" : size.equals("xl") ? "10.5vh" : "6.5vh";
        String bgC = bgS.equals("none") ? "transparent" : bgS.equals("black") ? "#000" : "rgba(0,0,0,.55)";
        String c = col.equals("yellow") ? "#FFE14D" : "#FFFFFF";
        String css = ".ytp-caption-segment{font-size:" + fs + "!important;background:" + bgC + "!important;color:" + c + "!important;"
                + (bgS.equals("none") ? "text-shadow:0 0 4px #000,0 0 2px #000!important;" : "") + "border-radius:4px!important;padding:0 .25em!important}"
                + ".caption-window{background:transparent!important}";
        playerJs("__garbiExtra.capStyle(" + FilterEngine.json(css) + ")");
    }

    /** Estado de la página de navegación (solo importa en YouTube Music). */
    private void onBrowseState(JSONObject o) {
        String path = o.optString("path", "");
        if (musicPage && path.startsWith("/watch")) {
            mainPlaying = o.optBoolean("p", false);
            mainTitle = o.optString("title", "");
        } else mainPlaying = false;
        onPlaybackChanged();
    }

    /** Estado de la página del vídeo: siguiente vídeo, posición del reproductor y modo de reserva. */
    private long panelClosedAt;

    /** Petición genérica a /youtubei/v1/<path> con el cliente WEB (www) o MWEB (m.) y tu sesión. */
    private String[] apiRequest(String ck, String path, String bodyJson, String client, JSONObject yc, boolean withSession) {
        try {
            boolean mweb = "MWEB".equals(client);
            String origin = mweb ? "https://m.youtube.com" : "https://www.youtube.com";
            long ts = System.currentTimeMillis() / 1000;
            String ds = yc.optString("DATASYNC_ID", "");
            String delegated = yc.optString("DELEGATED_SESSION_ID", ""), user = yc.optString("USER_SESSION_ID", "");
            if (ds.contains("||")) {
                String[] parts = ds.split("\\|\\|", -1);
                if (delegated.isEmpty() && parts.length > 0) delegated = parts[0];
                if (user.isEmpty() && parts.length > 1) user = parts[1];
            } else if (user.isEmpty()) user = ds;
            String us = withSession ? user : "";
            String[][] sids = {{"SAPISIDHASH", cookieVal(ck, "SAPISID").isEmpty() ? cookieVal(ck, "__Secure-3PAPISID") : cookieVal(ck, "SAPISID")},
                    {"SAPISID1PHASH", cookieVal(ck, "__Secure-1PAPISID")}, {"SAPISID3PHASH", cookieVal(ck, "__Secure-3PAPISID")}};
            StringBuilder auth = new StringBuilder();
            for (String[] sd : sids) {
                if (sd[1].isEmpty()) continue;
                String in = (us.isEmpty() ? "" : us + " ") + ts + " " + sd[1] + " " + origin;
                if (auth.length() > 0) auth.append(' ');
                auth.append(sd[0]).append(' ').append(ts).append('_').append(sha1Hex(in)).append(us.isEmpty() ? "" : "_u");
            }
            String ver = mweb ? yc.optString("MWEB_VER", "2.20251201.01.00") : "2.20251201.01.00";
            JSONObject cl = new JSONObject().put("clientName", mweb ? "MWEB" : "WEB").put("clientVersion", ver).put("hl", I18n.hl()).put("gl", I18n.gl());
            String visitor = yc.optString("VISITOR_DATA", "");
            if (!visitor.isEmpty()) cl.put("visitorData", visitor);
            JSONObject req = new JSONObject(bodyJson == null || bodyJson.isEmpty() ? "{}" : bodyJson);
            req.put("context", new JSONObject().put("client", cl).put("user", new JSONObject().put("lockedSafetyMode", false)));
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(
                    origin + "/youtubei/v1/" + path + "?prettyPrint=false").openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Cookie", ck);
            if (auth.length() > 0) c.setRequestProperty("Authorization", auth.toString());
            c.setRequestProperty("Origin", origin);
            c.setRequestProperty("X-Origin", origin);
            c.setRequestProperty("Referer", origin + "/");
            String idx = yc.optString("SESSION_INDEX", "");
            c.setRequestProperty("X-Goog-AuthUser", idx.isEmpty() ? "0" : idx);
            if (!delegated.isEmpty() && withSession) c.setRequestProperty("X-Goog-PageId", delegated);
            if (!visitor.isEmpty()) c.setRequestProperty("X-Goog-Visitor-Id", visitor);
            c.setRequestProperty("X-Youtube-Bootstrap-Logged-In", "true");
            c.setRequestProperty("X-Youtube-Client-Name", mweb ? "2" : "1");
            c.setRequestProperty("X-Youtube-Client-Version", ver);
            c.setRequestProperty("User-Agent", mweb ? android.webkit.WebSettings.getDefaultUserAgent(MainActivity.this) : eus.garbi.dl.Extract.UA);
            try (java.io.OutputStream o = c.getOutputStream()) { o.write(req.toString().getBytes(StandardCharsets.UTF_8)); }
            int code = c.getResponseCode();
            String body;
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384]; int n;
                while (in != null && (n = in.read(buf)) > 0) bo.write(buf, 0, n);
                body = bo.toString("UTF-8");
            }
            return new String[]{body, String.valueOf(code)};
        } catch (Exception e) {
            return new String[]{"", "0"};
        }
    }

    /** Petición a YouTube (escritorio) con tu sesión. Devuelve {cuerpo, código}. */
    private String[] notifRequest(String ck, String ctoken, JSONObject yc, boolean withSession) {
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
            String[][] sids = {{"SAPISIDHASH", cookieVal(ck, "SAPISID").isEmpty() ? cookieVal(ck, "__Secure-3PAPISID") : cookieVal(ck, "SAPISID")},
                    {"SAPISID1PHASH", cookieVal(ck, "__Secure-1PAPISID")}, {"SAPISID3PHASH", cookieVal(ck, "__Secure-3PAPISID")}};
            StringBuilder auth = new StringBuilder();
            for (String[] sd : sids) {
                if (sd[1].isEmpty()) continue;
                String in = (us.isEmpty() ? "" : us + " ") + ts + " " + sd[1] + " " + origin;
                if (auth.length() > 0) auth.append(' ');
                auth.append(sd[0]).append(' ').append(ts).append('_').append(sha1Hex(in)).append(us.isEmpty() ? "" : "_u");
            }
            String ver = yc.optString("WEB_VER", "2.20251201.01.00");
            JSONObject client = new JSONObject().put("clientName", "WEB").put("clientVersion", ver).put("hl", I18n.hl()).put("gl", I18n.gl());
            String visitor = yc.optString("VISITOR_DATA", "");
            if (!visitor.isEmpty()) client.put("visitorData", visitor);
            JSONObject req = new JSONObject().put("context", new JSONObject().put("client", client)
                    .put("user", new JSONObject().put("lockedSafetyMode", false)));
            if (ctoken != null && !ctoken.isEmpty()) req.put("ctoken", ctoken);
            else req.put("notificationsMenuRequestType", "NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX");
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(
                    "https://www.youtube.com/youtubei/v1/notification/get_notification_menu?prettyPrint=false").openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Cookie", ck);
            if (auth.length() > 0) c.setRequestProperty("Authorization", auth.toString());
            c.setRequestProperty("Origin", origin);
            c.setRequestProperty("X-Origin", origin);
            c.setRequestProperty("Referer", origin + "/");
            String idx = yc.optString("SESSION_INDEX", "");
            c.setRequestProperty("X-Goog-AuthUser", idx.isEmpty() ? "0" : idx);
            if (!delegated.isEmpty() && withSession) c.setRequestProperty("X-Goog-PageId", delegated);
            if (!visitor.isEmpty()) c.setRequestProperty("X-Goog-Visitor-Id", visitor);
            c.setRequestProperty("X-Youtube-Bootstrap-Logged-In", "true");
            c.setRequestProperty("X-Youtube-Client-Name", "1");
            c.setRequestProperty("X-Youtube-Client-Version", ver);
            c.setRequestProperty("User-Agent", eus.garbi.dl.Extract.UA);
            try (java.io.OutputStream o = c.getOutputStream()) { o.write(req.toString().getBytes(StandardCharsets.UTF_8)); }
            int code = c.getResponseCode();
            String body;
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384]; int n;
                while (in != null && (n = in.read(buf)) > 0) bo.write(buf, 0, n);
                body = bo.toString("UTF-8");
            }
            return new String[]{body, String.valueOf(code)};
        } catch (Exception e) {
            return new String[]{"", "0"};
        }
    }

    private void deliverNotifs(String body, int code) {
        ui.post(() -> web.evaluateJavascript("window.__garbiNpCb&&window.__garbiNpCb(" + JSONObject.quote(body) + "," + code + ")", null));
    }

    static String cookieVal(String ck, String name) {
        if (ck == null) return "";
        for (String part : ck.split(";")) {
            String p = part.trim();
            if (p.startsWith(name + "=")) return p.substring(name.length() + 1);
        }
        return "";
    }

    static String sha1Hex(String s) throws Exception {
        byte[] d = java.security.MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder b = new StringBuilder();
        for (byte x : d) b.append(String.format("%02x", x));
        return b.toString();
    }
    private boolean pagePulling;

    /** Gesto de la página: tirar hacia abajo desde el título pone el vídeo en pantalla completa. */
    private void onPagePull(float dyCss, boolean end, boolean go) {
        if (mode != Mode.EXPANDED) { pagePulling = false; return; }
        float dens = getResources().getDisplayMetrics().density;
        if (!end) {
            if (!pagePulling) {
                pagePulling = true;
                playerBox.animate().cancel();
                showCtrl(false);
                playerBox.setPivotX(W / 2f);
                playerBox.setPivotY(0);
            }
            float d = dyCss * dens;
            float k = d / (d + dp(260));                       // resistencia suave
            playerBox.setTranslationY(y0 + k * dp(70));
            float sc = 1f + k * 0.12f;
            playerBox.setScaleX(sc);
            playerBox.setScaleY(sc);
            return;
        }
        if (!pagePulling) return;
        pagePulling = false;
        PathInterpolator ease = new PathInterpolator(0.2f, 0f, 0f, 1f);
        playerBox.animate().translationY(y0).scaleX(1f).scaleY(1f).setDuration(go ? 160 : 260).setInterpolator(ease).start();
        if (go) {
            playerTouch.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK);
            enterFull();
        }
    }

    private void onWatchState(JSONObject o) {
        String path = o.optString("path", "");
        if (shorts) {
            if (!path.startsWith("/shorts/")) return;
            if (!path.equals(shortsPath) && !shortsPath.isEmpty()) onShortChanged(path);
            shortsPath = path;
            org.json.JSONArray vr = o.optJSONArray("vr");
            if (vr != null && vr.length() == 4 && vr.optDouble(2) > 50 && vr.optDouble(3) > 50 && !inPip) {
                float d = getResources().getDisplayMetrics().density;
                boolean ch = false;
                for (int k = 0; k < 4; k++) {
                    float nv = (float) vr.optDouble(k) * d;
                    if (Math.abs(nv - shortsVr[k]) > 2) ch = true;
                    shortsVr[k] = nv;
                }
                if (ch) updatePip();
            }
            boolean p = o.optBoolean("p", false);
            if (p) hideShortsCover();
            String tt = o.optString("title", "");
            if (p != shortsPlaying || !tt.equals(shortsTitle)) { shortsPlaying = p; shortsTitle = tt; onPlaybackChanged(); }
            return;
        }
        if (!path.startsWith("/watch")) return;
        if (o.optBoolean("noFs", true) == fallback) watch.evaluateJavascript("window.__garbiNoFs=" + !fallback, null);
        String n = o.optString("next", "");
        String id = o.optString("id", "");
        if (!n.isEmpty() && id.equals(curId)) { nextId = n; nextFor = id; }
        // la página ya tiene título: se espera un poco a que termine de montarse (o a que avise con watchReady)
        if (id.equals(curId) && !o.optString("title", "").isEmpty() && !skelTitleSeen) { skelTitleSeen = true; ui.postDelayed(skelLate, 1800); }
        double ptop = o.optDouble("ptop", -1);
        boolean panelNow = o.optBoolean("panel", false);
        boolean idle = mode == Mode.EXPANDED && (fracAnim == null || !fracAnim.isRunning())
                && (enterAnim == null || !enterAnim.isRunning()) && dragging == 0 && !pagePulling && !panelNow && !watchPanelOpen
                && SystemClock.uptimeMillis() > panelClosedAt + 800;
        float dens = getResources().getDisplayMetrics().density;
        if (ptop >= 0 && idle) {
            float ny = (float) Math.min(ptop * dens, dp(120));
            if (Math.abs(ny - y0) > 2) {
                y0 = ny;
                playerBox.animate().translationY(y0).setDuration(150).start();
            }
        }
        // el panel de descripción empieza donde acaba el reproductor de Garbi
        if (watchPanelOpen && !panelNow) panelClosedAt = SystemClock.uptimeMillis();
        watchPanelOpen = panelNow;
        if (mode == Mode.EXPANDED || mode == Mode.FULL) {
            float pb = (y0 + expH()) / dens;
            if (Math.abs(pb - lastPb) > 0.5f || !o.optBoolean("pbok", false)) {
                lastPb = pb;
                watch.evaluateJavascript("document.documentElement.style.setProperty('--garbi-pb','" + Math.round(pb) + "px')", null);
            }
        }
        // ajustar el alto del reproductor al hueco real que deja YouTube (directos, verticales…), con la página arriba del todo
        double ctop = o.optDouble("ctop", -1), sy = o.optDouble("sy", 0);
        if (idle && ptop >= 0 && ctop > ptop && sy < 2 && id.equals(curId)) {
            float h = (float) ((ctop - ptop) * dens);
            h = clamp(h, W * 9f / 16f, Math.min(W * 1.25f, H * 0.6f));   // nunca más bajo que 16:9
            if (Math.abs(h - expH()) > 3) {
                expHpx = Math.abs(h - W * 9f / 16f) < 3 ? 0 : h;
                applyLayoutKeepFrac();
            }
        }
        if (fallback) {
            watchPlaying = o.optBoolean("p", false);
            watchTitle = o.optString("title", "");
            onPlaybackChanged();
        }
    }

    private boolean playingNow() {
        if (localOn()) return localPlayer.isPlaying();   // una descarga sonando en el reproductor propio
        if (casting) return false;   // suena en la tele, no en el móvil
        if (mode != Mode.NONE) return pPlaying;
        if (shorts) return shortsPlaying;
        if (fallback) return watchPlaying;
        return musicPage && mainPlaying;
    }

    private boolean lastPlaying;
    private String lastTitle = "", lastVid = "", lastBy = "";

    private void onPlaybackChanged() {
        boolean p = playingNow();
        boolean local = localOn();
        String t = local ? localPlayer.title() : mode != Mode.NONE ? title : shorts ? shortsTitle : (fallback ? watchTitle : mainTitle);
        boolean active = local || mode != Mode.NONE || fallback || shorts || (musicPage && mainPath.startsWith("/watch"));
        if (p && !PlaybackService.running() && started) PlaybackService.start(this);
        String vid = mode != Mode.NONE ? curId : shorts ? (shortsPath.startsWith("/shorts/") ? shortsPath : watchPath).replaceFirst("^/shorts/", "").replaceAll("[/?#].*$", "")
                : fallback ? watchId : mainPath.startsWith("/watch") ? Uri.parse("https://m.youtube.com" + mainPath).getQueryParameter("v") : "";
        if (vid == null || local) vid = "";
        String by = local ? I18n.t("Descargas") : mode != Mode.NONE ? author : "";
        if (p != lastPlaying || !t.equals(lastTitle) || !vid.equals(lastVid) || !by.equals(lastBy)) {
            lastPlaying = p;
            lastTitle = t;
            lastVid = vid; lastBy = by;
            PlaybackService.update(t, p, vid, by);
            updatePip();
        }
        if (!active && PlaybackService.running()) PlaybackService.stop(this);
    }

    private WebView ctlTarget() { return mode != Mode.NONE ? player : (fallback || shorts ? watch : web); }

    @Override public void play() { ui.post(() -> { if (localOn()) localPlayer.play(); else if (casting) cast.play(); else ctlTarget().evaluateJavascript("window.__garbiCtl&&__garbiCtl.play()", null); }); }
    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) return;
            if (casting) return;                      // suena en la tele: los auriculares del móvil no cuentan
            if (localOn()) return;                    // un vídeo descargado (reproductor propio): no se toca
            DebugPanel.log("auricular desconectado: se pausa");
            if (playingNow()) pause();
        }
    };

    private static boolean isHeadset(android.media.AudioDeviceInfo d) {
        if (!d.isSink()) return false;
        int t = d.getType();
        return t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || t == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                || t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                || t == android.media.AudioDeviceInfo.TYPE_USB_HEADSET || (Build.VERSION.SDK_INT >= 31 && (t == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET || t == android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER));
    }

    @Override public void pause() { ui.post(() -> { if (localOn()) localPlayer.pause(); else if (casting) cast.pause(); else ctlTarget().evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null); }); }
    @Override public void toggle() {
        ui.post(() -> {
            if (localOn()) { if (localPlayer.isPlaying()) localPlayer.pause(); else localPlayer.play(); return; }
            if (casting) {
                pPlaying = !pPlaying;
                int ic = pPlaying ? R.drawable.ic_pause : R.drawable.ic_play;
                btnPlay.setImageResource(ic); miniPlay.setImageResource(ic); if (miniPP != null) miniPP.setImageResource(ic); pillPlay.setImageResource(ic);
                cast.togglePlay();
                return;
            }
            if (mode != Mode.NONE) {
                pPlaying = !pPlaying;
                pT = curTime();
                pAt = SystemClock.uptimeMillis();
                int ic = pPlaying ? R.drawable.ic_pause : R.drawable.ic_play;
                btnPlay.setImageResource(ic);
                miniPlay.setImageResource(ic); if (miniPP != null) miniPP.setImageResource(ic);
                pillPlay.setImageResource(ic);
            }
            ctlTarget().evaluateJavascript("window.__garbiCtl&&__garbiCtl.toggle()", null);
        });
    }

    @Override
    public void stopAll() {
        ui.post(() -> {
            if (localOn()) localPlayer.close();
            web.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null);
            if (fallback) endFallback(false);
            if (shorts) closeShorts();
            closePlayer();
            PlaybackService.stop(this);
        });
    }

    // ======================================================================== imagen en imagen

    private boolean commentsWasVisible;

    private boolean wantPip() {
        return playingNow() && !audioOnly && Build.VERSION.SDK_INT >= 26 && App.prefs.getBoolean("pipOn", true)
                && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
    }

    private PictureInPictureParams pipParams() {
        boolean p = playingNow();
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        List<RemoteAction> acts = new ArrayList<>();
        acts.add(new RemoteAction(Icon.createWithResource(this, p ? R.drawable.ic_pause : R.drawable.ic_play),
                p ? I18n.t("Pausar") : I18n.t("Reproducir"), p ? I18n.t("Pausar") : I18n.t("Reproducir"),
                PendingIntent.getBroadcast(this, 10, new Intent(A_PIP_TOGGLE).setPackage(getPackageName()), fl)));
        if (mode != Mode.NONE)
            acts.add(new RemoteAction(Icon.createWithResource(this, R.drawable.ic_headphones), I18n.t("Solo audio"), I18n.t("Quitar la imagen y seguir escuchando"),
                    PendingIntent.getBroadcast(this, 11, new Intent(A_PIP_AUDIO).setPackage(getPackageName()), fl)));
        PictureInPictureParams.Builder b = new PictureInPictureParams.Builder()
                .setAspectRatio(shortsPip() ? shortsRatio() : new Rational(16, 9))
                .setActions(acts);
        // de dónde sale la ventana: así Android la anima desde el vídeo y no pone la pantalla negra con el icono
        android.graphics.Rect hint = pipHint();
        if (hint != null) b.setSourceRectHint(hint);
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(wantPip()).setSeamlessResizeEnabled(true);
        return b.build();
    }

    /** Un Short sonando sin el reproductor normal: la ventana flotante va en vertical. */
    private boolean shortsPip() { return shorts && mode == Mode.NONE && !fallback; }

    /** Rectángulo (en la ventana) que ocupa ahora la imagen que irá a la ventana flotante, con la misma proporción. */
    private android.graphics.Rect pipHint() {
        try {
            int[] loc = new int[2];
            float x, y, w, h;
            if (shortsPip()) {
                watch.getLocationInWindow(loc);
                x = shortsVr[0]; y = shortsVr[1]; w = shortsVr[2]; h = shortsVr[3];
                if (w <= 0 || h <= 0) return null;
                float r = Math.max(0.42f, Math.min(2.39f, w / h));
                if (Math.abs(w / h - r) > 0.001f) { float nw = h * r; x += (w - nw) / 2f; w = nw; }
            } else if (mode != Mode.NONE && playerBox.getVisibility() == View.VISIBLE) {
                android.graphics.Rect g = new android.graphics.Rect();
                if (!playerBox.getGlobalVisibleRect(g) || g.width() < 10) return null;
                int[] rl = new int[2];
                root.getLocationOnScreen(rl);
                root.getLocationInWindow(loc);
                x = g.left - rl[0]; y = g.top - rl[1]; w = g.width(); h = g.height();
                // recorte 16:9 centrado
                if (w / h > 16f / 9f) { float nw = h * 16f / 9f; x += (w - nw) / 2f; w = nw; }
                else { float nh = w * 9f / 16f; y += (h - nh) / 2f; h = nh; }
            } else return null;
            int l = Math.round(loc[0] + x), t = Math.round(loc[1] + y);
            return new android.graphics.Rect(l, t, l + Math.round(w), t + Math.round(h));
        } catch (Exception e) { return null; }
    }

    private Rational shortsRatio() {
        float w = shortsVr[2], h = shortsVr[3];
        if (w <= 0 || h <= 0) return new Rational(9, 16);
        float r = Math.max(0.42f, Math.min(2.39f, w / h));
        return new Rational(Math.round(r * 1000), 1000);
    }

    /** Rectángulo (px) de la imagen del Short en la página, para la ventana flotante. */
    private final float[] shortsVr = new float[4];

    /** En la ventana flotante solo se ve la imagen del Short: se ocultan los botones de YouTube. */
    private static final String PIP_SHORT_JS = "(function(on){var id='garbi-pipcss',st=document.getElementById(id);"
            + "if(!st){st=document.createElement('style');st.id=id;st.textContent="
            + "'html.garbi-pip ytm-reel-player-overlay-renderer,html.garbi-pip .reel-player-overlay-renderer,html.garbi-pip ytm-shorts-player-controls,"
            + "html.garbi-pip .player-controls-overlay,html.garbi-pip ytm-reel-player-header-renderer,html.garbi-pip ytm-pivot-bar-renderer,"
            + "html.garbi-pip .ytp-unmute,html.garbi-pip .reel-player-overlay-actions,html.garbi-pip .reel-player-overlay-main-content,"
            + "html.garbi-pip ytm-progress-bar,html.garbi-pip .shorts-progress-bar{opacity:0!important;transition:none!important}';"
            + "(document.head||document.documentElement).appendChild(st);}"
            + "document.documentElement.classList.toggle('garbi-pip',on);})";

    private long shortsFixAt;
    private int shortsNudges;
    /**
     * El Short tiene que ocupar la pantalla entera. Al volver de la ventana flotante (o de tener la app fuera) puede
     * quedarse encogido en una esquina por dos motivos: que la vista se quedara fijada al tamaño de la ventana pequeña,
     * o que la vista ya sea grande pero la página siga dibujándose al tamaño pequeño. Aquí se repasan los dos.
     */
    private void fixShortsSize(final boolean checkPage) { fixShortsSize(checkPage, true); }
    private void fixShortsSize(final boolean checkPage, boolean resetTf) {
        if (!shorts || inPip || root.getWidth() <= 0) return;
        W = root.getWidth(); H = root.getHeight();
        freezeWatchSize(true);
        if (resetTf && (watch.getScaleX() != 1f || watch.getScaleY() != 1f || watch.getTranslationX() != 0 || watch.getTranslationY() != 0)) {
            watch.setScaleX(1f); watch.setScaleY(1f); watch.setTranslationX(0); watch.setTranslationY(0);
        }
        if (!checkPage || SystemClock.uptimeMillis() - shortsFixAt < (resetTf ? 700 : 3000)) return;
        shortsFixAt = SystemClock.uptimeMillis();
        final float den = getResources().getDisplayMetrics().density;
        watch.evaluateJavascript("window.innerWidth+'x'+window.innerHeight", v -> {
            try {
                String[] q = unquote(v).split("x");
                float pw = Float.parseFloat(q[0]) * den, ph = Float.parseFloat(q[1]) * den;
                if (!shorts || inPip || W <= 0) return;
                if (pw >= W * .8f && ph >= H * .8f) { shortsNudges = 0; return; }
                if (++shortsNudges <= 4) {       // (con tope: si no fuera esto lo que pasa, no se queda dándole empujones sin fin)
                    DebugPanel.log("Short encogido (" + Math.round(pw) + "x" + Math.round(ph) + " de " + W + "x" + H + "): se recoloca");
                    // se le cambia el tamaño un punto y se le devuelve: obliga a la página a medirse otra vez
                    final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) watch.getLayoutParams();
                    lp.width = W; lp.height = H - 2; watch.setLayoutParams(lp);
                    ui.postDelayed(() -> {
                        if (!shorts || inPip) return;
                        lp.width = W; lp.height = H; watch.setLayoutParams(lp);
                        watch.evaluateJavascript("window.dispatchEvent(new Event('resize'))", null);
                    }, 60);
                }
            } catch (Exception ignored) { }
        });
    }

    /** Los Shorts se dibujan siempre a tamaño de pantalla: así la página no se recoloca al minimizar. */
    private void freezeWatchSize(boolean on) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) watch.getLayoutParams();
        int w = on ? W : ViewGroup.LayoutParams.MATCH_PARENT, h = on ? H : ViewGroup.LayoutParams.MATCH_PARENT;
        if (on && (W <= 0 || H <= 0)) return;
        if (lp.width != w || lp.height != h) { lp.width = w; lp.height = h; watch.setLayoutParams(lp); }
    }

    /** Ventana flotante con un Short: la página se queda igual y se amplía su vídeo para llenar la ventana. */
    private void fitShortInPip() {
        int pw = root.getWidth(), ph = root.getHeight();
        float vx = shortsVr[0], vy = shortsVr[1], vw = shortsVr[2], vh = shortsVr[3];
        if (vw <= 0 || vh <= 0) { vx = 0; vy = 0; vw = W; vh = H; }
        float s = Math.max(pw / vw, ph / vh);
        watch.setPivotX(0);
        watch.setPivotY(0);
        watch.setScaleX(s);
        watch.setScaleY(s);
        watch.setTranslationX(-vx * s + (pw - vw * s) / 2f);
        watch.setTranslationY(-vy * s + (ph - vh * s) / 2f);
    }

    private void updatePip() {
        if (Build.VERSION.SDK_INT < 26) return;
        try { setPictureInPictureParams(pipParams()); } catch (Exception ignored) { }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Build.VERSION.SDK_INT >= 26 && Build.VERSION.SDK_INT < 31 && wantPip() && !isInPictureInPictureMode()) {
            try { enterPictureInPictureMode(pipParams()); } catch (Exception ignored) { }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean pip, Configuration cfg) {
        super.onPictureInPictureModeChanged(pip, cfg);
        inPip = pip;
        if (pip) {
            hideSnackNow();
            closeSettings();
            // en la ventana flotante solo el vídeo: nada de comentarios, esqueletos ni tapas por encima
            commentsWasVisible = comments.getVisibility() == View.VISIBLE;
            if (commentsWasVisible) comments.setVisibility(View.INVISIBLE);
            if (commentsCover != null) commentsCover.setVisibility(View.GONE);
            if (watchSkel != null) { watchSkel.setVisibility(View.GONE); watchSkel.stop(); }
            shortsCover.setVisibility(View.GONE);
            if (mode != Mode.NONE) {
                showCtrl(false);
                upNext.setVisibility(View.GONE);
                miniOverlay.setVisibility(View.GONE);
                pill.setVisibility(View.GONE);
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) playerBox.getLayoutParams();
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                playerBox.setLayoutParams(lp);
                playerBox.setScaleX(1f); playerBox.setScaleY(1f);
                playerBox.setTranslationX(0); playerBox.setTranslationY(0);
                playerBox.setAlpha(1f);
                playerBox.setVisibility(View.VISIBLE);
                radius = 0;
                playerBox.invalidateOutline();
                seek.setVisibility(View.GONE);
                web.setVisibility(View.INVISIBLE);
                watch.setVisibility(View.INVISIBLE);
            } else if (shorts) {
                // Short en la ventana flotante: solo el vídeo, en vertical y ocupando toda la ventana
                web.setVisibility(View.INVISIBLE);
                shortsDl.setVisibility(View.GONE);
                shortsCast.setVisibility(View.GONE);
                shortsCover.setVisibility(View.GONE);
                watch.setVisibility(View.VISIBLE);
                watch.evaluateJavascript(PIP_SHORT_JS + "(true)", null);
                root.post(this::fitShortInPip);
                ui.postDelayed(() -> { if (inPip && shorts) fitShortInPip(); }, 300);
            }
        } else {
            if (shorts) {
                watch.evaluateJavascript(PIP_SHORT_JS + "(false)", null);
                watch.setScaleX(1f); watch.setScaleY(1f);
                watch.setTranslationX(0); watch.setTranslationY(0);
                if (mode == Mode.NONE) shortsCast.setVisibility(View.VISIBLE);
            }
            seek.setVisibility(View.VISIBLE);
            web.setVisibility(View.VISIBLE);
            if (commentsWasVisible) { comments.setVisibility(View.VISIBLE); commentsWasVisible = false; }
            if (fallback || shorts || mode == Mode.EXPANDED || mode == Mode.FULL) watch.setVisibility(View.VISIBLE);
            final Runnable refit = () -> {
                if (inPip) return;
                W = root.getWidth();
                H = root.getHeight();
                fixShortsSize(true);
                applyLayout();
            };
            root.post(() -> {
                refit.run();
                if (audioOnly && mode != Mode.NONE) { audioOnly = false; setAudioOnly(true); }
            });
            // al salir de la ventana flotante la ventana tarda en volver a su tamaño: se repasa cuando ya ha terminado de crecer
            ui.postDelayed(refit, 350);
            ui.postDelayed(refit, 900);
            ui.postDelayed(refit, 1800);
            ui.postDelayed(() -> {
                if (!started && !pipAudio) {
                    // ventana cerrada con la X: se para
                    web.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null);
                    if (fallback) endFallback(false);
                    if (mode != Mode.NONE) closePlayer();
                    PlaybackService.stop(this);
                }
            }, 400);
        }
    }

    // ======================================================================== reglas YouTube / enlaces

    static boolean isYouTube(String host) {
        return host.equals("youtube.com") || host.endsWith(".youtube.com") || host.equals("youtu.be")
                || host.endsWith(".youtu.be") || host.equals("youtube-nocookie.com") || host.endsWith(".youtube-nocookie.com");
    }

    static boolean allowedPage(Uri u) {
        String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
        if (isYouTube(h)) return true;
        if (h.equals("accounts.google.com") || h.equals("consent.google.com") || h.equals("gds.google.com")
                || h.matches("accounts\\.google\\.[a-z.]+")) return true;
        if (h.equals("www.google.com") || h.equals("google.com")) {
            String p = u.getPath() == null ? "" : u.getPath();
            return p.startsWith("/accounts") || p.startsWith("/sorry") || p.startsWith("/signin") || p.startsWith("/recaptcha");
        }
        return false;
    }

    static String externalTarget(Uri u) {
        String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
        if (!isYouTube(h)) return null;
        String p = u.getPath() == null ? "" : u.getPath();
        if (p.equals("/redirect") || p.startsWith("/redirect/")) {
            String q = u.getQueryParameter("q");
            if (q != null && q.startsWith("http")) return q;
        }
        return null;
    }

    static int tParam(Uri u) {
        String t = u.getQueryParameter("t");
        if (t == null) return 0;
        try {
            Matcher m = Pattern.compile("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s?)?").matcher(t);
            if (m.matches()) {
                int h = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
                int mi = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
                int s = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
                return h * 3600 + mi * 60 + s;
            }
        } catch (Exception ignored) { }
        return 0;
    }

    void openInChrome(String url) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        i.addCategory(Intent.CATEGORY_BROWSABLE);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        i.setPackage(CHROME);
        try {
            startActivity(i);
            snack(I18n.t("Abriendo en Chrome · ") + FilterEngine.hostOf(url), null, null, true);
        } catch (ActivityNotFoundException e) {
            // sin Chrome: a otro navegador, siempre nombrándolo (si YouTxuf recibe los enlaces, sin nombre volvería aquí)
            if (!LinkRouter.forward(this, Uri.parse(url), null)) Toast.makeText(this, I18n.t("No hay navegador para abrir el enlace"), Toast.LENGTH_SHORT).show();
        }
    }

    static final Pattern URL_IN_TEXT = Pattern.compile("https?://\\S+");

    private static final Pattern YT_TYPED = Pattern.compile("(?i)(https?://)?((?:[a-z0-9-]+\\.)*(?:youtube\\.com|youtu\\.be|youtube-nocookie\\.com))(/[^\\s]*)?");
    /** Si el texto del buscador es (o trae) un enlace de YouTube, lo devuelve completo; si es una búsqueda normal, null. */
    static String ytLinkFrom(String q) {
        if (q == null) return null;
        q = q.trim();
        if (q.regionMatches(true, 0, "vnd.youtube:", 0, 12) && q.indexOf(' ') < 0) return q;
        Matcher m = YT_TYPED.matcher(q);
        while (m.find()) {
            // no vale un trozo de otra palabra o de otra dirección («miyoutube.com», «noesyoutube.com/x»)
            if (m.start() > 0) { char c = q.charAt(m.start() - 1); if (!Character.isWhitespace(c) && c != '(' && c != '<' && c != '"') continue; }
            boolean scheme = m.group(1) != null, path = m.group(3) != null && m.group(3).length() > 1;
            boolean whole = m.start() == 0 && m.end() == q.length();
            // dentro de una frase solo cuenta si es claramente un enlace (con http o con ruta); «youtube.com no carga» es una búsqueda
            if (!whole && !scheme && !path) continue;
            String rest = m.group(3) == null ? "" : m.group(3).replaceAll("[)>\\].,;!\"']+$", "");
            return "https://" + m.group(2).toLowerCase(Locale.ROOT) + rest;
        }
        return wrappedYt(q);
    }

    /** Enlaces «de paso» de otras webs que llevan dentro uno de YouTube (los de los resultados de Google
     *  —google.com/url?url=…—, de Facebook, de acortadores con el destino a la vista…): devuelve el de YouTube. */
    static String wrappedYt(String text) {
        if (text == null) return null;
        Matcher m = URL_IN_TEXT.matcher(text);
        while (m.find()) {
            try {
                Uri u = Uri.parse(m.group());
                String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
                if (isYouTube(h) || !u.isHierarchical()) continue;
                for (String k : u.getQueryParameterNames()) {
                    String v = u.getQueryParameter(k);            // ya viene descodificado (%3F → ?, %3D → =)
                    if (v == null || !v.regionMatches(true, 0, "http", 0, 4) || v.indexOf(' ') >= 0) continue;
                    Matcher y = YT_TYPED.matcher(v);
                    if (y.matches() && y.group(1) != null) return "https://" + y.group(2).toLowerCase(Locale.ROOT) + (y.group(3) == null ? "" : y.group(3));
                }
            } catch (Exception ignored) { }
        }
        return null;
    }

    /** Enlaces de YouTube de cualquier forma (otras apps, «vnd.youtube:», sin cookies, /live/, /embed/…) → enlace normal. */
    static String normalizeYtUrl(String url) {
        try {
            String wrapped = wrappedYt(url);      // enlace de paso (Google…) con uno de YouTube dentro
            if (wrapped != null) url = wrapped;
            Uri u = Uri.parse(url);
            String sc = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            if (sc.equals("vnd.youtube") || sc.equals("youtube")) {
                String ssp = u.getSchemeSpecificPart() == null ? "" : u.getSchemeSpecificPart().replaceFirst("^//", "");
                Matcher m = java.util.regex.Pattern.compile("([A-Za-z0-9_-]{11})").matcher(ssp);
                if (ssp.contains("watch?") || ssp.contains("/")) {
                    Uri inner = Uri.parse("https://" + (ssp.startsWith("www.") || ssp.startsWith("m.") || ssp.startsWith("youtube.com") ? "" : "m.youtube.com/") + ssp);
                    String v = inner.getQueryParameter("v");
                    if (v != null) return "https://m.youtube.com/watch?v=" + v;
                    return inner.toString();
                }
                if (m.find()) return "https://m.youtube.com/watch?v=" + m.group(1);
                return HOME;
            }
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            String path = u.getPath() == null ? "" : u.getPath();
            if (host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com")) {
                Matcher m = java.util.regex.Pattern.compile("^/(?:embed|live|v|e|watch)/([A-Za-z0-9_-]{11})").matcher(path);
                if (m.find()) {
                    String t = u.getQueryParameter("t"), st = u.getQueryParameter("start");
                    return "https://m.youtube.com/watch?v=" + m.group(1) + (t != null ? "&t=" + t : st != null ? "&t=" + st : "");
                }
                if (host.endsWith("youtube-nocookie.com") || (!host.equals("youtube.com") && !host.equals("www.youtube.com") && !host.equals("m.youtube.com") && !host.equals("music.youtube.com")))
                    return u.buildUpon().authority("m.youtube.com").build().toString();   // gaming., tv., etc.
            }
        } catch (Exception ignored) { }
        return url;
    }

    // ---- que los enlaces de YouTxuf de otras apps se abran aquí
    /** ¿Android abre ya los enlaces de YouTube con esta app? (desde Android 12 hay que activarlo a mano) */
    boolean linksEnabled() { return linkState() == LINKS_OK; }

    /** Las direcciones que tienen que estar añadidas en «Abrir de forma predeterminada» para que no se escape ningún enlace. */
    static final String[] LINK_HOSTS = {"youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be"};
    /** Enlaces de prueba, uno por cada forma habitual: se mira qué app los abriría ahora mismo. */
    static final String[][] LINK_TESTS = {
            {I18n.t("Vídeos (www.youtube.com)"), "https://www.youtube.com/watch?v=dQw4w9WgXcQ"},
            {I18n.t("Enlaces cortos (youtu.be)"), "https://youtu.be/dQw4w9WgXcQ"},
            {I18n.t("Shorts y enlaces sin «www»"), "https://youtube.com/shorts/dQw4w9WgXcQ"},
            {I18n.t("Versión móvil (m.youtube.com)"), "https://m.youtube.com/watch?v=dQw4w9WgXcQ"}};
    static final int LINKS_OK = 0, LINKS_OFF = 1, LINKS_OFFICIAL = 2, LINKS_ASK = 3, LINKS_OTHER = 4;

    /** Direcciones que aún no están añadidas (Android 12+). Si «Abrir enlaces compatibles» está apagado, todas. */
    java.util.List<String> missingLinkHosts() {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (Build.VERSION.SDK_INT < 31) return out;
        try {
            android.content.pm.verify.domain.DomainVerificationManager dm = getSystemService(android.content.pm.verify.domain.DomainVerificationManager.class);
            android.content.pm.verify.domain.DomainVerificationUserState st = dm.getDomainVerificationUserState(getPackageName());
            if (st == null) return out;
            java.util.Map<String, Integer> map = st.getHostToStateMap();
            for (String h : LINK_HOSTS) {
                Integer v = map.get(h);
                if (!st.isLinkHandlingAllowed() || v == null || v == android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_NONE) out.add(h);
            }
        } catch (Exception e) { DebugPanel.log("enlaces: " + e); }
        return out;
    }

    boolean linkSwitchOff() {
        if (Build.VERSION.SDK_INT < 31) return false;
        try {
            android.content.pm.verify.domain.DomainVerificationUserState st = getSystemService(android.content.pm.verify.domain.DomainVerificationManager.class).getDomainVerificationUserState(getPackageName());
            return st != null && !st.isLinkHandlingAllowed();
        } catch (Exception e) { return false; }
    }

    boolean officialInstalled() { try { getPackageManager().getApplicationInfo("com.google.android.youtube", 0); return true; } catch (Exception e) { return false; } }

    /** ¿Sigue la app oficial de YouTube quedándose los enlaces? (lo que cuenta es quién los abriría hoy) */
    boolean officialTakesLinks() {
        for (String[] t : LINK_TESTS) if (isOfficialYt(linkHandler(t[1]))) return true;
        return false;
    }

    /** Qué app abriría ahora mismo ese enlace: su paquete; "" si Android preguntaría con cuál; null si no se sabe. */
    String linkHandler(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE);
            android.content.pm.ResolveInfo r = getPackageManager().resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (r == null || r.activityInfo == null) return null;
            String p = r.activityInfo.packageName, n = r.activityInfo.name == null ? "" : r.activityInfo.name;
            if ("android".equals(p) || p.contains("intentresolver") || n.contains("ResolverActivity") || n.contains("ChooserActivity")) return "";
            return p;
        } catch (Exception e) { return null; }
    }

    String appLabel(String pkg) {
        if (pkg == null) return I18n.t("no se sabe");
        if (pkg.isEmpty()) return I18n.t("Android pregunta con cuál");
        if (pkg.equals(getPackageName())) return "YouTxuf";
        try { return String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0))); } catch (Exception e) { return pkg; }
    }

    static boolean isOfficialYt(String pkg) { return pkg != null && (pkg.equals("com.google.android.youtube") || pkg.endsWith(".android.youtube")); }

    /** Estado real: no lo que dicen los ajustes, sino qué app abriría hoy cada tipo de enlace. */
    int linkState() {
        boolean ask = false, official = false, other = false;
        for (String[] t : LINK_TESTS) {
            String h = linkHandler(t[1]);
            if (h == null) { other = true; continue; }      // nadie visible para abrirlo: desde luego no es esta app
            if (h.equals(getPackageName())) continue;
            if (h.isEmpty()) ask = true; else if (isOfficialYt(h)) official = true; else other = true;
        }
        if (official) return LINKS_OFFICIAL;
        if (!missingLinkHosts().isEmpty()) return LINKS_OFF;
        if (ask) return LINKS_ASK;
        if (other) return LINKS_OTHER;
        return LINKS_OK;
    }

    LinkWizard linkWizard;
    TvLogin tvLogin;

    /** El vídeo se ha abierto en YouTxuf TV: aquí se pausa. */
    @Override public void castSentToTv() { pause(); }

    /** «Iniciar sesión en la tele»: escanear el QR de la tele o escribir su código. url = enlace del QR ya leído (o null). */
    void openTvLogin(String url) {
        if (tvLogin == null) tvLogin = new TvLogin(this, (ViewGroup) root);
        if (url != null) tvLogin.showUrl(url); else tvLogin.show();
    }

    void openLinkWizard() { openLinkWizard(null); }
    void openLinkWizard(Runnable onClose) {
        if (linkWizard == null) linkWizard = new LinkWizard(this, (ViewGroup) root);
        linkWizard.onClose = onClose;
        linkWizard.show();
    }

    private int lastLinkState = -1;
    /** Al volver a la app (p. ej. desde los ajustes de Android): si ya está arreglado, se dice; y la página de enlaces se repinta. */
    private void recheckLinks() {
        if (linkWizard != null) linkWizard.onResume();
        int st = linkState();
        if (appSettings != null) appSettings.linksChanged();
        if (lastLinkState > LINKS_OK && st == LINKS_OK && (linkWizard == null || !linkWizard.isOpen())) snack(I18n.t("Listo: los enlaces de YouTube se abren ya en YouTxuf"), null, null, false);
        lastLinkState = st;
    }

    boolean officialYoutubeActive() {
        try { return getPackageManager().getApplicationInfo("com.google.android.youtube", 0).enabled; } catch (Exception e) { return false; }
    }

    /** Ajustes de Android para que esta app abra los enlaces de YouTube. */
    void openLinkSettings() {
        try {
            Intent i = Build.VERSION.SDK_INT >= 31
                    ? new Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:" + getPackageName()))
                    : new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            try { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) { }
        }
    }

    /** Ajustes de la app oficial de YouTube (para quitarle «abrir enlaces compatibles»). */
    void openOfficialYtSettings() {
        try {
            Intent i = Build.VERSION.SDK_INT >= 31
                    ? new Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:com.google.android.youtube"))
                    : new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:com.google.android.youtube"));
            startActivity(i);
        } catch (Exception ignored) { }
    }

    /** Ficha de la app oficial de YouTube en los ajustes de Android (para desactivarla). */
    void openOfficialYtInfo() {
        try { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:com.google.android.youtube"))); } catch (Exception ignored) { }
    }

    /** Una vez (y cada vez que siga sin estar activado, como mucho cada 3 días): ofrece activarlo. */
    private void maybeAskLinks() {
        int st = linkState();
        lastLinkState = st;
        if (st == LINKS_OK) return;
        // la primera vez: el asistente, a pantalla completa
        if (!App.prefs.getBoolean("linkWizShown", false)) {
            App.prefs.edit().putBoolean("linkWizShown", true).putLong("askLinksAt", System.currentTimeMillis()).apply();
            ui.postDelayed(() -> { if (!isFinishing() && linkState() != LINKS_OK) openLinkWizard(); }, 150);
            return;
        }
        long last = App.prefs.getLong("askLinksAt", 0);
        if (System.currentTimeMillis() - last < 3L * 24 * 3600 * 1000) return;
        App.prefs.edit().putLong("askLinksAt", System.currentTimeMillis()).apply();
        String msg = st == LINKS_OFFICIAL ? I18n.t("Los enlaces de YouTube se los está quedando la app oficial")
                : st == LINKS_ASK ? I18n.t("Android aún pregunta con qué app abrir los enlaces de YouTube")
                : I18n.t("Los enlaces de YouTube de otras apps todavía no se abren en YouTxuf");
        ui.postDelayed(() -> snack(msg, "ARREGLAR", this::openLinkWizard, false), 1500);
    }

    private boolean handleIntent(Intent i) {
        if (i == null) return false;
        // toque en un aviso de YouTube: el vídeo, o solo el cajón de comentarios
        String nu = i.getStringExtra("garbiNotif");
        if (nu != null) {
            i.removeExtra("garbiNotif");
            if (web.getUrl() == null) web.loadUrl(HOME);
            Uri u = Uri.parse(nu);
            String id = u.getQueryParameter("v");
            if (id == null || id.isEmpty()) { if (!"/".equals(u.getPath())) web.loadUrl(nu); return true; }
            String lc = u.getQueryParameter("lc"), gq = u.getQueryParameter("gq");
            if ((lc != null && !lc.isEmpty()) || "1".equals(u.getQueryParameter("garbi_c")))
                ui.postDelayed(() -> openComments(id, lc == null ? "" : lc, gq == null ? "" : gq, "1".equals(u.getQueryParameter("gr"))), 300);
            else openWatch(id, 0);
            return true;
        }
        String url = null;
        if (Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) url = i.getData().toString();
        else if (Intent.ACTION_SEND.equals(i.getAction())) {
            String t = i.getStringExtra(Intent.EXTRA_TEXT);
            if (t != null) { Matcher m = URL_IN_TEXT.matcher(t); if (m.find()) url = m.group(); }
        }
        if (url == null) return false;
        {   // el QR de «iniciar sesión» de una tele (leído con la cámara del móvil, pegado o compartido): se confirma aquí
            String tvAct = TvLogin.activationUrl(url);
            if (tvAct != null) { if (web.getUrl() == null) web.loadUrl(HOME); openTvLogin(tvAct); return true; }
        }
        url = normalizeYtUrl(url);
        Uri u = Uri.parse(url);
        String ext = externalTarget(u);
        if (ext != null) { openInChrome(ext); return false; }
        if (allowedPage(u)) {
            String host = u.getHost() == null ? "" : u.getHost();
            String vid = null;
            if (host.endsWith("youtu.be") && u.getPath() != null && u.getPath().length() > 1) vid = u.getPath().substring(1);
            else if (!host.startsWith("music.") && "/watch".equals(u.getPath())) vid = u.getQueryParameter("v");
            if (!host.startsWith("music.") && u.getPath() != null && u.getPath().startsWith("/shorts/")) {
                if (web.getUrl() == null) web.loadUrl(HOME);
                openShorts(u.getPath().substring(8).replaceAll("[/?#].*$", ""));
                return true;
            }
            if (vid != null && !vid.isEmpty()) {
                if (web.getUrl() == null) web.loadUrl(HOME);
                openWatch(vid, tParam(u));
                return true;
            }
            web.loadUrl(url);
            return true;
        }
        openInChrome(url);
        return false;
    }

    // ---- enlace copiado: si al volver a la app hay un enlace de YouTube en el portapapeles, se ofrece abrirlo
    private static final Pattern YT_CLIP = Pattern.compile("https?://(?:www\\.|m\\.|music\\.)?(?:youtube\\.com/(?:watch\\?[^\\s]*v=|shorts/|live/)|youtu\\.be/)[^\\s]+", Pattern.CASE_INSENSITIVE);
    static volatile long clipOwnAt;      // cuándo copió la propia app un enlace (ese no se ofrece)

    private void checkClipboard() {
        if (!App.prefs.getBoolean("clipOffer", true) || inPip || !hasWindowFocus()) return;
        if (!splashGone || (login != null && login.isOpen())) return;
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            android.content.ClipDescription d = cm.getPrimaryClipDescription();
            if (d == null || !(d.hasMimeType("text/plain") || d.hasMimeType("text/html"))) return;
            // cada cosa copiada se mira una sola vez (Android avisa cuando una app lee el portapapeles)
            long ts = d.getTimestamp();
            if (ts != 0 && ts == App.prefs.getLong("clipTs", -1)) return;
            App.prefs.edit().putLong("clipTs", ts).apply();
            if (Math.abs(System.currentTimeMillis() - clipOwnAt) < 4000 || Math.abs(ts - clipOwnAt) < 4000) return;
            if (Build.VERSION.SDK_INT >= 31) {
                // el sistema ya sabe si lo copiado parece un enlace: si no lo es, ni se lee
                try {
                    if (d.getClassificationStatus() == android.content.ClipDescription.CLASSIFICATION_COMPLETE
                            && d.getConfidenceScore(android.view.textclassifier.TextClassifier.TYPE_URL) < 0.3f) return;
                } catch (Exception ignored) { }
            }
            android.content.ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return;
            CharSequence cs = cd.getItemAt(0).coerceToText(this);
            if (cs == null || cs.length() > 2000) return;
            Matcher m = YT_CLIP.matcher(cs);
            if (!m.find()) return;
            final String url = m.group();
            Uri u = Uri.parse(normalizeYtUrl(url));
            String v = u.getQueryParameter("v");
            if (v == null && u.getHost() != null && u.getHost().endsWith("youtu.be") && u.getPath() != null && u.getPath().length() > 1) v = u.getPath().substring(1);
            if (v != null && v.equals(curId) && mode != Mode.NONE) return;      // es el que ya estás viendo
            snack(I18n.t("Tienes copiado un enlace de YouTube"), "ABRIR", () -> handleIntent(new Intent(Intent.ACTION_VIEW, Uri.parse(url))), false);
        } catch (Exception e) { DebugPanel.log("portapapeles: " + e); }
    }

    private final Runnable clipCheck = this::checkClipboard;

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        ui.removeCallbacks(clipCheck);
        if (has) ui.postDelayed(clipCheck, splashGone ? 600 : 7000);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!splashGone) { pendingLaunch = intent; return; }      // llega otro enlace durante la animación: espera a que acabe
        handleIntent(intent);
    }

    private String asset(String name) {
        try (InputStream in = getAssets().open(name)) {
            byte[] b = new byte[in.available()];
            int off = 0, n;
            while (off < b.length && (n = in.read(b, off, b.length - off)) > 0) off += n;
            return new String(b, 0, off, StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }

    static int inferType(WebResourceRequest r, String url) {
        String p = url;
        int q = p.indexOf('?');
        if (q >= 0) p = p.substring(0, q);
        int h = p.indexOf('#');
        if (h >= 0) p = p.substring(0, h);
        p = p.toLowerCase(Locale.ROOT);
        int dot = p.lastIndexOf('.');
        if (dot > p.lastIndexOf('/')) {
            switch (p.substring(dot + 1)) {
                case "js": case "mjs": return FilterEngine.SCRIPT;
                case "css": return FilterEngine.STYLESHEET;
                case "png": case "jpg": case "jpeg": case "gif": case "webp": case "svg": case "ico": case "avif": case "bmp":
                    return FilterEngine.IMAGE;
                case "woff": case "woff2": case "ttf": case "otf": case "eot": return FilterEngine.FONT;
                case "mp4": case "webm": case "m3u8": case "mp3": case "m4a": case "ogg": case "mpd": case "m4s":
                    return FilterEngine.MEDIA;
            }
        }
        Map<String, String> hd = r.getRequestHeaders();
        String acc = hd == null ? null : hd.get("Accept");
        if (acc != null) {
            if (acc.startsWith("text/css")) return FilterEngine.STYLESHEET;
            if (acc.startsWith("image/")) return FilterEngine.IMAGE;
            if (acc.startsWith("text/html")) return FilterEngine.SUBDOC;
            if (acc.contains("javascript")) return FilterEngine.SCRIPT;
        }
        return FilterEngine.UNKNOWN;
    }

    static WebResourceResponse empty(int type) {
        String mime = type == FilterEngine.SCRIPT ? "text/javascript" : type == FilterEngine.STYLESHEET ? "text/css"
                : type == FilterEngine.SUBDOC ? "text/html" : type == FilterEngine.IMAGE ? "image/gif" : "text/plain";
        WebResourceResponse r = new WebResourceResponse(mime, "utf-8", new ByteArrayInputStream(new byte[0]));
        Map<String, String> h = new HashMap<>();
        h.put("Access-Control-Allow-Origin", "*");
        h.put("Cache-Control", "no-store");
        r.setResponseHeaders(h);
        return r;
    }

    private void handlePopup(String url, boolean gesture) {
        if (url == null || url.isEmpty() || url.startsWith("about:")) return;
        FilterEngine e = App.engine();
        String host = FilterEngine.hostOf(url);
        if (e != null && (e.hostListed(host) || e.shouldBlock(url, "m.youtube.com", FilterEngine.UNKNOWN))) {
            App.total.incrementAndGet();
            return;
        }
        Uri u = Uri.parse(url);
        String ext = externalTarget(u);
        String exp = expectedUrl;
        boolean tapped = gesture && exp != null && SystemClock.uptimeMillis() - expectedAt < 4000 && sameUrl(exp, url);
        final String target = ext != null ? ext : url;
        Uri tu = Uri.parse(target);
        if (allowedPage(tu)) {
            if (!gesture) return;
            String tv = "/watch".equals(tu.getPath()) ? tu.getQueryParameter("v") : null;
            if (tv != null && !String.valueOf(tu.getHost()).startsWith("music.")) openWatch(tv, tParam(tu));
            else openBrowse(target);
            return;
        }
        if (tapped) { expectedUrl = null; openInChrome(target); return; }
        snack(I18n.t("Ventana emergente bloqueada · ") + FilterEngine.hostOf(target), "CHROME", () -> openInChrome(target), false);
    }

    static boolean sameUrl(String a, String b) { return strip(a).equals(strip(b)); }

    static String strip(String u) {
        u = u.replaceFirst("^https?://", "").replaceFirst("#.*$", "");
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private void openExternalScheme(String url) {
        try {
            Intent i;
            if (url.startsWith("intent:")) {
                i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                String pkg = i.getPackage();
                String fb = i.getStringExtra("browser_fallback_url");
                if ("com.google.android.youtube".equals(pkg) || (i.getScheme() != null && i.getScheme().startsWith("vnd.youtube"))) return;
                i.addCategory(Intent.CATEGORY_BROWSABLE);
                i.setComponent(null);
                i.setSelector(null);
                try { startActivity(i); }
                catch (ActivityNotFoundException ex) { if (fb != null && fb.startsWith("http")) openInChrome(fb); }
                return;
            }
            if (url.startsWith("http://") || url.startsWith("https://")) { openInChrome(url); return; }
            i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(i);
        } catch (Exception ex) {
            Toast.makeText(this, I18n.t("No hay ninguna app para abrir esto"), Toast.LENGTH_SHORT).show();
        }
    }

    // ======================================================================== navegación de la página

    /** Página de navegación: nunca muestra la página de un vídeo (los vídeos van en su capa). */
    private void onBrowseUrl(String url) {
        Uri u = Uri.parse(url);
        String path = u.getPath() == null ? "" : u.getPath();
        mainPath = path;
        boolean music = "music.youtube.com".equals(u.getHost());
        if (music) {
            musicPage = true;
            if (path.startsWith("/watch") && mode != Mode.NONE) closePlayer();   // que no suenen dos cosas a la vez
            if (path.startsWith("/watch") && fallback) endFallback(false);
            if (!path.startsWith("/watch")) mainPlaying = false;
            onPlaybackChanged();
            return;
        }
        if (musicPage) { musicPage = false; mainPlaying = false; onPlaybackChanged(); }
        if (path.startsWith("/shorts/")) {
            String sid = path.substring(8).replaceAll("[/?#].*$", "");
            if (web.canGoBack()) web.goBack(); else web.loadUrl(HOME);
            openShorts(sid);
            return;
        }
        if (path.startsWith("/watch")) {
            // se coló una navegación al vídeo: la página vuelve atrás (a donde estaba) y el vídeo se abre encima
            String id = u.getQueryParameter("v");
            if (web.canGoBack()) web.goBack(); else web.loadUrl(HOME);
            if (id != null) openWatch(id, tParam(u));
        }
    }

    /** Página del vídeo: vídeos relacionados se reproducen; cualquier otra cosa va a la navegación. */
    private void onWatchUrl(String url) {
        Uri u = Uri.parse(url);
        String path = u.getPath() == null ? "" : u.getPath();
        watchPath = path;
        if (shorts) {
            if (path.startsWith("/shorts/") || url.startsWith("about:")) return;      // deslizar entre Shorts
            if (path.startsWith("/watch") && u.getQueryParameter("v") != null) {
                String vid = u.getQueryParameter("v");
                closeShorts();
                ui.postDelayed(() -> openWatch(vid, tParam(u)), 280);
            } else { openBrowse(url); closeShorts(); }
            return;
        }
        if (path.startsWith("/shorts/")) {
            String sid = path.substring(8).replaceAll("[/?#].*$", "");
            openShorts(sid);
            return;
        }
        if (path.startsWith("/watch")) {
            String id = u.getQueryParameter("v");
            if (id == null || id.isEmpty()) return;
            watchId = id;
            if (fallback) {
                if (id.equals(fallbackId)) return;
                endFallback(true);          // se eligió otro vídeo: vuelve el reproductor de Garbi
                watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.watch(true)", null);
                openVideo(id, tParam(u));
                return;
            }
            watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.watch(true)", null);
            if (!id.equals(curId)) openVideo(id, tParam(u));
        } else if (!url.startsWith("about:") && !path.isEmpty()) {
            openBrowse(url);
            if (watch.canGoBack()) watch.goBack(); else if (!curId.isEmpty()) watch.loadUrl(watchUrl(curId, 0));
        }
    }

    /** Ir a una página (canal, búsqueda…) desde la página del vídeo: el vídeo se minimiza. */
    private long watchBlankAt = 0;
    private boolean watchFresh = false;
    /** La página del vídeo se vacía (al cerrar el vídeo). Se apunta cuándo, para distinguirlo de un vaciado que nadie ha pedido. */
    private void watchBlank() { watchBlankAt = SystemClock.elapsedRealtime(); watch.loadUrl("about:blank"); }

    final StringBuilder replyTr = new StringBuilder();
    volatile long replyT0 = 0;
    void replyTrace(String s) {
        if (replyT0 == 0 || SystemClock.elapsedRealtime() - replyT0 > 9000) return;
        synchronized (replyTr) { if (replyTr.length() < 60000) replyTr.append(SystemClock.elapsedRealtime() - replyT0).append(": ").append(s).append("\n"); }
    }

    private void openBrowse(String url) {
        replyTrace("nativo: openBrowse " + url);
        Uri u = Uri.parse(url);
        Uri cur = web.getUrl() == null ? null : Uri.parse(web.getUrl());
        boolean same = cur != null && String.valueOf(u.getPath()).equals(String.valueOf(cur.getPath()))
                && String.valueOf(u.getQuery()).equals(String.valueOf(cur.getQuery()));
        if (!same) web.loadUrl(url);
        if (fallback) endFallback(true);
        if (mode == Mode.EXPANDED) minimize(false);
        else if (mode == Mode.FULL) exitFull();
    }

    /** El vídeo no se deja incrustar: se usa el reproductor de la propia página de YouTube. */
    /** El vídeo no se deja incrustar: se ve con el reproductor de su propia página (capa del vídeo). */
    private void useFallback() {
        if (mode == Mode.NONE) return;
        String id = curId;
        fallback = true;
        fallbackId = id;
        Mode was = mode;
        if (enterAnim != null) enterAnim.cancel();
        if (fracAnim != null) fracAnim.cancel();
        hideWatchSkel(); hideGate();
        mode = Mode.NONE;
        audioOnly = false;
        hidePill();
        player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null);
        playerBox.setVisibility(View.GONE);
        miniOverlay.setVisibility(View.GONE);
        if (was == Mode.FULL) exitFullLayout();
        player.loadUrl("about:blank");
        playerReady = false;
        curId = "";
        watch.setVisibility(View.VISIBLE);
        watch.animate().translationY(0).setDuration(260).start();
        watchShown = true;
        watchId = id;
        if (watchPath.startsWith("/watch")) {
            watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.watch(false)", null);
            watch.reload();
        } else watch.loadUrl(watchUrl(id, 0));
        snack(I18n.t("Este vídeo solo se puede ver en la página de YouTxuf"), null, null, false);
        onPlaybackChanged();
    }

    private void endFallback(boolean keepPage) {
        if (!fallback) return;
        fallback = false;
        watchPlaying = false;
        watch.evaluateJavascript("window.__garbiCtl&&__garbiCtl.pauseAll()", null);
        if (!keepPage) {
            hideWatchLayer(true);
            ui.postDelayed(() -> { if (!fallback && !shorts && mode == Mode.NONE) { watchBlank(); watchId = ""; } }, 320);
        }
        onPlaybackChanged();
    }

    private class Client extends WebViewClient {
        final int role;
        final boolean isPlayer;
        Client(int role) { this.role = role; this.isPlayer = role == R_PLAYER; }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            String url = req.getUrl().toString();
            if (!url.startsWith("http") || req.isForMainFrame()) return null;
            String host = req.getUrl().getHost();
            // la página escondida (o la de YouTube) pide sus enlaces de vídeo: se apuntan para poder descargarlo
            if (host != null && host.endsWith("googlevideo.com") && url.contains("/videoplayback")) {
                if (role == R_PLAYER && (watchEng || deskEng)) eus.garbi.dl.Sniff.seen(curId, url);
                else if (role == R_WATCH && fallback) eus.garbi.dl.Sniff.seen(watchId, url);
            }
            // con el reproductor de Garbi encima, el vídeo de la página no se descarga (ni suena dos veces)
            if (((role == R_WATCH && !fallback && !shorts) || role == R_COMMENTS) && host != null && host.endsWith("googlevideo.com") && url.contains("videoplayback")) {
                return empty(FilterEngine.MEDIA);
            }
            // directo en nuestro reproductor: lista y trozos de la emisión pasan por aquí para añadir el permiso CORS
            if (role == R_PLAYER && directLive && host != null && (host.endsWith("googlevideo.com") || host.endsWith("youtube.com") && url.contains("/api/manifest/"))
                    && "GET".equalsIgnoreCase(req.getMethod())) {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                    c.setConnectTimeout(15000); c.setReadTimeout(30000);
                    c.setRequestProperty("User-Agent", eus.garbi.dl.Extract.UA);
                    String rg = req.getRequestHeaders() == null ? null : req.getRequestHeaders().get("Range");
                    if (rg != null) c.setRequestProperty("Range", rg);
                    int code = c.getResponseCode();
                    String ct = c.getContentType() == null ? "application/octet-stream" : c.getContentType();
                    String mime = ct.split(";")[0].trim();
                    java.util.Map<String, String> hd = new java.util.HashMap<>();
                    hd.put("Access-Control-Allow-Origin", "*");
                    hd.put("Access-Control-Expose-Headers", "Content-Length, Content-Range");
                    hd.put("Cache-Control", "no-cache");
                    java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                    if (in == null) in = new java.io.ByteArrayInputStream(new byte[0]);
                    return new WebResourceResponse(mime, null, code, code == 206 ? "Partial Content" : code >= 400 ? "Error" : "OK", hd, in);
                } catch (Exception ex) { return null; }
            }
            FilterEngine e = App.engine(4000);
            if (e == null) return null;
            int type = inferType(req, url);
            if (e.shouldBlock(url, "m.youtube.com", type)) {
                App.total.incrementAndGet();
                return empty(type);
            }
            return null;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            String url = u.toString();
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            boolean http = scheme.equals("http") || scheme.equals("https");
            boolean inner = http || scheme.equals("about") || scheme.equals("data") || scheme.equals("blob") || scheme.equals("javascript");
            if (!req.isForMainFrame()) return !inner;
            if (role == R_WATCH && replyT0 > 0) replyTrace("nativo: petición de ir a " + url + " dedo=" + req.hasGesture() + " redir=" + req.isRedirect());
            if (isPlayer) {
                // la página escondida (vídeos que no se dejan insertar) puede redirigir dentro de YouTube
                boolean engPage = (watchEng || deskEng) && (url.startsWith("https://m.youtube.com/") || url.startsWith("https://www.youtube.com/"));
                return !(url.startsWith("about:") || url.startsWith("https://www.youtube.com/embed/") || engPage);
            }
            if (http) {
                String ext = externalTarget(u);
                if (ext != null) { openInChrome(ext); return true; }
                if (allowedPage(u)) {
                    String p = u.getPath() == null ? "" : u.getPath();
                    if (role == R_COMMENTS) {
                        if (p.startsWith("/watch") || p.startsWith("/live_chat")) return false;
                        closeComments();
                        if (p.startsWith("/shorts/")) { openShorts(p.substring(8).replaceAll("[/?#].*$", "")); return true; }
                        if (isYouTube(String.valueOf(u.getHost()))) { web.loadUrl(url); return true; }
                        return false;
                    }
                    if (role == R_WATCH) {
                        if (shorts && p.startsWith("/shorts/")) { watchPath = p; return false; }
                        if (!p.startsWith("/watch") && isYouTube(String.valueOf(u.getHost()))) { openBrowse(url); if (shorts) closeShorts(); return true; }
                        watchPath = p;
                        return false;
                    }
                    if (p.startsWith("/watch") && !"music.youtube.com".equals(u.getHost()) && u.getQueryParameter("v") != null) {
                        String lc = u.getQueryParameter("lc"), gq = u.getQueryParameter("gq");
                        if ("1".equals(u.getQueryParameter("garbi_c")) || (lc != null && !lc.isEmpty())) {
                            openComments(u.getQueryParameter("v"), lc == null ? "" : lc, gq == null ? "" : gq, "1".equals(u.getQueryParameter("gr")));
                            return true;
                        }
                        noteList(u.getQueryParameter("v"), u.getQueryParameter("list"));
                        openWatch(u.getQueryParameter("v"), tParam(u));
                        return true;
                    }
                    if (p.startsWith("/shorts/") && !"music.youtube.com".equals(u.getHost())) {
                        openShorts(p.substring(8).replaceAll("[/?#].*$", ""));
                        return true;
                    }
                    mainPath = p;
                    musicPage = "music.youtube.com".equals(u.getHost());
                    return false;
                }
                if (req.hasGesture() || req.isRedirect()) openInChrome(url);
                else snack(I18n.t("Enlace externo bloqueado · ") + FilterEngine.hostOf(url), "CHROME", () -> openInChrome(url), false);
                return true;
            }
            if (inner) return false;
            if (scheme.startsWith("vnd.youtube") || scheme.equals("youtube")) return true;
            if (!req.hasGesture()) return true;
            openExternalScheme(url);
            return true;
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            if (role == R_WATCH && replyT0 > 0) replyTrace("nativo: EMPIEZA PÁGINA " + url);
            if (role == R_WATCH) watchFresh = url != null && url.startsWith("http");
            /* La página del vídeo se ha ido sola a la página vacía (un «atrás» de más de YouTube al cerrar un menú o un cuadro):
               con el vídeo abierto eso deja la pantalla en negro. Se vuelve a cargar la del vídeo. */
            if (role == R_WATCH && url != null && url.startsWith("about:") && mode != Mode.NONE && !shorts && !curId.isEmpty()
                    && SystemClock.elapsedRealtime() - watchBlankAt > 3000) {
                DebugPanel.log("watch → about:blank sin pedirlo: se recarga");
                final String id = curId;
                ui.post(() -> { if (mode != Mode.NONE && id.equals(curId)) { watchId = id; watch.loadUrl(watchUrl(id, 0)); } });
            }
            if (isPlayer && url != null && (url.contains("youtube.com/embed/") || url.contains("youtube.com/watch"))) view.evaluateJavascript(playerCtlJs, null);
            if (role == R_BROWSE && url != null && url.startsWith("http")) {
                Uri pu = Uri.parse(url);
                String p = pu.getPath();
                mainPath = p == null ? "" : p;
                musicPage = "music.youtube.com".equals(pu.getHost());
            } else if (role == R_WATCH && url != null && url.startsWith("http")) {
                String p = Uri.parse(url).getPath();
                watchPath = p == null ? "" : p;
            }
            if (!docStart) view.evaluateJavascript(injectJs, null);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (isPlayer && url != null && (url.contains("youtube.com/embed/") || url.contains("youtube.com/watch"))) view.evaluateJavascript(playerCtlJs, null);
            if (!docStart) view.evaluateJavascript(injectJs, null);
            /* detrás de la página del vídeo no debe quedar nada en el historial (la página vacía de cuando no había vídeo):
               así un «atrás» de más de YouTube no puede sacarla de su sitio */
            /* OJO: este aviso llega también cada vez que YouTube abre un menú o un cuadro (#bottom-sheet…), y borrar el historial
               entonces deja esos menús sin poder cerrarse. Solo se borra una vez por carga de verdad, y nunca con un menú abierto. */
            if (role == R_WATCH && replyT0 > 0) replyTrace("nativo: fin de carga " + url + " (limpiar=" + watchFresh + ")");
            if (role == R_WATCH && watchFresh && url != null && url.startsWith("http")) {
                watchFresh = false;
                if (!url.contains("#")) { try { view.clearHistory(); } catch (Exception ignored) { } }
            }
            if (role == R_BROWSE) {
                DebugPanel.log("loaded " + url);
                if (loginCover) { loginCover = false; ui.removeCallbacks(navReveal); ui.postDelayed(navReveal, url != null && isYouTube(FilterEngine.hostOf(url)) ? 1500 : 200); }
                maybeDismissSplash(); syncChrome(); if (chrome != null) chrome.applyPageClasses();
                if (url != null && isYouTube(FilterEngine.hostOf(url)) && LoginScreen.checkReturn()) {
                    CookieManager.getInstance().flush();
                    appSnack(LoginScreen.pendingEmail.isEmpty() ? I18n.t("Sesión iniciada") : I18n.t("Sesión iniciada como ") + LoginScreen.pendingEmail);
                    if (pendingGateId != null) { final String gid = pendingGateId; pendingGateId = null; ui.postDelayed(() -> openWatch(gid, 0), 700); }   // el vídeo que pedía sesión
                }
            }
            if (App.total.get() % 20 == 0) App.saveTotal();
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            if (role == R_WATCH && replyT0 > 0) replyTrace("nativo: historial → " + url + (isReload ? " (recarga)" : ""));
            if (isPlayer || url == null || !url.startsWith("http")) return;
            if (role == R_BROWSE) { DebugPanel.log("nav " + url); onBrowseUrl(url); syncChrome(); } else if (role == R_WATCH) onWatchUrl(url);
        }
    }

    static Bitmap blackPoster() {
        Bitmap b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
        b.eraseColor(0xFF000000);
        return b;
    }

    private class Chrome extends WebChromeClient {
        @Override public Bitmap getDefaultVideoPoster() { return blackPoster(); }

        @Override
        public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
            if (m.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR)
                DebugPanel.log("console " + m.message() + " @" + String.valueOf(m.sourceId()).replaceAll(".*/", "") + ":" + m.lineNumber());
            return super.onConsoleMessage(m);
        }

        @Override
        public void onProgressChanged(WebView view, int p) {
            if (p >= 70) maybeDismissSplash();
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            final WebView tmp = new WebView(MainActivity.this);
            final boolean[] done = {false};
            tmp.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                    if (!done[0]) { done[0] = true; handlePopup(r.getUrl().toString(), isUserGesture); }
                    ui.post(tmp::destroy);
                    return true;
                }

                @Override
                public void onPageStarted(WebView v, String url, Bitmap f) {
                    if (!done[0] && url != null && !url.startsWith("about:")) {
                        done[0] = true;
                        v.stopLoading();
                        handlePopup(url, isUserGesture);
                        ui.post(tmp::destroy);
                    }
                }
            });
            WebView.WebViewTransport t = (WebView.WebViewTransport) resultMsg.obj;
            t.setWebView(tmp);
            resultMsg.sendToTarget();
            ui.postDelayed(() -> { if (!done[0]) { done[0] = true; try { tmp.destroy(); } catch (Exception ignored) { } } }, 8000);
            return true;
        }

        @Override
        public void onShowCustomView(View view, CustomViewCallback cb) {
            if (customView != null) { cb.onCustomViewHidden(); return; }
            // gesto de YouTube en la página (deslizar hacia arriba): pasa a la pantalla completa de nuestro reproductor
            if (!fallback && !shorts && (mode == Mode.EXPANDED || mode == Mode.MINI || mode == Mode.FULL)) {
                try { cb.onCustomViewHidden(); } catch (Exception ignored) { }
                watch.evaluateJavascript("try{document.fullscreenElement&&document.exitFullscreen()}catch(e){}", null);
                ui.post(() -> { if (mode != Mode.FULL) enterFull(); });
                return;
            }
            customView = view;
            customCallback = cb;
            fullscreen.addView(view, new FrameLayout.LayoutParams(-1, -1));
            fullscreen.setVisibility(View.VISIBLE);
            immersive(true);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }

        @Override
        public void onHideCustomView() { exitPageFullscreen(); }

        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
            if (fileCallback != null) fileCallback.onReceiveValue(null);
            fileCallback = cb;
            try { startActivityForResult(params.createIntent(), 42); }
            catch (Exception e) { fileCallback = null; return false; }
            return true;
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) { grantDrm(request); }

        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
            callback.invoke(origin, false, false);
        }
    }

    private void exitPageFullscreen() {
        if (customView == null) return;
        fullscreen.removeView(customView);
        fullscreen.setVisibility(View.GONE);
        customView = null;
        if (customCallback != null) customCallback.onCustomViewHidden();
        customCallback = null;
        immersive(false);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    }

    @SuppressWarnings("deprecation")
    private void immersive(boolean on) {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c == null) return;
            if (on) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            } else c.show(WindowInsets.Type.systemBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(on ? View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_BACKUP_SAVE || req == REQ_BACKUP_OPEN) { if (res == RESULT_OK && data != null) backupResult(req, data.getData()); return; }
        if (req == LoginScreen.REQ_PICK) { if (res == RESULT_OK && login != null) login.onPicked(data); return; }
        if (req == AppChrome.REQ_VOICE && res == RESULT_OK && data != null && chrome != null) {
            java.util.ArrayList<String> r = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) chrome.onVoiceResult(r.get(0));
            return;
        }
        if (req == 42 && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCallback = null;
        }
    }

    // ======================================================================== puente JS

    private class Bridge {
        final int role;
        final boolean isPlayer;
        Bridge(int role) { this.role = role; this.isPlayer = role == R_PLAYER; }

        @JavascriptInterface
        public String cfg(String href, boolean top) {
            String host = FilterEngine.hostOf(href == null ? "" : href);
            FilterEngine e = App.engine(3000);
            boolean on = e != null;
            boolean yt = isYouTube(host);
            String rn = role == R_BROWSE ? "browse" : role == R_WATCH ? "watch" : role == R_COMMENTS ? "comments" : "player";
            return "{\"on\":" + on + ",\"light\":" + Th.light + ",\"yt\":" + yt + ",\"role\":\"" + rn + "\",\"hold\":" + (role == R_WATCH && !fallback && !shorts && !host.startsWith("music."))
                    + ",\"extraCss\":" + FilterEngine.json(yt ? ytCss + (role == R_WATCH && !host.startsWith("music.") ? WATCH_CSS : "")
                            + (role == R_PLAYER ? PLAYER_CSS : "") + (role == R_COMMENTS ? COMMENTS_CSS : "") : "")
                    + (role == R_COMMENTS || role == R_WATCH ? ",\"c5\":" + App.prefs.getBoolean("comments5", true) + ",\"cdump\":" + App.prefs.getBoolean("commentsDump", false)
                            + ",\"sdump\":" + App.prefs.getBoolean("shortsDump", false) + ",\"rtest\":" + false : "")
                    + ",\"lang\":\"" + I18n.lang() + "\",\"hl\":\"" + I18n.hl() + "\",\"tr\":" + I18n.jsMap()
                    + ",\"proc\":" + (on ? e.procFor(host) : "[]") + "}";
        }

        @JavascriptInterface
        public String css(String host) {
            FilterEngine e = App.engine();
            return e == null ? "" : e.cssFor(host == null ? "" : host.toLowerCase(Locale.ROOT));
        }

        @JavascriptInterface
        public void popup(String url, boolean gesture) { if (!isPlayer) ui.post(() -> handlePopup(url, false)); }

        @JavascriptInterface
        public void expect(String url) {
            expectedUrl = url;
            expectedAt = SystemClock.uptimeMillis();
        }

        @JavascriptInterface
        public void pick(String host, String sel) { }

        @JavascriptInterface
        public void state(String json) {
            if (isPlayer) return;
            try {
                JSONObject o = new JSONObject(json);
                ui.post(() -> { if (role == R_BROWSE) onBrowseState(o); else if (role == R_WATCH) onWatchState(o); });
            } catch (Exception ignored) { }
        }

        /** Toque en un vídeo de la página de navegación: se abre encima, sin mover la página. */
        @JavascriptInterface
        public void openWatch(String href) {
            if (role != R_BROWSE || href == null) return;
            Uri u = Uri.parse(href);
            String id = u.getQueryParameter("v");
            if (id == null || id.isEmpty()) return;
            String lc = u.getQueryParameter("lc");
            ui.post(() -> {
                String gq = u.getQueryParameter("gq"), gr = u.getQueryParameter("gr");
                if ((lc != null && !lc.isEmpty()) || "1".equals(u.getQueryParameter("garbi_c")))
                    openComments(id, lc == null ? "" : lc, gq == null ? "" : gq, "1".equals(gr));   // aviso de comentario: solo los comentarios
                else { noteList(id, u.getQueryParameter("list")); MainActivity.this.openWatch(id, tParam(u)); }
            });
        }

        /** La lista de reproducción desde la que se ha abierto este vídeo (vacío si no venía de ninguna). */
        @JavascriptInterface
        public String listFor(String vid) { return vid != null && vid.equals(listVid) ? listId : ""; }

        /** Short tocado en la página de un canal: de qué fila viene, para que al deslizar sigan los de ese canal. */
        @JavascriptInterface
        public void noteShortSeq(String vid, String seq, String params) { seqVid = vid == null ? "" : vid; seqSp = seq == null ? "" : seq; seqP = params == null ? "" : params; }
        /** Prueba de los Shorts de un canal: lo que vio la página de navegación al tocarlo (una sola vez). */
        @JavascriptInterface
        public void noteShortDiag(String vid, String s) { diagVid = vid == null ? "" : vid; diagStr = s == null ? "" : s; }
        @JavascriptInterface
        public String shortDiagFor(String vid) { return ""; }   // la prueba ya terminó
        /** Los Shorts que van detrás en la página del canal (sus datos), para ponerlos al deslizar. */
        @JavascriptInterface
        public void noteShortNext(String vid, String json) { nextVid = vid == null ? "" : vid; nextJson = json == null ? "" : json; }
        @JavascriptInterface
        public String shortNextFor(String vid) { return vid != null && vid.equals(nextVid) ? nextJson : ""; }
        @JavascriptInterface
        public String shortSeqFor(String vid) { return vid != null && vid.equals(seqVid) ? seqSp : ""; }
        @JavascriptInterface
        public String shortSeqParams(String vid) { return vid != null && vid.equals(seqVid) ? seqP : ""; }

        /** Toque en un Short: se abre en su capa. */
        @JavascriptInterface
        public void openShorts(String href) {
            if (isPlayer || href == null) return;
            String path = Uri.parse(href).getPath();
            if (path == null || !path.startsWith("/shorts/")) return;
            String sid = path.substring(8).replaceAll("[/?#].*$", "");
            ui.post(() -> MainActivity.this.openShorts(sid));
        }

        /** Tirón hacia abajo desde el título: el vídeo acompaña al dedo. */
        @JavascriptInterface
        public void pull(float dy) {
            if (role != R_WATCH) return;
            ui.post(() -> onPagePull(dy, false, false));
        }

        @JavascriptInterface
        public void pullEnd(boolean go) {
            if (role != R_WATCH) return;
            ui.post(() -> onPagePull(0, true, go));
        }

        /** Short sin controles (anuncio): se pasa al siguiente con un deslizamiento real hacia arriba. */
        @JavascriptInterface
        public void shortsSkip() {
            if (role != R_WATCH) return;
            ui.post(MainActivity.this::swipeShortUp);
        }

        @JavascriptInterface
        public void recInfo(int id, String mime) { if (isPlayer && rec != null) rec.info(id, mime); }

        @JavascriptInterface
        public void recChunk(int id, String b64) { if (isPlayer && rec != null) rec.chunk(id, b64); }

        @JavascriptInterface
        public void recProgress(double t, double d) { if (isPlayer && rec != null) { rec.progress(t, d); if (d > 0) recDur = d; } }

        @JavascriptInterface
        public void recDone(boolean ok) { if (isPlayer && rec != null) rec.done(ok, recDur); }

        @JavascriptInterface
        public void snack(String m) { ui.post(() -> appSnack(m)); }

        /** «Seguir viendo»: los vídeos a medias, del más reciente al más antiguo (como mucho 15). */
        @JavascriptInterface
        public String resumeList() {
            if (role != R_BROWSE || !App.prefs.getBoolean("resumeOn", true) || !App.prefs.getBoolean("resumeRow", true)) return "[]";
            try {
                JSONObject all = new JSONObject(App.prefs.getString("resume", "{}"));
                java.util.List<JSONObject> l = new ArrayList<>();
                for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
                    String k = it.next();
                    JSONObject o = all.optJSONObject(k);
                    if (o == null || o.optDouble("d", 0) <= 0 || !k.matches("[A-Za-z0-9_-]{11}")) continue;     // los guardados antes no traen título ni duración
                    l.add(new JSONObject().put("id", k).put("t", o.optDouble("t")).put("d", o.optDouble("d")).put("title", o.optString("title")).put("by", o.optString("by")).put("at", o.optLong("at")));
                }
                java.util.Collections.sort(l, (x, y) -> Long.compare(y.optLong("at"), x.optLong("at")));
                org.json.JSONArray out = new org.json.JSONArray();
                for (int i = 0; i < l.size() && i < 15; i++) { l.get(i).remove("at"); out.put(l.get(i)); }
                return out.toString();
            } catch (Exception e) { return "[]"; }
        }

        @JavascriptInterface
        public void resumeRemove(String id) {
            if (role != R_BROWSE || id == null) return;
            ui.post(() -> removePos(id));
        }

        /** Mantener pulsado un vídeo: resumen de 10 segundos. Devuelve si se ha abierto (para que el toque no abra el vídeo). */
        @JavascriptInterface
        public boolean videoSummary(String id, String title) {
            if ((role != R_BROWSE && role != R_WATCH) || id == null || !id.matches("[A-Za-z0-9_-]{11}")) return false;
            if (!App.prefs.getBoolean("holdSummary", true)) return false;
            ui.post(() -> { if (summary == null) summary = new SummaryView(MainActivity.this, (ViewGroup) root); summary.open(id, title == null ? "" : title); });
            return true;
        }

        /** Comentarios de un vídeo en la hoja propia (cuando la página no los abre). */
        @JavascriptInterface
        public void openCommentsFor(String id) {
            if (id == null || !id.matches("[A-Za-z0-9_-]{6,}")) return;
            ui.post(() -> { if (pLive && id.equals(curId) && mode == Mode.EXPANDED) openLiveChat(id); else openComments(id, "", "", false); });
        }

        @JavascriptInterface
        public void ytSheet(boolean on) {
            if (role != R_BROWSE) return;
            ui.post(() -> { if (chrome != null) chrome.setBottomHidden(on); });
        }

        @JavascriptInterface
        public void pageReady() {
            if (role != R_BROWSE) return;
            ui.post(() -> { if (navWaiting) { ui.removeCallbacks(navReveal); ui.postDelayed(navReveal, 60); } });
        }

        /** La página del vídeo ya está montada (título, canal y botones): se quita el esqueleto. */
        @JavascriptInterface
        public void watchReady(String id) {
            if (role != R_WATCH) return;
            ui.post(() -> { if (id != null && id.equals(curId)) { ui.removeCallbacks(skelLate); ui.postDelayed(MainActivity.this::hideWatchSkel, 120); } });
        }

        @JavascriptInterface
        public void shareLink(String url, String title) {
            ui.post(() -> {
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url).putExtra(Intent.EXTRA_SUBJECT, title);
                try { startActivity(Intent.createChooser(i, I18n.t("Compartir"))); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void openExternal(String url) {
            if (url == null || !url.startsWith("https://")) return;
            ui.post(() -> openInChrome(url));
        }

        @JavascriptInterface
        public void notifKindOff(String msg) {
            String k = NotifJob.category(msg == null ? "" : msg);
            App.prefs.edit().putBoolean(k, false).apply();
            String n = "nMentions".equals(k) ? "menciones" : "nComments".equals(k) ? I18n.t("actividad en tus comentarios") : "nRecos".equals(k) ? I18n.t("vídeos recomendados") : "suscripciones";
            ui.post(() -> appSnack(I18n.t("Ya no recibirás avisos de ") + n));
        }

        @JavascriptInterface
        public void openNotifSettings() { ui.post(() -> { if (appSettings == null) appSettings = new AppSettings(MainActivity.this, (ViewGroup) root); appSettings.openNotif(); }); }

        @JavascriptInterface
        public boolean feedPlay() { return feedPlayOn(); }

        @JavascriptInterface
        public void openLogin() { ui.post(MainActivity.this::openLogin); }

        @JavascriptInterface
        public void pageSheet(boolean on) {
            ui.post(() -> {
                WebView w = role == R_BROWSE ? web : role == R_WATCH ? watch : role == R_COMMENTS ? comments : null;
                if (on) pageSheetIn = w; else if (pageSheetIn == w) pageSheetIn = null;
            });
        }

        @JavascriptInterface
        public void shareSheet(String id, String title, boolean isShort) {
            DebugPanel.log("share " + id + " short=" + isShort);
            ui.post(() -> {
                int at = 0;
                if (!isShort && mode != Mode.NONE && id.equals(watchId)) at = (int) curTime();
                shareSheet.show(id, title, isShort, at);
            });
        }

        @JavascriptInterface
        public void dbg(String m) {
            String rn = role == R_BROWSE ? "web" : role == R_WATCH ? "watch" : role == R_COMMENTS ? "com" : "player";
            DebugPanel.log(rn + " " + m);
        }

        @JavascriptInterface
        public void nativeSearch(boolean voice) {
            DebugPanel.log("nativeSearch voice=" + voice + " role=" + role);
            if (role != R_BROWSE) return;
            ui.post(() -> { if (chrome != null) { if (voice) chrome.startVoice(); else chrome.openSearch(""); } });
        }

        @JavascriptInterface
        public void scrollY(int y) { if (role == R_BROWSE) ui.post(() -> { if (chrome != null) chrome.onScroll((int) (y * getResources().getDisplayMetrics().density)); }); }

        @JavascriptInterface
        public void avatar(String url) { if (role == R_BROWSE) ui.post(() -> { if (chrome != null) chrome.setAvatar(url); }); }

        @JavascriptInterface
        public void pageTitle(String t) { if (role == R_BROWSE) ui.post(() -> { if (chrome != null && !npShown) chrome.setTitle(t); }); }

        @JavascriptInterface
        public void npOpen(boolean on) {
            if (role != R_BROWSE) return;
            ui.post(() -> {
                npShown = on;
                if (chrome == null) return;
                chrome.setNotifsOpen(on);
                if (on) { chrome.update("/feed/notifications", I18n.t("Notificaciones")); }
                else syncChrome();
            });
        }

        /** «Ajustes de la app» (página «Tú»). */
        @JavascriptInterface
        public void openAppSettings() { ui.post(MainActivity.this::openAppSettings); }

        /** Número de «No me gusta» (Return YouTube Dislike). Devuelve "" mientras se consulta. */
        @JavascriptInterface
        public String dislikes(String id) {
            if (id == null || !id.matches("[A-Za-z0-9_-]{11}") || !App.prefs.getBoolean("dislikesOn", true)) return "";
            String v = dislikeCache.get(id);
            if (v != null) return v;
            if (dislikePending.add(id)) bg.execute(() -> {
                String out = "";
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://returnyoutubedislikeapi.com/votes?videoId=" + id).openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(8000);
                    if (c.getResponseCode() == 200) {
                        try (InputStream in = c.getInputStream()) {
                            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                            byte[] buf = new byte[4096]; int n;
                            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                            long dl = new JSONObject(bo.toString("UTF-8")).optLong("dislikes", -1);
                            if (dl >= 0) out = fmtCount(dl);
                        }
                    }
                } catch (Exception ignored) { }
                if (!out.isEmpty()) dislikeCache.put(id, out);
                else ui.postDelayed(() -> dislikePending.remove(id), 30000);   // se reintenta más tarde
            });
            return "";
        }

        /** «Descargar» dentro del menú ⋮ de un Short. */
        @JavascriptInterface
        public void shortsDownload() {
            if (role != R_WATCH) return;
            ui.post(() -> shortsDl.performClick());
        }

        /** El cajón de comentarios ya está abierto: fuera la tapa negra. */
        @JavascriptInterface
        public void structDump(String kind, String html) {
            if (html == null) return;
            {
                if ("p".equals(kind)) {          // publicación sin enlace: se copia sola, una única vez
                    if (App.prefs.getBoolean("postDumpDone", false)) return;
                    App.prefs.edit().putBoolean("postDumpDone", true).apply();
                } else if ("m".equals(kind) || "q".equals(kind)) {   // pruebas ya terminadas (menú de comentario, Shorts de un canal)
                    return;
                } else if ("q".equals(kind)) {   // prueba de los Shorts de un canal: una única vez
                    if (App.prefs.getBoolean("seqDumpDone3", false)) return;
                    App.prefs.edit().putBoolean("seqDumpDone3", true).apply();
                } else if ("e".equals(kind)) {   // fallo al editar un comentario: se copia (sin límite, solo al fallar)
                } else if ("d".equals(kind)) {   // menú de un comentario propio sin «Eliminar»: se copia
                } else if ("g".equals(kind)) {   // prueba de los GIF en comentarios: se copia (una vez por vídeo, lo limita la página)
                } else {
                String key = "s".equals(kind) ? "shortsDump" : "commentsDump";
                if (!App.prefs.getBoolean(key, false)) return;
                App.prefs.edit().putBoolean(key, false).apply();
                }
            }
            ui.post(() -> {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Estructura", html));
                    appSnack("p".equals(kind) ? "No encuentro el enlace de la publicación: he copiado sus datos, pégalos en el chat" : "m".equals(kind) ? "He copiado cómo es el menú del comentario: pégalo en el chat" : "g".equals(kind) ? "Prueba del GIF copiada: pégala en el chat" : "d".equals(kind) ? "No encuentro «Eliminar»: he copiado el menú, pégalo en el chat" : "e".equals(kind) ? "No se ha podido editar: he copiado por qué, pégalo en el chat" : "q".equals(kind) ? "Prueba de los Shorts del canal copiada: pégala en el chat" : "Estructura copiada: pégala en el chat");
                } catch (Exception e) { appSnack("No se ha podido copiar la estructura"); }
            });
        }

        /** Modo de prueba del cuadro de responder: a los 3,2 s de tocar «Responder» se apunta lo que ve la app (aunque la página no conteste). */
        /** «Cambios de YouTube para YouTxuf»: resultado de una comprobación de la página (sin avisos). */
        @JavascriptInterface
        public void health(String key, boolean ok, String detail) { Health.report(key, ok, detail); }

        /** Diagnóstico del «vídeo siguiente» (lo último que ha preguntado la página y lo que le han contestado). */
        @JavascriptInterface
        public void autoNextLog(String s) {
            if (s == null) return;
            App.prefs.edit().putString("anLog", s.length() > 30000 ? s.substring(s.length() - 30000) : s).apply();
        }

        /** Tarjetas de relleno de YouTube sustituidas por la ruedecilla: se apunta dónde (para poder consultarlo). */
        @JavascriptInterface
        public void ghostSeen(String where) {
            if (where == null || where.length() > 300) return;
            synchronized (MainActivity.class) {
                String log = App.prefs.getString("ghostLog", "");
                if (log.length() > 6000 || ("\n" + log + "\n").contains("\n" + where + "\n")) return;
                App.prefs.edit().putString("ghostLog", log.isEmpty() ? where : log + "\n" + where).apply();
            }
        }

        /** Visor de imágenes de una publicación (lo dibuja la página): se apartan las barras y «atrás» lo cierra. */
        @JavascriptInterface
        public void imageViewer(boolean on) {
            if (role != R_BROWSE) return;
            ui.post(() -> {
                if (chrome != null) chrome.setViewer(on);
                if (on) pageSheetIn = web; else if (pageSheetIn == web) pageSheetIn = null;
            });
        }

        @JavascriptInterface
        public void replyLog(String s) {
            if (s == null || !App.prefs.getBoolean("replyTest", false)) return;
            replyTrace(s);
        }

        @JavascriptInterface
        public void replyTap() {
            if (!App.prefs.getBoolean("replyTest", false)) return;
            synchronized (replyTr) { replyTr.setLength(0); replyT0 = SystemClock.elapsedRealtime(); }
            replyTrace("TOQUE en «Responder»");
            ui.post(() -> {
                final int n = App.prefs.getInt("replyTestN", 0) + 1;
                App.prefs.edit().putInt("replyTestN", n).apply();
                final WebView src = role == R_COMMENTS ? comments : watch;
                ui.postDelayed(() -> replySnapshot(n, src), 3200);
            });
        }

        private void replySnapshot(int n, WebView src) {
            final StringBuilder sb = new StringBuilder("######## INTENTO ").append(n).append(" ########\n== NATIVO · modo ").append(mode).append(" · raíz ").append(root.getWidth()).append("x").append(root.getHeight())
                    .append(" scroll ").append(root.getScrollX()).append(",").append(root.getScrollY());
            try {
                View dv = getWindow().getDecorView(); View fc = getCurrentFocus();
                sb.append(" · decor ").append(dv.getWidth()).append("x").append(dv.getHeight()).append(" scroll ").append(dv.getScrollY())
                        .append(" · foco ").append(fc == null ? "ninguno" : fc.getClass().getSimpleName() + (fc == watch ? "(watch)" : fc == player ? "(player)" : fc == web ? "(web)" : ""));
                if (Build.VERSION.SDK_INT >= 30 && dv.getRootWindowInsets() != null)
                    sb.append(" · teclado ").append(dv.getRootWindowInsets().isVisible(android.view.WindowInsets.Type.ime()) ? dv.getRootWindowInsets().getInsets(android.view.WindowInsets.Type.ime()).bottom + "px" : "no");
            } catch (Throwable e) { sb.append(" · err ").append(e); }
            Object[][] vs = {{"watch", watch}, {"comments", comments}, {"web", web}, {"player", player}, {"playerBox", playerBox}, {"commentsCover", commentsCover}};
            for (Object[] v : vs) {
                View w = (View) v[1];
                if (w == null) { sb.append("\n").append(v[0]).append(": null"); continue; }
                int[] xy = new int[2]; w.getLocationOnScreen(xy);
                sb.append("\n").append(v[0]).append(": vis=").append(w.getVisibility() == View.VISIBLE ? "VISIBLE" : w.getVisibility() == View.GONE ? "GONE" : "INVISIBLE").append(" alpha=").append(w.getAlpha())
                        .append(" pos=").append(xy[0]).append(",").append(xy[1]).append(" tam=").append(w.getWidth()).append("x").append(w.getHeight())
                        .append(" transY=").append(w.getTranslationY()).append(" scroll=").append(w.getScrollX()).append(",").append(w.getScrollY()).append(" elev=").append(w.getElevation()).append(" capa=").append(w.getLayerType());
                if (w instanceof WebView) sb.append(" contenido=").append(((WebView) w).getContentHeight()).append(" progreso=").append(((WebView) w).getProgress())
                        .append(" url=").append(String.valueOf(((WebView) w).getUrl()).replaceAll("[?&](v|list|lc)=[^&]*", ""));
            }
            // vistas encima de la página (hermanas de «watch» que vienen después, o con más elevación)
            try {
                ViewGroup par = (ViewGroup) watch.getParent(); int wi = par.indexOfChild(watch);
                sb.append("\nhermanas de watch (").append(par.getChildCount()).append(", watch es la ").append(wi).append("):");
                for (int i = 0; i < par.getChildCount(); i++) {
                    View c = par.getChildAt(i); if (c.getVisibility() != View.VISIBLE || c == watch) continue;
                    String nm; try { nm = c.getId() == View.NO_ID ? "-" : getResources().getResourceEntryName(c.getId()); } catch (Exception e) { nm = "?"; }
                    sb.append("\n   ").append(i).append(" ").append(c.getClass().getSimpleName()).append("#").append(nm).append(" ").append(Math.round(c.getX())).append(",").append(Math.round(c.getY())).append(" ").append(c.getWidth()).append("x").append(c.getHeight())
                            .append(" alpha=").append(c.getAlpha()).append(" elev=").append(c.getElevation())
                            .append(c.getBackground() instanceof android.graphics.drawable.ColorDrawable ? " fondo=#" + Integer.toHexString(((android.graphics.drawable.ColorDrawable) c.getBackground()).getColor()) : "");
                }
            } catch (Throwable e) { sb.append("\nhermanas: err ").append(e); }
            final boolean[] fin = {false};
            final Runnable[] ask = new Runnable[1];
            final java.util.function.Consumer<String> finish = page -> {
                if (fin[0]) return; fin[0] = true;
                sb.append("\n\n== AL PREGUNTAR A LA PÁGINA: ").append(page.length() > 300 ? "contesta (datos abajo, en las fotos)" : page);
                synchronized (replyTr) { sb.append("\n\n== REGISTRO (ms desde el toque)\n").append(replyTr); }
                String log = App.prefs.getString("replyLog", "");
                String[] parts = log.isEmpty() ? new String[0] : log.split("\n\n@@@@\n\n");
                StringBuilder all = new StringBuilder();
                for (int i = Math.max(0, parts.length - 2); i < parts.length; i++) all.append(parts[i]).append("\n\n@@@@\n\n");
                all.append(sb);
                App.prefs.edit().putString("replyLog", all.toString()).apply();
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Prueba responder", all.toString()));
                    appSnack("Prueba " + n + " copiada (lleva también las 2 anteriores)");
                    android.widget.Toast.makeText(MainActivity.this, "Prueba " + n + " copiada", android.widget.Toast.LENGTH_SHORT).show();
                } catch (Exception e) { appSnack("No se ha podido copiar la prueba"); }
            };
            ask[0] = () -> {
                ui.postDelayed(() -> finish.accept("== PÁGINA: NO CONTESTA en 2,5 s (está colgada)"), 2500);
                try {
                    src.evaluateJavascript("(function(){try{return window.__garbiReplyState?window.__garbiReplyState():'sin datos de la página'}catch(e){return 'ERROR '+e}})()", s -> {
                        String page = s;
                        try { Object o = new org.json.JSONTokener(s).nextValue(); if (o instanceof String) page = (String) o; } catch (Exception e) { /* tal cual */ }
                        finish.accept(page);
                    });
                } catch (Throwable e) { finish.accept("== PÁGINA: error al preguntar " + e); }
            };
            // lo que de verdad hay pintado en pantalla (colores en una rejilla sobre la zona de la app)
            if (Build.VERSION.SDK_INT >= 26) {
                try {
                    int[] xy = new int[2]; root.getLocationInWindow(xy);
                    android.graphics.Rect r = new android.graphics.Rect(xy[0], xy[1], xy[0] + root.getWidth(), xy[1] + root.getHeight());
                    final Bitmap bm = Bitmap.createBitmap(30, 40, Bitmap.Config.ARGB_8888);
                    android.view.PixelCopy.request(getWindow(), r, bm, res -> {
                        sb.append("\npantalla (resultado ").append(res).append("), filas de arriba abajo, 5 columnas:");
                        if (res == android.view.PixelCopy.SUCCESS) for (int y = 1; y < 40; y += 3) {
                            sb.append("\n   ").append(y * 100 / 40).append("%:");
                            for (int x = 3; x < 30; x += 6) sb.append(" ").append(String.format("%06x", bm.getPixel(x, y) & 0xFFFFFF));
                        }
                        ask[0].run();
                    }, ui);
                } catch (Throwable e) { sb.append("\npantalla: err ").append(e); ask[0].run(); }
            } else ask[0].run();
        }

        @JavascriptInterface
        public void commentsReady() {
            if (role != R_COMMENTS) return;
            ui.post(() -> { if (chatOpen) revealChat(); else hideCommentsCover(); });
        }

        /** Tirar hacia abajo en Inicio: recarga con pantalla negra. */
        @JavascriptInterface
        public void homeReload() {
            if (role != R_BROWSE) return;
            ui.post(MainActivity.this::reloadHome);
        }

        /** «Descargas» (botón en la página «Tú»). */
        @JavascriptInterface
        public void openDownloads() { ui.post(MainActivity.this::openDownloads); }

        /** Mantener pulsado el logo de arriba: elegir la animación de entrada. */
        @JavascriptInterface
        public void splashMenu() {
            if (role != R_BROWSE) return;
            ui.post(MainActivity.this::showSplashChooser);
        }

        /** Inicio ya tiene contenido: se quita la pantalla negra. */
        @JavascriptInterface
        public void homeReady() {
            if (role != R_BROWSE) return;
            ui.postDelayed(MainActivity.this::hideHomeCover, 150);
        }

        /** El panel de comentarios se ha cerrado: se cierra la capa. */
        @JavascriptInterface
        public void closeComments() {
            if (role != R_COMMENTS) return;
            ui.post(MainActivity.this::closeComments);
        }

        /** Petición a la API interna de YouTube con tu sesión (para las notificaciones). */
        @JavascriptInterface
        public void ytApi(String id, String path, String body, String client, String cfgJson) {
            if (role != R_BROWSE) return;
            if (cfgJson != null && cfgJson.length() > 2) App.prefs.edit().putString("ytcfg", cfgJson).apply();   // para los avisos en segundo plano
            bg.execute(() -> {
                JSONObject yc;
                try { yc = new JSONObject(cfgJson == null || cfgJson.isEmpty() ? "{}" : cfgJson); } catch (Exception e) { yc = new JSONObject(); }
                String ck = android.webkit.CookieManager.getInstance().getCookie("https://www.youtube.com");
                String[] r;
                if (cookieVal(ck, "SAPISID").isEmpty() && cookieVal(ck, "__Secure-3PAPISID").isEmpty()) r = new String[]{"", "401"};
                else {
                    // con la sesión de usuario y con el formato clásico: se queda la que traiga notificaciones
                    r = apiRequest(ck, path, body, client, yc, true);
                    if (!r[0].contains("notificationRenderer")) {
                        String[] r2 = apiRequest(ck, path, body, client, yc, false);
                        if (r2[0].contains("notificationRenderer") || r[0].isEmpty() || !"200".equals(r[1])) r = r2;
                    }
                }
                final String[] fr = r;
                ui.post(() -> web.evaluateJavascript("window.__garbiApiCb&&window.__garbiApiCb(" + JSONObject.quote(id) + "," + JSONObject.quote(fr[0]) + "," + fr[1] + ")", null));
            });
        }

        /** Notificaciones de tu cuenta (YouTube móvil no las tiene): se piden como en el ordenador. */
        @JavascriptInterface
        public void notifs(String ctoken, String cfgJson) {
            if (role != R_BROWSE) return;
            bg.execute(() -> {
                JSONObject yc;
                try { yc = new JSONObject(cfgJson == null || cfgJson.isEmpty() ? "{}" : cfgJson); } catch (Exception e) { yc = new JSONObject(); }
                String ck = android.webkit.CookieManager.getInstance().getCookie("https://www.youtube.com");
                if (cookieVal(ck, "SAPISID").isEmpty() && cookieVal(ck, "__Secure-3PAPISID").isEmpty()) { deliverNotifs("", 401); return; }
                // primero con la sesión de usuario (formato actual de YouTube), luego el formato clásico
                String[] r = notifRequest(ck, ctoken, yc, true);
                if (!r[0].contains("notificationRenderer") && !"401".equals(r[1]) && (ctoken == null || ctoken.isEmpty())) {
                    String[] r2 = notifRequest(ck, ctoken, yc, false);
                    if (r2[0].contains("notificationRenderer") || r[0].isEmpty()) r = r2;
                }
                int code = 0;
                try { code = Integer.parseInt(r[1]); } catch (Exception ignored) { }
                deliverNotifs(r[0], code);
            });
        }

        /** Toque en un canal, búsqueda… desde la página del vídeo: va a la navegación y el vídeo se minimiza. */
        @JavascriptInterface
        public void openBrowse(String href) {
            if (role != R_WATCH || href == null || !href.startsWith("http")) return;
            ui.post(() -> MainActivity.this.openBrowse(href));
        }

        @JavascriptInterface
        public void pstate(String json) {
            if (!isPlayer) return;
            try { JSONObject o = new JSONObject(json); ui.post(() -> onPlayerState(o)); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void perr(int code) {
            if (!isPlayer) return;
            ui.post(() -> onPlayerError(code));
        }
    }

    // ======================================================================== descargas

    private void download(String url, String ua, String cd, String mime, long len) {
        if (!url.startsWith("http")) return;
        try {
            String name = URLUtil.guessFileName(url, cd, mime);
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType(mime);
            r.addRequestHeader("User-Agent", ua);
            String ck = CookieManager.getInstance().getCookie(url);
            if (ck != null) r.addRequestHeader("Cookie", ck);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
        } catch (Exception ignored) { }
    }

    // ======================================================================== ciclo de vida

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (voiceScreen != null && voiceScreen.close()) return;
        if (tvLogin != null && tvLogin.isOpen()) { tvLogin.back(); return; }
        if (linkWizard != null && linkWizard.isOpen()) { linkWizard.close(); return; }
        if (langPick != null) return;            // primero hay que elegir idioma
        if (welcome != null && welcome.back()) return;
        if (closeSplashChooser()) return;      // la ventana de animaciones: atrás solo la cierra
        if (locked) { showLockPill(); return; }  // pantalla bloqueada: atrás tampoco hace nada
        if (summary != null && summary.isOpen()) { summary.close(); return; }
        // sin sesión, la pantalla de inicio de sesión es la principal: atrás desde ella sale de la app
        if (login != null && login.isOpen() && !LoginScreen.loggedIn()) { if (exitDlg != null) hideExitDialog(); else showExitDialog(); return; }   // pregunta si quieres salir
        if (login != null && login.onBack()) return;
        if (shareSheet != null && shareSheet.close()) return;
        if (pageSheetIn != null) { pageSheetIn.evaluateJavascript("window.__garbiCloseSheet&&__garbiCloseSheet()", null); pageSheetIn = null; return; }
        if (chrome != null && (chrome.closeSheet() || chrome.closeSearch())) return;
        if (localPlayer != null && localPlayer.isOpen()) { localPlayer.close(); return; }
        if (downloads != null && downloads.isOpen()) { downloads.close(); return; }
        if (appSettings != null && appSettings.onBack()) return;
        if (cast != null && cast.onBack()) return;
        if (exitDlg != null) { hideExitDialog(); return; }
        if (sheetRoot.getVisibility() == View.VISIBLE) { closeSettings(); return; }
        if (comments.getVisibility() == View.VISIBLE) { closeComments(); return; }
        if (customView != null) { exitPageFullscreen(); return; }
        if (mode == Mode.FULL) { exitFull(); return; }
        if (mode == Mode.EXPANDED && watchPanelOpen) {
            watchPanelOpen = false;
            watch.evaluateJavascript("window.__garbiClosePanel&&__garbiClosePanel()", null);
            return;
        }
        if (mode == Mode.EXPANDED) { minimize(true); return; }   // como en la app: atrás minimiza el vídeo
        if (fallback) { endFallback(false); return; }
        if (shorts) { closeShorts(); return; }
        if (miniCtrl.getVisibility() == View.VISIBLE) { fade(miniCtrl, false); return; }
        if (snack.getVisibility() == View.VISIBLE) hideSnackNow();
        // sin sesión: desde cualquier sección, atrás lleva a la pantalla de inicio de sesión
        if (login != null && !LoginScreen.loggedIn()) { login.show(null); return; }
        // en Inicio: se pregunta si quieres salir (salvo que esté abierto el panel de notificaciones, que se cierra)
        String cur = web.getUrl();
        boolean home = false;
        try { android.net.Uri u = Uri.parse(cur); home = u.getHost() != null && u.getHost().contains("youtube.com") && (u.getPath() == null || u.getPath().isEmpty() || "/".equals(u.getPath())); } catch (Exception ignored) { }
        // pestañas principales (Tú, Suscripciones, Música…): atrás lleva a Inicio, como en la app oficial
        String mp = mainPath == null ? "" : mainPath;
        if (home && !mp.isEmpty() && !"/".equals(mp)) home = false;
        if (!npShown && (mp.startsWith("/feed/you") || mp.startsWith("/feed/library") || mp.startsWith("/feed/subscriptions")
                || mp.startsWith("/podcasts") || mp.startsWith("/channel/UC-9-kyTW8ZkZNDHQJ6FgpwQ") || mp.startsWith("/channel/UC4R8DWoMoI7CAwX8_LjQHig"))) {
            goHome();
            return;
        }
        if (home) {
            web.evaluateJavascript("!!document.getElementById('garbi-np')", v -> {
                if ("true".equals(v)) { if (web.canGoBack()) web.goBack(); else web.evaluateJavascript("history.back()", null); }
                else showExitDialog();
            });
            return;
        }
        if (web.canGoBack()) { web.goBack(); return; }
        if (mode != Mode.NONE || playingNow()) { moveTaskToBack(true); return; }
        showExitDialog();
    }

    // ---- Chromecast
    @Override public void castSnack(String msg) { snack(msg, null, null, false); }

    @Override public void castStarted(String vid) {
        castStateChanged();
        if (mode != Mode.NONE && vid.equals(curId)) enterCastMode();
        else ctlTarget().evaluateJavascript("window.__garbiCtl&&__garbiCtl.pause()", null);   // Shorts: el móvil se pausa
    }

    @Override public void castStateChanged() {
        boolean on = cast != null && cast.connected();
        int ic = on ? R.drawable.ic_cast_on : R.drawable.ic_cast;
        if (btnCast != null) btnCast.setImageResource(ic);
        if (shortsCast != null) shortsCast.setImageResource(ic);
        if (!on && casting) exitCastMode(true);
    }

    // ---- modo Chromecast del reproductor: miniatura oscurecida + icono grande; los controles mandan en la tele
    private boolean casting;
    private FrameLayout castCover;
    private ImageView castThumb;
    private TextView castLabel;
    private String castThumbId = "";

    private final Runnable castPoll = new Runnable() {
        @Override public void run() {
            if (!casting) return;
            if (cast == null || !cast.connected()) { exitCastMode(true); return; }
            double d = cast.remoteDuration(), t = cast.remotePosition();
            if (d > 0) pD = d;
            if (t >= 0) pT = t;
            boolean buf = cast.remoteBuffering();
            pPlaying = cast.remotePlaying();
            pSt = buf ? 3 : (pPlaying ? 1 : 2);
            pAt = SystemClock.uptimeMillis();
            int ic = pPlaying ? R.drawable.ic_pause : R.drawable.ic_play;
            btnPlay.setImageResource(ic);
            miniPlay.setImageResource(ic); if (miniPP != null) miniPP.setImageResource(ic);
            pillPlay.setImageResource(ic);
            spinner.setVisibility(buf ? View.VISIBLE : View.GONE);
            castLabel.setText(I18n.t("Reproduciendo en ") + cast.deviceName());
            updateTime();
            ui.postDelayed(this, 500);
        }
    };

    private void enterCastMode() {
        if (castCover == null) {
            castCover = new FrameLayout(this);
            castCover.setBackgroundColor(0xFF000000);
            castThumb = new ImageView(this);
            castThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            castCover.addView(castThumb, new FrameLayout.LayoutParams(-1, -1));
            View dimV = new View(this);
            dimV.setBackgroundColor(0xB3000000);
            castCover.addView(dimV, new FrameLayout.LayoutParams(-1, -1));
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView big = new ImageView(this);
            big.setImageResource(R.drawable.ic_cast);
            mid.addView(big, new LinearLayout.LayoutParams((int) dp(64), (int) dp(64)));
            castLabel = new TextView(this);
            castLabel.setTextColor(0xFFF1F1F1);
            castLabel.setTextSize(13);
            castLabel.setGravity(Gravity.CENTER);
            castLabel.setPadding(0, (int) dp(8), 0, 0);
            mid.addView(castLabel);
            castCover.addView(mid, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            ViewGroup pbx = (ViewGroup) playerBox;
            pbx.addView(castCover, pbx.indexOfChild(player) + 1, new FrameLayout.LayoutParams(-1, -1));
        }
        casting = true;
        castLabel.setText(I18n.t("Reproduciendo en ") + cast.deviceName());
        loadCastThumb(curId);
        castCover.setAlpha(0f);
        castCover.setVisibility(View.VISIBLE);
        castCover.animate().alpha(1f).setDuration(250).start();
        loadCover.setVisibility(View.GONE);
        player.evaluateJavascript("window.__garbiCtl&&(__garbiCtl.pause(),__garbiCtl.mute&&__garbiCtl.mute(true))", null);
        if (PlaybackService.running()) PlaybackService.stop(this);
        ui.removeCallbacks(castPoll);
        ui.post(castPoll);
        showCtrl(true);
    }

    private void loadCastThumb(String id) {
        if (id == null || id.isEmpty() || id.equals(castThumbId)) return;
        castThumbId = id;
        castThumb.setImageDrawable(null);
        new Thread(() -> {
            for (String q : new String[]{"maxresdefault", "hqdefault"}) {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://i.ytimg.com/vi/" + id + "/" + q + ".jpg").openConnection();
                    if (c.getResponseCode() != 200) continue;
                    android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(c.getInputStream());
                    if (b == null) continue;
                    ui.post(() -> { if (id.equals(castThumbId)) castThumb.setImageBitmap(b); });
                    return;
                } catch (Exception ignored) { }
            }
        }).start();
    }

    /** Se deja de enviar: el móvil vuelve a su reproductor, en pausa por el mismo punto. */
    private void exitCastMode(boolean resumeLocal) {
        if (!casting) return;
        casting = false;
        ui.removeCallbacks(castPoll);
        double at = pT;
        if (castCover != null) castCover.animate().alpha(0f).setDuration(200).withEndAction(() -> castCover.setVisibility(View.GONE)).start();
        spinner.setVisibility(View.GONE);
        player.evaluateJavascript("window.__garbiCtl&&__garbiCtl.mute&&__garbiCtl.mute(false)", null);
        if (resumeLocal && mode != Mode.NONE) {
            pPlaying = false;
            player.evaluateJavascript("window.__garbiCtl&&(__garbiCtl.seek(" + at + "),__garbiCtl.pause())", null);
            showCtrl(true);
        }
    }

    private FrameLayout exitDlg;

    /** Recuadro «¿Salir de YouTube?» con el aspecto de los diálogos de YouTube. */
    private void showExitDialog() {
        if (exitDlg != null) return;
        float d = getResources().getDisplayMetrics().density;
        exitDlg = new FrameLayout(this);
        exitDlg.setBackgroundColor(0x99000000);
        exitDlg.setClickable(true);
        exitDlg.setElevation(d * 130);      // por encima de todo, también de la pantalla de inicio de sesión
        exitDlg.setOnClickListener(v -> hideExitDialog());
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Th.c(0xFF212121));
        bg.setCornerRadius(d * 12);
        card.setBackground(bg);
        card.setPadding((int) (d * 24), (int) (d * 22), (int) (d * 12), (int) (d * 8));
        TextView title = new TextView(this);
        title.setText(I18n.t("¿Salir de YouTxuf?"));
        title.setTextColor(Th.c(0xFFF1F1F1));
        title.setTextSize(18);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        card.addView(title);
        TextView msg = new TextView(this);
        msg.setText(I18n.t("Se cerrará la aplicación."));
        msg.setTextColor(Th.c(0xFFAAAAAA));
        msg.setTextSize(14);
        msg.setPadding(0, (int) (d * 10), (int) (d * 12), (int) (d * 14));
        card.addView(msg);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        TextView no = dlgButton(I18n.t("No"), d), yes = dlgButton(I18n.t("Sí"), d);
        no.setOnClickListener(v -> hideExitDialog());
        yes.setOnClickListener(v -> { hideExitDialog(); finishAndRemoveTask(); });
        row.addView(no);
        row.addView(yes);
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        int w = (int) Math.min(d * 320, getResources().getDisplayMetrics().widthPixels - d * 48);
        exitDlg.addView(card, new FrameLayout.LayoutParams(w, -2, Gravity.CENTER));
        ((ViewGroup) root).addView(exitDlg, new FrameLayout.LayoutParams(-1, -1));
        exitDlg.setAlpha(0f);
        exitDlg.animate().alpha(1f).setDuration(160).start();
        card.setScaleX(0.92f); card.setScaleY(0.92f);
        card.animate().scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f)).start();
    }

    private TextView dlgButton(String text, float d) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextColor(Th.c(0xFF3EA6FF));
        b.setTextSize(14);
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setMinWidth((int) (d * 64));
        b.setPadding((int) (d * 16), (int) (d * 12), (int) (d * 16), (int) (d * 12));
        android.graphics.drawable.GradientDrawable m = new android.graphics.drawable.GradientDrawable();
        m.setColor(Th.c(0xFFFFFFFF));
        m.setCornerRadius(d * 20);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Th.c(0x33FFFFFF)), null, m));
        b.setClickable(true);
        return b;
    }

    private void hideExitDialog() {
        if (exitDlg == null) return;
        final View v = exitDlg;
        exitDlg = null;
        v.animate().alpha(0f).setDuration(140).withEndAction(() -> ((ViewGroup) root).removeView(v)).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        /* botón «PRUEBA» de idiomas retirado: verificación terminada */
        // al volver a la app con un Short abierto: que no se quede encogido en una esquina
        shortsNudges = 0;
        if (shorts && !inPip) { ui.postDelayed(() -> fixShortsSize(true), 250); ui.postDelayed(() -> fixShortsSize(true), 1200); }
        useTickAt = SystemClock.uptimeMillis();
        if (pausedAt > 0 && SystemClock.elapsedRealtime() - pausedAt > 10 * 60000L && chrome != null && mode == Mode.NONE && !shorts)
            chrome.showFreshPill(() -> { web.evaluateJavascript("window.scrollTo(0,0)", null); web.reload(); });
        pausedAt = 0;
        ui.removeCallbacks(useTick);
        ui.postDelayed(useTick, 30000);
        if (dlSheet != null) dlSheet.onResume();
        if (splashGone) recheckLinks();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == 77 && dlSheet != null) dlSheet.onResume();
        if (req == 9 && welcome != null) welcome.onNotifAnswered();
        if (req == TvLogin.REQ_CAMERA && tvLogin != null) tvLogin.onCameraPermission(res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED);
        if (req == 7304) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) voiceScreen.show(q -> chrome.onVoiceResult(q));
            else legacyVoice(AppChrome.REQ_VOICE);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        pipAudio = false;
        web.onResume();
        watch.onResume();
        player.onResume();
        if (playingNow()) PlaybackService.start(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausedAt = SystemClock.elapsedRealtime();
        if (tvLogin != null) tvLogin.onPause();
        ui.removeCallbacks(useTick);
        if (useTickAt != 0) useTick.run();
        ui.removeCallbacks(useTick);
        useTickAt = 0;
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (localPlayer != null) localPlayer.onPause();
        started = false;
        App.saveTotal();
        CookieManager.getInstance().flush();
        if (!playingNow()) {
            web.onPause();
            watch.onPause();
            player.onPause();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        for (Animator a : splashAnims) a.cancel();
        ui.removeCallbacksAndMessages(null);
        if (orientListener != null) orientListener.disable();
        try { unregisterReceiver(pipReceiver); } catch (Exception ignored) { }
        try { unregisterReceiver(noisyReceiver); } catch (Exception ignored) { }
        if (PlaybackService.ctl == this) PlaybackService.ctl = null;
        PlaybackService.stop(this);
        player.destroy();
        watch.destroy();
        web.destroy();
        super.onDestroy();
    }
}
