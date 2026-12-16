package eus.garbi.dl;

import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.Build;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Unir vídeo y audio, y convertir audio, con las herramientas del propio Android. */
public final class MediaOps {
    private MediaOps() { }

    public interface Progress { void on(float f) throws IOException; }

    /** Recorte en curso (microsegundos); clipToUs <= 0 = sin recorte. Las descargas van de una en una, así que basta con esto. */
    public static volatile long clipFromUs, clipToUs;
    private static boolean clipping() { return clipToUs > 0; }

    private static int track(MediaExtractor ex, String prefix) {
        for (int i = 0; i < ex.getTrackCount(); i++) {
            String m = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
            if (m != null && m.startsWith(prefix)) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ unir vídeo + audio (sin recomprimir)

    public static void mux(File v, File a, File out, boolean webm, double durS, Progress p) throws IOException {
        MediaExtractor ev = new MediaExtractor(), ea = null;
        MediaMuxer mx = null;
        try {
            ev.setDataSource(v.getAbsolutePath());
            int tv = track(ev, "video/");
            if (tv < 0) throw new IOException("Vídeo sin pista de imagen");
            ev.selectTrack(tv);
            int ta = -1;
            if (a != null) {
                ea = new MediaExtractor();
                ea.setDataSource(a.getAbsolutePath());
                ta = track(ea, "audio/");
                if (ta >= 0) ea.selectTrack(ta);
            }
            mx = new MediaMuxer(out.getAbsolutePath(), webm ? MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM : MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int mv, ma = -1;
            try {
                mv = mx.addTrack(ev.getTrackFormat(tv));
                if (ta >= 0) ma = mx.addTrack(ea.getTrackFormat(ta));
            } catch (Exception e) {
                throw new IOException("Este móvil no puede unir ese formato (" + ev.getTrackFormat(tv).getString(MediaFormat.KEY_MIME) + "). Prueba con " + (webm ? "MP4" : "WEBM") + ".");
            }
            mx.start();
            ByteBuffer bv = ByteBuffer.allocateDirect(8 << 20), ba = ByteBuffer.allocateDirect(1 << 20);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean vDone = false, aDone = ta < 0;
            long durUs = (long) (durS * 1e6);
            // recorte sin recomprimir: la imagen solo puede empezar en un fotograma clave, así que se arranca en el
            // anterior al inicio pedido (unos segundos antes como mucho) y el audio se alinea con él
            long base = 0, end = Long.MAX_VALUE;
            if (clipping()) {
                ev.seekTo(clipFromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                base = Math.max(0, ev.getSampleTime());
                if (ta >= 0) { ea.seekTo(base, MediaExtractor.SEEK_TO_CLOSEST_SYNC); while (ea.getSampleTime() >= 0 && ea.getSampleTime() < base) ea.advance(); }
                end = clipToUs;
                durUs = Math.max(1, end - base);
            }
            long lastP = 0;
            while (!vDone || !aDone) {
                long tvTime = vDone ? Long.MAX_VALUE : ev.getSampleTime();
                long taTime = aDone ? Long.MAX_VALUE : ea.getSampleTime();
                if (!vDone && (tvTime < 0 || tvTime > end)) { vDone = true; continue; }
                if (!aDone && (taTime < 0 || taTime > end)) { aDone = true; continue; }
                boolean useV = tvTime <= taTime;
                MediaExtractor ex = useV ? ev : ea;
                ByteBuffer b = useV ? bv : ba;
                if (Build.VERSION.SDK_INT >= 28) {
                    long need = ex.getSampleSize();
                    if (need > b.capacity()) {
                        b = ByteBuffer.allocateDirect((int) (need + (1 << 20)));
                        if (useV) bv = b; else ba = b;
                    }
                }
                b.clear();
                int n = ex.readSampleData(b, 0);
                if (n < 0) { if (useV) vDone = true; else aDone = true; continue; }
                info.offset = 0;
                info.size = n;
                info.presentationTimeUs = Math.max(0, ex.getSampleTime() - base);
                info.flags = (ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0 ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                mx.writeSampleData(useV ? mv : ma, b, info);
                ex.advance();
                if (durUs > 0 && info.presentationTimeUs - lastP > 500_000) {
                    lastP = info.presentationTimeUs;
                    p.on(Math.min(1f, info.presentationTimeUs / (float) durUs));
                }
            }
            mx.stop();
        } finally {
            try { if (mx != null) mx.release(); } catch (Exception ignored) { }
            ev.release();
            if (ea != null) ea.release();
        }
    }

    // ------------------------------------------------------------------ audio original sin recomprimir

    /** AAC de YouTube a .m4a normal. */
    public static void copyAac(File in, File out, Progress p) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        MediaMuxer mx = null;
        try {
            ex.setDataSource(in.getAbsolutePath());
            int t = track(ex, "audio/");
            ex.selectTrack(t);
            MediaFormat f = ex.getTrackFormat(t);
            long dur = f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : 0;
            mx = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int m = mx.addTrack(f);
            mx.start();
            ByteBuffer b = ByteBuffer.allocateDirect(1 << 20);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int k = 0;
            long base = 0, end = Long.MAX_VALUE;
            if (clipping()) { ex.seekTo(clipFromUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC); base = Math.max(0, ex.getSampleTime()); end = clipToUs; dur = Math.max(1, end - base); }
            while (true) {
                b.clear();
                int n = ex.readSampleData(b, 0);
                if (n < 0 || ex.getSampleTime() > end) break;
                info.set(0, n, Math.max(0, ex.getSampleTime() - base), MediaCodec.BUFFER_FLAG_KEY_FRAME);
                mx.writeSampleData(m, b, info);
                ex.advance();
                if (dur > 0 && (++k & 255) == 0) p.on(Math.min(1f, info.presentationTimeUs / (float) dur));
            }
            mx.stop();
        } finally {
            try { if (mx != null) mx.release(); } catch (Exception ignored) { }
            ex.release();
        }
    }

    /** Opus de YouTube (WebM) a .opus (Ogg), sin recomprimir. */
    public static void copyOpus(File in, File out, String title, String artist, String year, String comment, Progress p) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        try (OutputStream os = new BufferedOutputStream(new FileOutputStream(out), 1 << 16)) {
            ex.setDataSource(in.getAbsolutePath());
            int t = track(ex, "audio/");
            ex.selectTrack(t);
            MediaFormat f = ex.getTrackFormat(t);
            long dur = f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : 0;
            byte[] head = null;
            ByteBuffer csd = f.getByteBuffer("csd-0");
            if (csd != null) {
                byte[] c = new byte[csd.remaining()];
                csd.duplicate().get(c);
                if (c.length >= 19 && c[0] == 'O' && c[1] == 'p' && c[4] == 'H') head = c;
            }
            if (head == null) {
                int ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                int pre = 312;
                ByteBuffer d = f.getByteBuffer("csd-1");
                if (d != null && d.remaining() >= 8) pre = (int) (d.duplicate().order(ByteOrder.nativeOrder()).getLong() * 48000L / 1_000_000_000L);
                head = AudioOut.OggOpus.head(ch, pre, 48000);
            }
            AudioOut.OggOpus og = new AudioOut.OggOpus(os, head, title, artist, year, comment);
            ByteBuffer b = ByteBuffer.allocate(1 << 16);
            byte[] arr = new byte[1 << 16];
            int k = 0;
            long base = 0, end = Long.MAX_VALUE;
            if (clipping()) { ex.seekTo(clipFromUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC); base = Math.max(0, ex.getSampleTime()); end = clipToUs; dur = Math.max(1, end - base); }
            while (true) {
                b.clear();
                int n = ex.readSampleData(b, 0);
                if (n < 0 || ex.getSampleTime() > end) break;
                if (arr.length < n) arr = new byte[n];
                b.get(arr, 0, n);
                og.packet(arr, n);
                long ts = ex.getSampleTime() - base;
                ex.advance();
                if (dur > 0 && (++k & 255) == 0) p.on(Math.min(1f, ts / (float) dur));
            }
            og.finish();
        } finally {
            ex.release();
        }
    }

    // ------------------------------------------------------------------ decodificar a PCM y convertir

    public interface Sink {
        void start(int rate, int ch) throws IOException;
        void write(float[] s, int n) throws IOException;   // muestras intercaladas
        void finish() throws IOException;
    }

    /** Decodifica el audio, lo adapta (frecuencia/canales) y lo entrega al destino. */
    public static void transcode(File in, int outRate, int outCh, Sink sink, Progress p, Job job) throws IOException {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec dec = null;
        try {
            ex.setDataSource(in.getAbsolutePath());
            int t = track(ex, "audio/");
            ex.selectTrack(t);
            MediaFormat f = ex.getTrackFormat(t);
            long dur = f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : (long) (job.dur * 1e6);
            dec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            dec.configure(f, null, null, 0);
            dec.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inEos = false;
            int srcRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), srcCh = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean isFloat = false;
            AudioOut.Resampler rs = null;
            boolean started = false;
            float[] fl = new float[0];
            long lastP = 0;
            long base = 0, end = Long.MAX_VALUE;
            if (clipping()) { ex.seekTo(clipFromUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC); base = Math.max(0, ex.getSampleTime()); end = clipToUs; dur = Math.max(1, end - base); lastP = base; }
            while (true) {
                if (job.cancel) throw new IOException("Cancelado");
                if (!inEos) {
                    int ii = dec.dequeueInputBuffer(10_000);
                    if (ii >= 0) {
                        ByteBuffer ib = dec.getInputBuffer(ii);
                        int n = ex.readSampleData(ib, 0);
                        if (n < 0 || ex.getSampleTime() > end) {
                            dec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inEos = true;
                        } else {
                            dec.queueInputBuffer(ii, 0, n, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int oi = dec.dequeueOutputBuffer(info, 10_000);
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = dec.getOutputFormat();
                    srcRate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    srcCh = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    isFloat = of.containsKey(MediaFormat.KEY_PCM_ENCODING) && of.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT;
                    continue;
                }
                if (oi < 0) continue;
                if (!started) {
                    int r = outRate > 0 ? outRate : srcRate, c = outCh > 0 ? outCh : Math.min(2, srcCh);
                    rs = new AudioOut.Resampler(srcRate, r, srcCh, c);
                    sink.start(r, c);
                    started = true;
                }
                ByteBuffer ob = dec.getOutputBuffer(oi);
                if (info.size > 0 && ob != null) {
                    ob.position(info.offset);
                    ob.limit(info.offset + info.size);
                    ob.order(ByteOrder.LITTLE_ENDIAN);
                    int n = isFloat ? info.size / 4 : info.size / 2;
                    if (fl.length < n) fl = new float[n];
                    if (isFloat) ob.asFloatBuffer().get(fl, 0, n);
                    else { java.nio.ShortBuffer sb = ob.asShortBuffer(); for (int i = 0; i < n; i++) fl[i] = sb.get(i) / 32768f; }
                    float[] o = rs.process(fl, n / srcCh);
                    if (o.length > 0) sink.write(o, o.length);
                }
                dec.releaseOutputBuffer(oi, false);
                if (dur > 0 && info.presentationTimeUs - lastP > 300_000) {
                    lastP = info.presentationTimeUs;
                    p.on(Math.max(0f, Math.min(1f, (info.presentationTimeUs - base) / (float) dur)));
                }
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
            if (!started) throw new IOException("No se pudo leer el audio");
            sink.finish();
        } finally {
            try { if (dec != null) { dec.stop(); dec.release(); } } catch (Exception ignored) { }
            ex.release();
        }
    }

    // ------------------------------------------------------------------ destinos

    public static Sink mp3(File out, int kbps, int mode, byte[] id3) {
        return new Sink() {
            FileOutputStream fo; BufferedOutputStream bo; Mp3Enc enc; int ch; short[] sh = new short[0];
            @Override public void start(int rate, int c) throws IOException {
                ch = c;
                fo = new FileOutputStream(out);
                if (id3 != null) fo.write(id3);
                bo = new BufferedOutputStream(fo, 1 << 16);
                enc = new Mp3Enc(rate, c, kbps, 0, mode, bo);
            }
            @Override public void write(float[] s, int n) throws IOException {
                if (sh.length < n) sh = new short[n];
                for (int i = 0; i < n; i++) sh[i] = (short) Math.max(-32768, Math.min(32767, Math.round(s[i] * 32767f)));
                enc.encode(sh, n / ch);
            }
            @Override public void finish() throws IOException {
                enc.finish();
                bo.close();
                try (RandomAccessFile rf = new RandomAccessFile(out, "rw")) { enc.writeVbrTag(rf, id3 == null ? 0 : id3.length); }
            }
        };
    }

    public static Sink wav(File out, int bits, String title, String artist, String year) {
        return new Sink() {
            AudioOut.Wav w;
            @Override public void start(int rate, int ch) throws IOException { w = new AudioOut.Wav(new RandomAccessFile(out, "rw"), rate, ch, bits, title, artist, year); }
            @Override public void write(float[] s, int n) throws IOException { w.write(s, n); }
            @Override public void finish() throws IOException { w.close(); }
        };
    }

    /** AAC (M4A) con la tasa de bits elegida. */
    public static Sink aac(File out, int kbps) { return new CodecSink(out, MediaFormat.MIMETYPE_AUDIO_AAC, kbps, 16, 0); }

    /** FLAC sin pérdidas. */
    public static Sink flac(File out, int bits, int level) { return new CodecSink(out, MediaFormat.MIMETYPE_AUDIO_FLAC, 0, bits, level); }

    private static final class CodecSink implements Sink {
        final File out; final String mime; final int kbps, bits, level;
        MediaCodec enc; MediaMuxer mx; int mt = -1; boolean mxStarted;
        RandomAccessFile flacOut; boolean flacHead;
        int rate, ch; long frames; boolean floatIn;
        final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

        CodecSink(File out, String mime, int kbps, int bits, int level) { this.out = out; this.mime = mime; this.kbps = kbps; this.bits = bits; this.level = level; }

        @Override public void start(int rate, int ch) throws IOException {
            this.rate = rate; this.ch = ch;
            MediaFormat f = MediaFormat.createAudioFormat(mime, rate, ch);
            if (mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC)) {
                f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
                f.setInteger(MediaFormat.KEY_BIT_RATE, kbps * 1000);
            } else {
                f.setInteger(MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, level);
                if (bits > 16 && Build.VERSION.SDK_INT >= 31) { f.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_FLOAT); floatIn = true; }
            }
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 1 << 16);
            enc = MediaCodec.createEncoderByType(mime);
            try { enc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); }
            catch (Exception e) {
                if (!floatIn) throw e;
                floatIn = false;
                f.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT);
                enc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            }
            enc.start();
            if (mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC)) mx = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            else { flacOut = new RandomAccessFile(out, "rw"); flacOut.setLength(0); }
        }

        @Override public void write(float[] s, int n) throws IOException {
            int off = 0;
            while (off < n) {
                int ii = enc.dequeueInputBuffer(10_000);
                if (ii < 0) { drain(false); continue; }
                ByteBuffer ib = enc.getInputBuffer(ii);
                ib.clear();
                ib.order(ByteOrder.nativeOrder());
                int bps = floatIn ? 4 : 2;
                int cnt = Math.min(n - off, (ib.capacity() / bps / ch) * ch);
                if (floatIn) { ib.asFloatBuffer().put(s, off, cnt); }
                else {
                    java.nio.ShortBuffer sb = ib.asShortBuffer();
                    for (int i = 0; i < cnt; i++) sb.put((short) Math.max(-32768, Math.min(32767, Math.round(s[off + i] * 32767f))));
                }
                long pts = frames * 1_000_000L / rate;
                enc.queueInputBuffer(ii, 0, cnt * bps, pts, 0);
                frames += cnt / ch;
                off += cnt;
                drain(false);
            }
        }

        @Override public void finish() throws IOException {
            int ii;
            while ((ii = enc.dequeueInputBuffer(10_000)) < 0) drain(false);
            enc.queueInputBuffer(ii, 0, 0, frames * 1_000_000L / rate, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            drain(true);
            try { enc.stop(); enc.release(); } catch (Exception ignored) { }
            if (mx != null) { if (mxStarted) mx.stop(); mx.release(); }
            if (flacOut != null) {
                patchFlacTotal();
                flacOut.close();
            }
        }

        private void drain(boolean toEnd) throws IOException {
            while (true) {
                int oi = enc.dequeueOutputBuffer(info, toEnd ? 10_000 : 0);
                if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) { if (!toEnd) return; else continue; }
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (mx != null && !mxStarted) { mt = mx.addTrack(enc.getOutputFormat()); mx.start(); mxStarted = true; }
                    continue;
                }
                if (oi < 0) continue;
                ByteBuffer ob = enc.getOutputBuffer(oi);
                boolean cfg = (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
                if (ob != null && info.size > 0) {
                    ob.position(info.offset);
                    ob.limit(info.offset + info.size);
                    if (mx != null) {
                        if (!cfg && mxStarted) mx.writeSampleData(mt, ob, info);
                    } else {
                        byte[] d = new byte[info.size];
                        ob.get(d);
                        if (!flacHead) {
                            if (!(d.length >= 4 && d[0] == 'f' && d[1] == 'L' && d[2] == 'a' && d[3] == 'C')) flacOut.write(new byte[]{'f', 'L', 'a', 'C'});
                            flacHead = true;
                        }
                        flacOut.write(d);
                    }
                }
                boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                enc.releaseOutputBuffer(oi, false);
                if (eos) return;
            }
        }

        /** Rellena el total de muestras en STREAMINFO (el codificador de Android lo deja a 0). */
        private void patchFlacTotal() {
            try {
                byte[] h = new byte[26];
                flacOut.seek(0);
                flacOut.readFully(h);
                if (h[0] != 'f' || (h[4] & 0x7F) != 0) return;
                // STREAMINFO: 8 + 10 bytes → luego 20 bits de frecuencia, 3 de canales, 5 de bits, 36 de muestras
                int base = 8 + 10;
                long total = frames & 0xFFFFFFFFFL;
                h[base + 3] = (byte) ((h[base + 3] & 0xF0) | (int) ((total >> 32) & 0x0F));
                h[base + 4] = (byte) (total >> 24);
                h[base + 5] = (byte) (total >> 16);
                h[base + 6] = (byte) (total >> 8);
                h[base + 7] = (byte) total;
                flacOut.seek(base + 3);
                flacOut.write(h, base + 3, 5);
            } catch (Exception ignored) { }
        }
    }
}
