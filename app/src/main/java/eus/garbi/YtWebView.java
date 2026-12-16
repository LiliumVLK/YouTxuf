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

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        if (visibility != View.GONE) super.onWindowVisibilityChanged(View.VISIBLE);
        else super.onWindowVisibilityChanged(View.VISIBLE);
    }
}
