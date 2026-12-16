package eus.garbi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Onda del doble toque para avanzar/retroceder 10 s, como en la app de YouTube. */
public class SeekRipple extends View {
    private final Paint area = new Paint(Paint.ANTI_ALIAS_FLAG), ripple = new Paint(Paint.ANTI_ALIAS_FLAG),
            tri = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean right, visible;
    private int seconds;
    private float tx, ty, rip, alpha, phase;
    private ValueAnimator ripAnim, fadeAnim, triAnim;
    private final float d;
    private final Path path = new Path();

    public SeekRipple(Context c, AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        area.setColor(0x33FFFFFF);
        ripple.setColor(0x33FFFFFF);
        tri.setColor(0xFFFFFFFF);
        text.setColor(0xFFFFFFFF);
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(false);
    }

    /** Muestra la onda; devuelve los segundos acumulados. */
    public int show(boolean right, float x, float y, boolean accumulate) {
        if (!accumulate || this.right != right || !visible) seconds = 0;
        this.right = right;
        seconds += App.prefs.getInt("dtSeek", 10);
        tx = x; ty = y;
        visible = true;
        if (ripAnim != null) ripAnim.cancel();
        ripAnim = ValueAnimator.ofFloat(0, 1);
        ripAnim.setDuration(450);
        ripAnim.setInterpolator(new DecelerateInterpolator());
        ripAnim.addUpdateListener(a -> { rip = (float) a.getAnimatedValue(); invalidate(); });
        ripAnim.start();
        if (fadeAnim != null) fadeAnim.cancel();
        alpha = 1f;
        fadeAnim = ValueAnimator.ofFloat(1f, 0f);
        fadeAnim.setStartDelay(650);
        fadeAnim.setDuration(300);
        fadeAnim.addUpdateListener(a -> { alpha = (float) a.getAnimatedValue(); invalidate(); });
        fadeAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator an) { if (alpha <= 0.01f) visible = false; invalidate(); }
        });
        fadeAnim.start();
        if (triAnim == null) {
            triAnim = ValueAnimator.ofFloat(0, 3);
            triAnim.setDuration(900);
            triAnim.setRepeatCount(ValueAnimator.INFINITE);
            triAnim.addUpdateListener(a -> { phase = (float) a.getAnimatedValue(); if (visible) invalidate(); });
        }
        if (!triAnim.isStarted()) triAnim.start();
        return seconds;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!visible) { if (triAnim != null && triAnim.isStarted()) triAnim.cancel(); return; }
        int w = getWidth(), h = getHeight();
        int a = (int) (255 * alpha);
        // zona curva del lado tocado
        c.save();
        float R = h * 1.1f;
        float cx = right ? w + R * 0.55f : -R * 0.55f;
        path.reset();
        path.addCircle(cx, h / 2f, R, Path.Direction.CW);
        c.clipPath(path);
        area.setAlpha((int) (0x1F * alpha));
        c.drawRect(0, 0, w, h, area);
        // onda que se expande desde el dedo
        ripple.setAlpha((int) (0x26 * (1 - rip) * alpha));
        c.drawCircle(tx, ty, rip * h * 0.9f, ripple);
        c.restore();
        // triángulos animados y texto
        float zx = right ? w * 0.82f : w * 0.18f, zy = h / 2f - 6 * d;
        float s = 5.5f * d;
        for (int i = 0; i < 3; i++) {
            int idx = right ? i : 2 - i;
            float on = Math.max(0f, 1f - Math.abs(phase - idx - 0.5f));
            tri.setAlpha((int) (a * (0.35f + 0.65f * on)));
            float ox = zx + (i - 1) * s * 1.6f;
            path.reset();
            if (right) { path.moveTo(ox - s / 2, zy - s / 2); path.lineTo(ox + s / 2, zy); path.lineTo(ox - s / 2, zy + s / 2); }
            else { path.moveTo(ox + s / 2, zy - s / 2); path.lineTo(ox - s / 2, zy); path.lineTo(ox + s / 2, zy + s / 2); }
            path.close();
            c.drawPath(path, tri);
        }
        text.setAlpha(a);
        text.setTextSize(11 * d);
        c.drawText(seconds + " s", zx, zy + 22 * d, text);
    }
}
