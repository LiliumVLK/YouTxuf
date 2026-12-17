package eus.garbi;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.webkit.WebView;

/**
 * WebView que nunca se considera "oculto": así el vídeo sigue sonando con la
 * pantalla bloqueada, en segundo plano o en modo solo audio.
 */
public class YtWebView extends WebView {
    public YtWebView(Context c) { super(c); }
    public YtWebView(Context c, AttributeSet a) { super(c, a); }
    public YtWebView(Context c, AttributeSet a, int s) { super(c, a, s); }

    /* Imágenes desde el teclado (tecla GIF, pegatinas) o el portapapeles del teclado: se aceptan y se pasan a la página. */
    @Override
    public android.view.inputmethod.InputConnection onCreateInputConnection(android.view.inputmethod.EditorInfo out) {
        android.view.inputmethod.InputConnection ic = super.onCreateInputConnection(out);
        if (ic == null) return null;
        out.contentMimeTypes = new String[]{"image/gif", "image/webp", "image/png", "image/jpeg", "image/*"};
        return new android.view.inputmethod.InputConnectionWrapper(ic, false) {
            @Override
            public boolean commitContent(android.view.inputmethod.InputContentInfo info, int flags, android.os.Bundle opts) {
                try {
                    final boolean grant = (flags & android.view.inputmethod.InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION) != 0;
                    if (grant) info.requestPermission();
                    final android.net.Uri uri = info.getContentUri(), link = info.getLinkUri();
                    String m = "image/gif";
                    try { if (info.getDescription().getMimeTypeCount() > 0) m = info.getDescription().getMimeType(0); } catch (Exception ignored) { }
                    final String mime = m;
                    new Thread(() -> {
                        String data = "";
                        try (java.io.InputStream in = getContext().getContentResolver().openInputStream(uri)) {
                            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
                            while ((n = in.read(b)) > 0 && bo.size() < 5 * 1024 * 1024) bo.write(b, 0, n);
                            if (bo.size() < 5 * 1024 * 1024) data = "data:" + mime + ";base64," + android.util.Base64.encodeToString(bo.toByteArray(), android.util.Base64.NO_WRAP);
                        } catch (Exception ignored) { }
                        try { if (grant) info.releasePermission(); } catch (Exception ignored) { }
                        final String js = "window.__garbiImgIn&&__garbiImgIn(" + org.json.JSONObject.quote(data) + "," + org.json.JSONObject.quote(link == null ? "" : link.toString()) + ")";
                        post(() -> { try { evaluateJavascript(js, null); } catch (Exception ignored) { } });
                    }).start();
                    return true;
                } catch (Exception e) { return false; }
            }
        };
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        if (visibility != View.GONE) super.onWindowVisibilityChanged(View.VISIBLE);
        else super.onWindowVisibilityChanged(View.VISIBLE);
    }
}
