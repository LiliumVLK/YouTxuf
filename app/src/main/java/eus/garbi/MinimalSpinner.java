package eus.garbi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Ruedecilla de carga clásica, fina y discreta. */
public class MinimalSpinner extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private ValueAnimator anim;
    private float t;

    public MinimalSpinner(Context c, AttributeSet a) {
        super(c, a);
        float d = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xD9FFFFFF);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(1.6f * d);
        track.setColor(0x1AFFFFFF);
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); start(); }
    @Override protected void onDetachedFromWindow() { if (anim != null) anim.cancel(); super.onDetachedFromWindow(); }

    @Override protected void onVisibilityChanged(View v, int vis) {
        super.onVisibilityChanged(v, vis);
        if (vis == VISIBLE && isShown()) start(); else if (anim != null) anim.cancel();
    }

    private void start() {
        if (anim != null && anim.isRunning()) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1300);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = p.getStrokeWidth();
        r.set(s, s, getWidth() - s, getHeight() - s);
        c.drawOval(r, track);
        // arco que gira y respira, como la ruedecilla clásica
        float sweep = 40 + 220 * (float) (0.5 - 0.5 * Math.cos(t * 2 * Math.PI));
        float start = t * 720f - 90;
        c.drawArc(r, start, sweep, false, p);
    }
}
