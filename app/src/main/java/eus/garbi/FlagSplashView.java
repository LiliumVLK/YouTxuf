package eus.garbi;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.graphics.PathParser;

/**
 * Animación de arranque: recuadro rojo → mástil que crece → bandera que se despliega ondeando
 * (malla deformada con luces y sombras) → calavera que cae desde el espectador y se posa en la tela
 * → la bandera se calma hasta quedar exactamente como el icono.
 * Todas las medidas van en las unidades del icono (ic_launcher_fg, 108×108).
 */
public class FlagSplashView extends View {

    // línea de tiempo (ms)
    static final float T_BOX0 = 0, T_BOX1 = 520;
    static final float T_POLE0 = 380, T_POLE1 = 860;
    static final float T_UNF0 = 820, T_UNF1 = 1600;
    static final float T_DROP0 = 1500, T_DROP1 = 2180;
    static final float T_CALM = 3250, T_END = 3350;
    static final float W = 0.0105f;                // velocidad de la onda (rad/ms)

    static final String BOX = "M85.99,54.00L85.99,54.84L85.98,55.68L85.97,56.52L85.96,57.36L85.94,58.21L85.91,59.06L85.86,59.91L85.80,60.76L85.74,61.63L85.67,62.49L85.58,63.36L85.50,64.24L85.41,65.13L85.30,66.03L85.17,66.92L85.03,67.83L84.83,68.72L84.59,69.59L84.26,70.43L83.86,71.24L83.37,71.99L82.80,72.69L82.15,73.33L81.43,73.91L80.62,74.40L79.73,74.80L78.77,75.12L77.77,75.35L76.74,75.53L75.72,75.67L74.70,75.77L73.72,75.86L72.78,75.94L71.85,76.00L70.95,76.05L70.09,76.11L69.26,76.16L68.44,76.20L67.64,76.22L66.87,76.25L66.11,76.26L65.38,76.30L64.66,76.32L63.97,76.35L63.28,76.37L62.61,76.39L61.94,76.38L61.29,76.39L60.64,76.40L60.02,76.42L59.39,76.44L58.78,76.47L58.17,76.47L57.57,76.49L56.96,76.49L56.37,76.49L55.77,76.49L55.18,76.49L54.59,76.49L54.00,76.50L53.41,76.49L52.82,76.49L52.23,76.49L51.63,76.49L51.04,76.49L50.43,76.49L49.83,76.49L49.22,76.47L48.61,76.44L47.98,76.42L47.36,76.40L46.72,76.38L46.06,76.38L45.39,76.39L44.72,76.37L44.03,76.35L43.34,76.32L42.62,76.31L41.89,76.27L41.13,76.26L40.35,76.23L39.55,76.21L38.74,76.16L37.91,76.11L37.05,76.05L36.15,76.00L35.22,75.94L34.27,75.87L33.29,75.78L32.27,75.68L31.25,75.54L30.23,75.36L29.22,75.12L28.24,74.82L27.35,74.42L26.52,73.95L25.78,73.38L25.14,72.74L24.58,72.02L24.10,71.26L23.71,70.45L23.40,69.60L23.14,68.73L22.94,67.84L22.79,66.94L22.66,66.04L22.55,65.15L22.46,64.26L22.37,63.38L22.29,62.50L22.23,61.63L22.17,60.77L22.11,59.92L22.08,59.06L22.05,58.21L22.01,57.36L21.99,56.52L21.98,55.68L21.97,54.84L21.97,54.00L21.97,53.16L21.97,52.32L21.98,51.48L22.00,50.63L22.04,49.79L22.07,48.94L22.11,48.08L22.16,47.22L22.22,46.36L22.28,45.49L22.36,44.62L22.45,43.74L22.55,42.85L22.66,41.96L22.79,41.06L22.94,40.16L23.14,39.27L23.38,38.39L23.69,37.54L24.08,36.73L24.56,35.96L25.13,35.26L25.77,34.61L26.51,34.05L27.32,33.56L28.22,33.16L29.18,32.85L30.18,32.60L31.21,32.42L32.24,32.29L33.25,32.18L34.23,32.09L35.20,32.03L36.12,31.96L37.02,31.91L37.89,31.86L38.72,31.81L39.54,31.77L40.33,31.74L41.11,31.70L41.86,31.69L42.60,31.67L43.32,31.65L44.02,31.62L44.71,31.60L45.38,31.57L46.04,31.55L46.69,31.54L47.34,31.54L47.97,31.52L48.59,31.52L49.21,31.51L49.83,31.51L50.43,31.51L51.04,31.51L51.63,31.51L52.23,31.51L52.82,31.51L53.41,31.51L54.00,31.50L54.59,31.51L55.18,31.51L55.77,31.51L56.37,31.51L56.96,31.51L57.57,31.51L58.17,31.51L58.79,31.51L59.40,31.53L60.03,31.54L60.66,31.55L61.30,31.55L61.95,31.57L62.62,31.58L63.29,31.61L63.98,31.63L64.67,31.66L65.40,31.67L66.14,31.69L66.89,31.70L67.67,31.74L68.46,31.77L69.28,31.81L70.11,31.86L70.98,31.91L71.88,31.96L72.80,32.03L73.75,32.11L74.74,32.20L75.74,32.31L76.75,32.45L77.78,32.63L78.79,32.87L79.76,33.18L80.65,33.58L81.48,34.05L82.22,34.62L82.87,35.26L83.43,35.97L83.90,36.74L84.29,37.55L84.60,38.40L84.83,39.28L85.03,40.17L85.19,41.07L85.31,41.97L85.42,42.86L85.52,43.75L85.60,44.63L85.68,45.50L85.75,46.37L85.81,47.23L85.85,48.09L85.90,48.94L85.93,49.79L85.95,50.64L85.97,51.48L86.00,52.32L85.99,53.16Z";
    static final String POLE_SH = "M47.6,44.6V76.5H48.5V44.6A0.45,0.45 0,0 0,47.6 44.6Z";
    static final String POLE = "M46,43.2V76.5H47.6V43.2A0.8,0.8 0,0 0,46 43.2Z";
    static final String SKULL = "M52.7,44.2C55.1,44.2 56.6,45.9 56.6,48C56.6,49.4 56,50.3 55.2,50.9V52.3C55.2,52.8 54.8,53.1 54.4,53.1H51C50.6,53.1 50.2,52.8 50.2,52.3V50.9C49.4,50.3 48.8,49.4 48.8,48C48.8,45.9 50.3,44.2 52.7,44.2Z";

