package eus.garbi.dl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/** Piezas en Java puro: etiquetas, WAV, Ogg Opus, remuestreo y subtítulos. */
public final class AudioOut {
    private AudioOut() { }

    // ------------------------------------------------------------------ ID3v2.3 (MP3)

    public static byte[] id3(String title, String artist, String album, String year, String comment, byte[] jpeg) {
        ByteArrayOutputStream fr = new ByteArrayOutputStream();
        try {
            textFrame(fr, "TIT2", title);
            textFrame(fr, "TPE1", artist);
            textFrame(fr, "TALB", album);
            textFrame(fr, "TYER", year);
            if (comment != null && !comment.isEmpty()) {
                byte[] t = utf16(comment);
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                b.write(1); b.write("spa".getBytes(StandardCharsets.ISO_8859_1));
                b.write(0xFF); b.write(0xFE); b.write(0); b.write(0);   // descripción vacía (UTF-16 con BOM)
                b.write(t);
                frame(fr, "COMM", b.toByteArray());
            }
            if (jpeg != null && jpeg.length > 0) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                b.write(0);
                b.write("image/jpeg".getBytes(StandardCharsets.ISO_8859_1)); b.write(0);
                b.write(3);       // portada
                b.write(0);       // sin descripción
                b.write(jpeg);
                frame(fr, "APIC", b.toByteArray());
            }
        } catch (IOException ignored) { }
        byte[] body = fr.toByteArray();
        int pad = 512;
        int size = body.length + pad;
        byte[] out = new byte[10 + size];
        out[0] = 'I'; out[1] = 'D'; out[2] = '3'; out[3] = 3; out[4] = 0; out[5] = 0;
        out[6] = (byte) ((size >> 21) & 0x7F); out[7] = (byte) ((size >> 14) & 0x7F);
        out[8] = (byte) ((size >> 7) & 0x7F); out[9] = (byte) (size & 0x7F);
        System.arraycopy(body, 0, out, 10, body.length);
        return out;
    }

    private static byte[] utf16(String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_16LE);
        byte[] o = new byte[b.length + 2];
        o[0] = (byte) 0xFF; o[1] = (byte) 0xFE;
        System.arraycopy(b, 0, o, 2, b.length);
        return o;
    }

    private static void textFrame(ByteArrayOutputStream fr, String id, String v) throws IOException {
        if (v == null || v.isEmpty()) return;
        byte[] t = utf16(v);
        byte[] d = new byte[t.length + 1];
        d[0] = 1;
        System.arraycopy(t, 0, d, 1, t.length);
        frame(fr, id, d);
    }

    private static void frame(ByteArrayOutputStream fr, String id, byte[] d) throws IOException {
        fr.write(id.getBytes(StandardCharsets.ISO_8859_1));
        int n = d.length;
        fr.write(n >>> 24); fr.write(n >>> 16); fr.write(n >>> 8); fr.write(n);
        fr.write(0); fr.write(0);
        fr.write(d);
    }

    // ------------------------------------------------------------------ WAV

    /** Escritor WAV: 16 / 24 bits enteros o 32 bits flotante. */
    public static final class Wav {
        private final RandomAccessFile f;
        private final int bits, ch, rate;
        private long data;
        private final byte[] info;
        private byte[] tmp = new byte[0];

        public Wav(RandomAccessFile f, int rate, int ch, int bits, String title, String artist, String year) throws IOException {
            this.f = f; this.rate = rate; this.ch = ch; this.bits = bits;
            info = listInfo(title, artist, year);
            f.setLength(0);
            header();
        }

        private void header() throws IOException {
            int bps = bits / 8;
            boolean flt = bits == 32;
            ByteArrayOutputStream h = new ByteArrayOutputStream();
            h.write("RIFF".getBytes(StandardCharsets.US_ASCII)); le32(h, (int) Math.min(0xFFFFFFFFL, 4 + 8 + 16 + (info.length > 0 ? 8 + info.length : 0) + 8 + data));
            h.write("WAVE".getBytes(StandardCharsets.US_ASCII));
            h.write("fmt ".getBytes(StandardCharsets.US_ASCII)); le32(h, 16);
            le16(h, flt ? 3 : 1); le16(h, ch); le32(h, rate); le32(h, rate * ch * bps); le16(h, ch * bps); le16(h, bits);
            if (info.length > 0) { h.write("LIST".getBytes(StandardCharsets.US_ASCII)); le32(h, info.length); h.write(info); }
            h.write("data".getBytes(StandardCharsets.US_ASCII)); le32(h, (int) Math.min(0xFFFFFFFFL, data));
            f.seek(0);
            f.write(h.toByteArray());
        }

        public void write(float[] s, int n) throws IOException {
            int bps = bits / 8;
            if (tmp.length < n * bps) tmp = new byte[n * bps];
            int o = 0;
            for (int i = 0; i < n; i++) {
                float v = Math.max(-1f, Math.min(1f, s[i]));
                if (bits == 16) {
                    int x = Math.round(v * 32767f);
                    tmp[o++] = (byte) x; tmp[o++] = (byte) (x >> 8);
                } else if (bits == 24) {
                    int x = Math.round(v * 8388607f);
                    tmp[o++] = (byte) x; tmp[o++] = (byte) (x >> 8); tmp[o++] = (byte) (x >> 16);
                } else {
                    int x = Float.floatToIntBits(v);
                    tmp[o++] = (byte) x; tmp[o++] = (byte) (x >> 8); tmp[o++] = (byte) (x >> 16); tmp[o++] = (byte) (x >> 24);
                }
            }
            f.write(tmp, 0, o);
            data += o;
        }

        public void close() throws IOException {
            if ((data & 1) == 1) f.write(0);
            header();
            f.close();
        }

        private static byte[] listInfo(String title, String artist, String year) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try {
                b.write("INFO".getBytes(StandardCharsets.US_ASCII));
                sub(b, "INAM", title); sub(b, "IART", artist); sub(b, "ICRD", year); sub(b, "ISFT", "YouTxuf");
            } catch (IOException ignored) { }
            return b.size() > 4 ? b.toByteArray() : new byte[0];
        }

        private static void sub(ByteArrayOutputStream b, String id, String v) throws IOException {
            if (v == null || v.isEmpty()) return;
            byte[] t = v.getBytes(StandardCharsets.UTF_8);
            int n = t.length + 1;
            b.write(id.getBytes(StandardCharsets.US_ASCII)); le32(b, n); b.write(t); b.write(0);
            if ((n & 1) == 1) b.write(0);
        }
    }

    static void le16(OutputStream o, int v) throws IOException { o.write(v); o.write(v >> 8); }
    static void le32(OutputStream o, int v) throws IOException { o.write(v); o.write(v >> 8); o.write(v >> 16); o.write(v >> 24); }

    // ------------------------------------------------------------------ Ogg Opus (copia sin recomprimir)

    public static final class OggOpus {
        private final OutputStream out;
        private final int serial = (int) (System.nanoTime() & 0x7FFFFFFF);
        private int seq;
        private long granule;
        private final ByteArrayOutputStream pageData = new ByteArrayOutputStream();
        private final ByteArrayOutputStream lacing = new ByteArrayOutputStream();
        private int pagePackets;
        private long pageGranuleStart;

        public OggOpus(OutputStream out, byte[] opusHead, String title, String artist, String year, String comment) throws IOException {
            this.out = out;
            page(opusHead, 0x02, 0);
            ByteArrayOutputStream t = new ByteArrayOutputStream();
            t.write("OpusTags".getBytes(StandardCharsets.US_ASCII));
            byte[] vendor = "YouTxuf".getBytes(StandardCharsets.UTF_8);
            le32(t, vendor.length); t.write(vendor);
            java.util.List<String> c = new java.util.ArrayList<>();
            if (title != null && !title.isEmpty()) c.add("TITLE=" + title);
            if (artist != null && !artist.isEmpty()) c.add("ARTIST=" + artist);
            if (year != null && !year.isEmpty()) c.add("DATE=" + year);
            if (comment != null && !comment.isEmpty()) c.add("COMMENT=" + comment);
            le32(t, c.size());
            for (String s : c) { byte[] b = s.getBytes(StandardCharsets.UTF_8); le32(t, b.length); t.write(b); }
            page(t.toByteArray(), 0, 0);
        }

        /** Un paquete Opus; los paquetes se agrupan en páginas de ~1 s. */
        public void packet(byte[] p, int len) throws IOException {
            granule += samples(p, len);
            int n = len;
            while (n >= 255) { lacing.write(255); n -= 255; }
            lacing.write(n);
            pageData.write(p, 0, len);
            pagePackets++;
            if (lacing.size() > 230 || granule - pageGranuleStart >= 48000) flush(false);
        }

        public void finish() throws IOException { flush(true); out.flush(); }

        private void flush(boolean last) throws IOException {
            if (pagePackets == 0 && !last) return;
            writePage(lacing.toByteArray(), pageData.toByteArray(), last ? 0x04 : 0, granule);
            lacing.reset(); pageData.reset(); pagePackets = 0; pageGranuleStart = granule;
        }

        private void page(byte[] data, int flags, long gp) throws IOException {
            ByteArrayOutputStream l = new ByteArrayOutputStream();
            int n = data.length;
            while (n >= 255) { l.write(255); n -= 255; }
            l.write(n);
            writePage(l.toByteArray(), data, flags, gp);
        }

        private void writePage(byte[] lace, byte[] data, int flags, long gp) throws IOException {
            byte[] h = new byte[27 + lace.length];
            h[0] = 'O'; h[1] = 'g'; h[2] = 'g'; h[3] = 'S'; h[4] = 0; h[5] = (byte) flags;
            for (int i = 0; i < 8; i++) h[6 + i] = (byte) (gp >>> (8 * i));
            for (int i = 0; i < 4; i++) h[14 + i] = (byte) (serial >>> (8 * i));
            for (int i = 0; i < 4; i++) h[18 + i] = (byte) (seq >>> (8 * i));
            h[26] = (byte) lace.length;
            System.arraycopy(lace, 0, h, 27, lace.length);
            int crc = 0;
            crc = crc(crc, h, h.length);
            crc = crc(crc, data, data.length);
            for (int i = 0; i < 4; i++) h[22 + i] = (byte) (crc >>> (8 * i));
            out.write(h);
            out.write(data);
            seq++;
        }

        private static final int[] T = new int[256];
        static {
            for (int i = 0; i < 256; i++) {
                int r = i << 24;
                for (int j = 0; j < 8; j++) r = (r & 0x80000000) != 0 ? (r << 1) ^ 0x04C11DB7 : r << 1;
                T[i] = r;
            }
        }

        private static int crc(int c, byte[] b, int n) {
            for (int i = 0; i < n; i++) c = (c << 8) ^ T[((c >>> 24) & 0xFF) ^ (b[i] & 0xFF)];
            return c;
        }

        /** Muestras (a 48 kHz) que contiene un paquete Opus según su TOC. */
        static int samples(byte[] p, int len) {
            if (len < 1) return 0;
            int toc = p[0] & 0xFF, cfg = toc >> 3;
            int fs;
            if (cfg < 12) fs = new int[]{480, 960, 1920, 2880}[cfg & 3];
            else if (cfg < 16) fs = (cfg & 1) == 0 ? 480 : 960;
            else fs = new int[]{120, 240, 480, 960}[cfg & 3];
            int c = toc & 3, frames;
            if (c == 0) frames = 1;
            else if (c == 3) frames = len > 1 ? (p[1] & 0x3F) : 1;
            else frames = 2;
            return fs * frames;
        }

        public static byte[] head(int channels, int preSkip, int rate) {
            byte[] h = new byte[19];
            System.arraycopy("OpusHead".getBytes(StandardCharsets.US_ASCII), 0, h, 0, 8);
            h[8] = 1; h[9] = (byte) channels;
            h[10] = (byte) preSkip; h[11] = (byte) (preSkip >> 8);
            h[12] = (byte) rate; h[13] = (byte) (rate >> 8); h[14] = (byte) (rate >> 16); h[15] = (byte) (rate >> 24);
            return h;
        }
    }

    // ------------------------------------------------------------------ remuestreo (sinc con ventana) y canales

    /** Convierte frecuencia y número de canales de un flujo de muestras flotantes intercaladas. */
    public static final class Resampler {
        private final int inCh, outCh;
        private final double step;          // muestras de entrada por muestra de salida
        private final boolean same;
        private static final int TAPS = 16;  // a cada lado
        private float[][] hist;              // historial por canal
        private int histLen;
        private double pos;                  // posición (en muestras de entrada) dentro del historial
        private final double cutoff;

        public Resampler(int inRate, int outRate, int inCh, int outCh) {
            this.inCh = inCh; this.outCh = outCh;
            this.step = (double) inRate / outRate;
            this.same = inRate == outRate;
            this.cutoff = Math.min(1.0, 1.0 / step) * 0.97;
            hist = new float[outCh][0];
            pos = TAPS;
        }

        private float[] mixCh(float[] in, int frames, int c) {
            float[] o = new float[frames];
            for (int i = 0; i < frames; i++) {
                if (outCh == inCh) o[i] = in[i * inCh + c];
                else if (outCh == 1) { float s = 0; for (int k = 0; k < inCh; k++) s += in[i * inCh + k]; o[i] = s / inCh; }
                else o[i] = in[i * inCh + Math.min(c, inCh - 1)];
            }
            return o;
        }

        /** Devuelve muestras intercaladas de salida. */
        public float[] process(float[] in, int frames) {
            if (same) {
                if (inCh == outCh) { float[] o = new float[frames * inCh]; System.arraycopy(in, 0, o, 0, o.length); return o; }
                float[] o = new float[frames * outCh];
                for (int c = 0; c < outCh; c++) { float[] m = mixCh(in, frames, c); for (int i = 0; i < frames; i++) o[i * outCh + c] = m[i]; }
                return o;
            }
            float[][] chans = new float[outCh][];
            for (int c = 0; c < outCh; c++) {
                float[] m = mixCh(in, frames, c);
                float[] h = new float[histLen + frames];
                System.arraycopy(hist[c], 0, h, 0, histLen);
                System.arraycopy(m, 0, h, histLen, frames);
                chans[c] = h;
            }
            int total = histLen + frames;
            int maxOut = (int) ((total - TAPS - pos) / step) + 2;
            float[] o = new float[Math.max(0, maxOut) * outCh];
            int n = 0;
            double p = pos;
            while (p + TAPS < total) {
                int i0 = (int) Math.floor(p);
                double frac = p - i0;
                for (int c = 0; c < outCh; c++) {
                    float[] h = chans[c];
                    double acc = 0, wsum = 0;
                    for (int k = -TAPS + 1; k <= TAPS; k++) {
                        int idx = i0 + k;
                        if (idx < 0 || idx >= total) continue;
                        double x = k - frac;
                        double w = sinc(x * cutoff) * cutoff * win(x / TAPS);
                        acc += h[idx] * w; wsum += w;
                    }
                    o[n * outCh + c] = (float) (wsum != 0 ? acc / wsum : 0);
                }
                n++;
                p += step;
            }
            // conservar las últimas 2*TAPS muestras
            int keepFrom = Math.max(0, (int) Math.floor(p) - TAPS);
            histLen = total - keepFrom;
            for (int c = 0; c < outCh; c++) {
                float[] h = new float[histLen];
                System.arraycopy(chans[c], keepFrom, h, 0, histLen);
                hist[c] = h;
            }
            pos = p - keepFrom;
            if (n * outCh == o.length) return o;
            float[] r = new float[n * outCh];
            System.arraycopy(o, 0, r, 0, r.length);
            return r;
        }

        private static double sinc(double x) { return x == 0 ? 1 : Math.sin(Math.PI * x) / (Math.PI * x); }
        private static double win(double x) { return Math.abs(x) >= 1 ? 0 : 0.5 + 0.5 * Math.cos(Math.PI * x); }
    }

    // ------------------------------------------------------------------ subtítulos WebVTT → SRT

    public static String vttToSrt(String vtt) {
        StringBuilder o = new StringBuilder();
        String[] lines = vtt.replace("\r", "").split("\n");
        int n = 0;
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i];
            if (!l.contains("-->")) continue;
            String[] p = l.split("-->");
            String a = fix(p[0].trim()), b = fix(p[1].trim().split(" ")[0]);
            StringBuilder txt = new StringBuilder();
            int j = i + 1;
            while (j < lines.length && !lines[j].trim().isEmpty()) {
                String t = lines[j].replaceAll("<[^>]+>", "").trim();
                if (!t.isEmpty()) { if (txt.length() > 0) txt.append('\n'); txt.append(t); }
                j++;
            }
            i = j;
            if (txt.length() == 0) continue;
            o.append(++n).append('\n').append(a).append(" --> ").append(b).append('\n').append(txt).append("\n\n");
        }
        return o.toString();
    }

    private static String fix(String t) {
        String[] p = t.split(":");
        if (p.length == 2) t = "00:" + t;
        return t.replace('.', ',');
    }
}
