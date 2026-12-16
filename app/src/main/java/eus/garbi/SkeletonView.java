package eus.garbi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Esqueleto de la página del vídeo mientras carga: bloques grises con un brillo que pasa, como en YouTube. */
final class SkeletonView extends View {
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG), shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private final Matrix m = new Matrix();
    private ValueAnimator anim;
    private float phase;
    /** >0: esqueleto de una lista de vídeos (sin la cabecera del vídeo), empezando a esa altura en dp. */
    float feedTop;
    private LinearGradient grad;
    private final RectF r = new RectF();

    SkeletonView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        base.setColor(Th.c(0xFF272727));
        setBackgroundColor(Th.c(0xFF0F0F0F));
    }

    /** Cambio de tema en caliente. */
    void retheme() {
        base.setColor(Th.c(0xFF272727));
        setBackgroundColor(Th.c(0xFF0F0F0F));
        if (getWidth() > 0) onSizeChanged(getWidth(), getHeight(), getWidth(), getHeight());
        invalidate();
    }

    void start() {
        if (anim != null) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1300);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> { phase = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    void stop() { if (anim != null) { anim.cancel(); anim = null; } }

    @Override protected void onDetachedFromWindow() { stop(); super.onDetachedFromWindow(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        grad = new LinearGradient(0, 0, w * 0.5f, 0, new int[]{Th.c(0x00FFFFFF), Th.c(0x14FFFFFF), Th.c(0x00FFFFFF)}, null, Shader.TileMode.CLAMP);
        shine.setShader(grad);
    }

    private void block(Canvas c, float l, float t, float w, float h, float rad) {
        r.set(l * d, t * d, (l + w) * d, (t + h) * d);
        c.drawRoundRect(r, rad * d, rad * d, base);
        c.drawRoundRect(r, rad * d, rad * d, shine);
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth();
        if (w == 0 || grad == null) return;
        m.setTranslate(-w * 0.5f + phase * w * 1.5f, 0);
        grad.setLocalMatrix(m);
        float W = w / d;
        if (feedTop <= 0) {
        // título (dos líneas) y datos
        block(c, 12, 14, W - 60, 16, 4);
        block(c, 12, 36, W * 0.55f, 16, 4);
        block(c, 12, 60, W * 0.4f, 10, 3);
        // canal
        block(c, 12, 84, 36, 36, 18);
        block(c, 56, 96, W * 0.3f, 12, 3);
        block(c, W - 102, 90, 90, 26, 13);
        // botones
        float x = 12;
        for (int i = 0; i < 5 && x < W - 60; i++) { block(c, x, 134, 64, 32, 16); x += 72; }
        // comentarios
        block(c, 12, 180, W - 24, 64, 12);
        // vídeos relacionados
        }
        float y = feedTop > 0 ? feedTop : 260;
        float th = (W) * 9f / 16f;
        while (y * d < getHeight()) {
            block(c, 0, y, W, th, 0);
            block(c, 12, y + th + 12, 36, 36, 18);
            block(c, 58, y + th + 14, W - 90, 14, 4);
            block(c, 58, y + th + 36, W * 0.45f, 10, 3);
            y += th + 80;
        }
    }
}