    // zona de la bandera (con margen) que se pinta en los mapas de bits
    static final float FX0 = 47.0f, FY0 = 43.6f, FW = 18.2f, FH = 21.2f;
    static final float PX = 47.8f, PY0 = 44.7f, FLAG_W = 16.4f, FLAG_H = 18.9f, FCY = 54.15f;
    // centro de la calavera ya colocada
    static final float SKX = 53.2f, SKY = 53.9f;
    static final int NX = 30, NY = 22;

    private final Path boxP, poleShP, poleP, tri;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint bmp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap flagPlain, flagSkull, skullOnly;
    private final float[] verts = new float[(NX + 1) * (NY + 1) * 2];
    private final int[] colors = new int[(NX + 1) * (NY + 1)];
    private final float[] tmp = new float[3];
    private final RectF region = new RectF(FX0, FY0, FX0 + FW, FY0 + FH);
    private final Path clip = new Path();
    private float k, unf, unfH, amp, impact;
    private long t0 = -1;
    private boolean done;

    public FlagSplashView(Context c) { this(c, null); }

    public FlagSplashView(Context c, AttributeSet a) {
        super(c, a);
        boxP = PathParser.createPathFromPathData(BOX);
        poleShP = PathParser.createPathFromPathData(POLE_SH);
        poleP = PathParser.createPathFromPathData(POLE);
        tri = new Path();
        tri.moveTo(47.8f, 44.7f); tri.lineTo(64.2f, 54.15f); tri.lineTo(47.8f, 63.6f); tri.close();
        shadow.setColorFilter(new PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN));
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(Color.WHITE);
    }

    /** Arranca la animación desde el principio. */
    public void start() {
        t0 = SystemClock.uptimeMillis();
        done = false;
        postInvalidateOnAnimation();
    }

    /** Milisegundos que dura la animación completa. */
    public static long duration() { return (long) T_END; }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float d = getResources().getDisplayMetrics().density;
        k = Math.min(d * 2.75f, w * 0.48f / 64f);
        buildBitmaps();
    }

    private static Matrix group(float px, float py, float s, float tx, float ty) {
        Matrix m = new Matrix();
        m.setScale(s, s, px, py);
        m.postTranslate(tx, ty);
        return m;
    }

    private void drawSkull(Canvas c) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.save();
        c.concat(group(52.7f, 50.7f, 0.62f, 0.5f, 3.5f));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(1.45f);
        p.setColor(0xFFFF0000);
        Path bones = new Path();
        bones.moveTo(49.1f, 51.9f); bones.lineTo(56.3f, 55.9f);
        bones.moveTo(49.1f, 55.9f); bones.lineTo(56.3f, 51.9f);
        c.drawPath(bones, p);
        c.concat(group(52.7f, 49f, 0.84f, 0f, -0.2f));
        Path sk = PathParser.createPathFromPathData(SKULL);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFF0000);
        c.drawPath(sk, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.8f);
        p.setColor(Color.WHITE);
        c.drawPath(sk, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(51.4f, 48.3f, 1f, p);
        c.drawCircle(54f, 48.3f, 1f, p);
        c.restore();
    }

    private void buildBitmaps() {
        if (k <= 0) return;
        float bs = k * 3f;
        int bw = (int) Math.ceil(FW * bs), bh = (int) Math.ceil(FH * bs);
        if (flagPlain != null && flagPlain.getWidth() == bw) return;
        flagPlain = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        flagSkull = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        skullOnly = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Paint w = new Paint(Paint.ANTI_ALIAS_FLAG);
        w.setColor(Color.WHITE);
        Canvas c = new Canvas(flagPlain);
        c.scale(bw / FW, bh / FH); c.translate(-FX0, -FY0);
        c.drawPath(tri, w);
        c = new Canvas(flagSkull);
        c.scale(bw / FW, bh / FH); c.translate(-FX0, -FY0);
        c.drawPath(tri, w);
        drawSkull(c);
        c = new Canvas(skullOnly);
        c.scale(bw / FW, bh / FH); c.translate(-FX0, -FY0);
        drawSkull(c);
    }

    // ---------- curvas ----------
    private static float clamp(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }
    private static float prog(float t, float a, float b) { return clamp((t - a) / (b - a)); }
    private static float easeOut(float p) { float q = 1 - p; return 1 - q * q * q; }
    private static float smooth(float p) { return p * p * (3 - 2 * p); }
    private static float backOut(float p, float s) { float q = p - 1; return q * q * ((s + 1) * q + s) + 1; }

    /** Posición deformada de un punto de la tela (unidades del icono) → tmp[0], tmp[1]; tmp[2] = pendiente (luz). */
    private void cloth(float bx, float by, float t) {
        float d = (bx - PX) / FLAG_W;
        if (d < 0) d = 0;
        float v = (by - PY0) / FLAG_H;
        float x = PX + (bx - PX) * unf;
        // tela arrugada mientras se despliega
        float cr = 1 - unf;
        x += cr * 1.1f * d * (float) Math.sin(d * Math.PI * 5 + t * 0.014f);
        double ph = d * 2 * Math.PI * 1.1 + v * 1.25 - t * W;
        float sn = (float) Math.sin(ph), cs = (float) Math.cos(ph);
        float ad = amp * (float) Math.pow(d, 1.15) * 1.9f;
        float y = by + ad * sn + amp * 0.4f * d * (float) Math.sin(ph * 1.9 + v * 2.3);
        x -= amp * 0.6f * d * (1 - cs) * 0.5f;
        // la tela recogida también es más estrecha
        y = FCY + (y - FCY) * (0.55f + 0.45f * unfH);
        // golpe de la calavera: la tela cede un poco hacia dentro alrededor del impacto
        if (impact > 0) {
            float wgt = Math.min(1f, d * 3f), f = 1 - 0.05f * impact * wgt;
            x = SKX + (x - SKX) * f;
            y = SKY + (y - SKY) * f;
        }
        tmp[0] = x; tmp[1] = y;
        tmp[2] = cs * (float) Math.pow(d, 0.6) + cr * 0.6f * (float) Math.cos(d * Math.PI * 5 + t * 0.014f);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (k <= 0 || flagPlain == null) return;
        float t = t0 < 0 ? 0 : SystemClock.uptimeMillis() - t0;
        if (t >= T_END) { t = T_END; done = true; }

        // valores de esta imagen
        float pu = prog(t, T_UNF0, T_UNF1);
        unf = t < T_UNF0 ? 0 : Math.max(0.02f, Math.min(1.08f, backOut(pu, 1.1f)));
        if (pu >= 1) unf = 1;
        unfH = clamp(unf * 1.4f);
        if (t < T_UNF0) amp = 0;
        else if (t < T_UNF1) amp = 1.05f * smooth(prog(t, T_UNF0, T_UNF0 + 180));
        else if (t < T_DROP1) amp = 1.05f - 0.5f * smooth(prog(t, T_UNF1, T_DROP1));
        else {
            float s = prog(t, T_DROP1, T_CALM), fade = 1 - smooth(s);
            amp = (0.55f + 0.7f * (float) Math.exp(-(t - T_DROP1) / 240f)) * fade;
        }
        impact = t >= T_DROP1 ? (float) Math.exp(-(t - T_DROP1) / 110f) * (1 - prog(t, T_DROP1, T_DROP1 + 500)) : 0;

        c.save();
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        // pequeño temblor del logo con el golpe
        float shake = t >= T_DROP1 ? 0.7f * (float) Math.sin((t - T_DROP1) * 0.045f) * (float) Math.exp(-(t - T_DROP1) / 130f) : 0;
        c.translate(cx, cy + shake * k);
        c.scale(k, k);
        c.translate(-54f, -54f);

        // 1. recuadro rojo
        float pb = prog(t, T_BOX0, T_BOX1);
        if (pb > 0) {
            float s = 0.62f + 0.38f * backOut(pb, 1.7f);
            fill.setColor(0xFFFF0000);
            fill.setAlpha((int) (255 * clamp(pb * 2.4f)));
            c.save();
            c.scale(s, s, 54f, 54f);
            c.drawPath(boxP, fill);
            c.restore();
        }

        // 2. mástil que crece de abajo arriba
        float pp = easeOut(prog(t, T_POLE0, T_POLE1));
        if (pp > 0) {
            float top = 76.5f - (76.5f - 42.3f) * pp;
            c.save();
            c.clipRect(45f, top, 49.5f, 76.6f);
            fill.setAlpha(255);
            fill.setColor(0x26000000);
            c.drawPath(poleShP, fill);
            fill.setColor(Color.WHITE);
            c.drawPath(poleP, fill);
            c.restore();
        }

        // 3. bandera: malla deformada que ondea, con luces y sombras de los pliegues
        boolean landed = t >= T_DROP1;
        if (t >= T_UNF0) {
            int i = 0;
            for (int yy = 0; yy <= NY; yy++) {
                float by = FY0 + FH * yy / NY;
                for (int xx = 0; xx <= NX; xx++) {
                    float bx = FX0 + FW * xx / NX;
                    cloth(bx, by, t);
                    verts[i * 2] = tmp[0];
                    verts[i * 2 + 1] = tmp[1];
                    float sh = 1f - amp * (0.10f + 0.20f * tmp[2]) - (1 - unf) * 0.15f;
                    if (sh > 1) sh = 1;
                    if (sh < 0.55f) sh = 0.55f;
                    int g = (int) (sh * 255);
                    colors[i] = 0xFF000000 | (g << 16) | (g << 8) | g;
                    i++;
                }
            }
            bmp.setAlpha((int) (255 * clamp(prog(t, T_UNF0, T_UNF0 + 140))));
            c.drawBitmapMesh(landed ? flagSkull : flagPlain, NX, NY, verts, 0, colors, 0, bmp);
        }

        // 4. calavera que cae desde el espectador (de muy cerca a la tela)
        if (t >= T_DROP0 && !landed) {
            float p = prog(t, T_DROP0, T_DROP1);
            float z = 1 - p * p;                         // altura sobre la tela (gravedad)
            float sc = 1f / (1f - 0.9f * z);            // perspectiva
            cloth(SKX, SKY, t);
            float sx = tmp[0], sy = tmp[1];
            // sombra sobre la tela: grande y difusa arriba, pequeña y nítida al llegar
            c.save();
            clip.reset();
            clip.moveTo(PX, FCY - FLAG_H * 0.62f); clip.lineTo(PX + FLAG_W * 1.06f, FCY); clip.lineTo(PX, FCY + FLAG_H * 0.62f); clip.close();
            c.clipPath(clip);
            float ss = 1f + z * 0.9f, ox = z * 2.6f, oy = z * 3.4f, blur = z * 1.6f;
            int sa = (int) (110 * clamp(p * 1.8f) * (1 - 0.45f * z));
            shadow.setAlpha(Math.max(0, sa / 5));
            for (int j = 0; j < 5; j++) {
                float jx = j == 0 ? 0 : (float) Math.cos(j * 1.2566) * blur, jy = j == 0 ? 0 : (float) Math.sin(j * 1.2566) * blur;
                c.save();
                c.translate(sx + ox + jx, sy + oy + jy);
                c.scale(ss, ss);
                c.translate(-SKX, -SKY);
                c.drawBitmap(skullOnly, null, region, shadow);
                c.restore();
            }
            c.restore();
            // la calavera
            c.save();
            c.translate(sx, sy - z * 2.5f);
            c.rotate(-16f * z);
            c.scale(sc, sc);
            c.translate(-SKX, -SKY);
            bmp.setAlpha((int) (255 * clamp(p / 0.14f)));
            c.drawBitmap(skullOnly, null, region, bmp);
            c.restore();
        }

        // 5. onda expansiva sobre la tela al posarse
        if (landed && t < T_DROP1 + 480) {
            float q = prog(t, T_DROP1, T_DROP1 + 480);
            cloth(SKX, SKY, t);
            c.save();
            clip.reset();
            clip.moveTo(PX, FCY - FLAG_H * 0.55f); clip.lineTo(PX + FLAG_W, FCY); clip.lineTo(PX, FCY + FLAG_H * 0.55f); clip.close();
            c.clipPath(clip);
            ring.setStrokeWidth(0.9f * (1 - q) + 0.1f);
            ring.setAlpha((int) (150 * (1 - q) * (1 - q)));
            c.drawCircle(tmp[0], tmp[1], 2.5f + easeOut(q) * 9f, ring);
            c.restore();
        }

        c.restore();
        if (!done) postInvalidateOnAnimation();
    }
}
