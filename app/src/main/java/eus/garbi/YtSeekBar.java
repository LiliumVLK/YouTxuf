package eus.garbi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Barra de progreso al estilo de la app de YouTube: fina, roja, con bolita al mostrar controles. */
public class YtSeekBar extends View {
    public interface Listener { void onScrubStart(); void onScrub(float f); void onScrubEnd(float f); }

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), buf = new Paint(Paint.ANTI_ALIAS_FLAG),
            played = new Paint(Paint.ANTI_ALIAS_FLAG), thumb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress, buffered, thumbScale;
    private float[] segs = new float[0];   // pares inicio/fin (0..1) de segmentos de SponsorBlock
    private final Paint segPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean interactive, scrubbing;
    private Listener listener;
    private final float d;

    public YtSeekBar(Context c, AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        bg.setColor(0x26FFFFFF);
        buf.setColor(0x4DFFFFFF);
        played.setColor(0xE6FFFFFF);
        thumb.setColor(0xFFFFFFFF);
        segPaint.setColor(0xB3FFD54F);
    }

    public void setSegments(float[] pairs) { segs = pairs == null ? new float[0] : pairs; invalidate(); }

    public void setListener(Listener l) { listener = l; }

    /** Color de la parte ya vista (blanco normal; directo: azul si vas atrás, rojo si vas al ritmo). */
    public void setPlayedColor(int col) {
        if (played.getColor() == col) return;
        played.setColor(col);
        thumb.setColor(col == 0xE6FFFFFF ? 0xFFFFFFFF : col);
        invalidate();
    }
    public void setProgress(float p) { if (!scrubbing) { progress = clamp(p); invalidate(); } }
    public void setBuffered(float b) { buffered = clamp(b); invalidate(); }
    public boolean isScrubbing() { return scrubbing; }

    private boolean locked;
    private Runnable onLocked;
    /** Directo sin retroceso: la barra no se puede arrastrar (al tocarla se avisa). */
    public void setLocked(boolean l, Runnable msg) { locked = l; onLocked = msg; }

    public void setInteractive(boolean on) {
        if (interactive == on) return;
        interactive = on;
        animate().cancel();
        android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(thumbScale, on ? 1f : 0f);
        va.setDuration(180);
        va.addUpdateListener(x -> { thumbScale = (float) x.getAnimatedValue(); invalidate(); });
        va.start();
    }

    static float clamp(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }

    @Override
    protected void onDraw(Canvas c) {
        float h = (scrubbing ? 3.5f : 2f) * d;
        float pad = 0;
        float w = getWidth() - pad * 2;
        float y = getHeight() - h / 2f - (scrubbing ? 4 * d : 0);
        float top = y - h / 2f, bot = y + h / 2f;
        c.drawRect(pad, top, pad + w, bot, bg);
        c.drawRect(pad, top, pad + w * Math.max(buffered, progress), bot, buf);
        c.drawRect(pad, top, pad + w * progress, bot, played);
        for (int i = 0; i + 1 < segs.length; i += 2) c.drawRect(pad + w * segs[i], top, pad + w * segs[i + 1], bot, segPaint);
        float r = (scrubbing ? 6.5f : 4.5f) * d * thumbScale;
        if (r > 0.5f) c.drawCircle(pad + w * progress, y, r, thumb);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (locked && e.getActionMasked() == MotionEvent.ACTION_DOWN) { if (onLocked != null) onLocked.run(); return true; }
        if (locked) return true;
        if (!interactive && !scrubbing) return false;
        float f = clamp(e.getX() / Math.max(1, getWidth()));
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                scrubbing = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                progress = f;
                if (listener != null) { listener.onScrubStart(); listener.onScrub(f); }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                progress = f;
                if (listener != null) listener.onScrub(f);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                scrubbing = false;
                progress = f;
                if (listener != null) listener.onScrubEnd(f);
                invalidate();
                return true;
        }
        return false;
    }
}
