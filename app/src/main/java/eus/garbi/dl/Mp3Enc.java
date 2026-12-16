package eus.garbi.dl;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;

import de.sciss.jump3r.mp3.BitStream;
import de.sciss.jump3r.mp3.GainAnalysis;
import de.sciss.jump3r.mp3.GetAudio;
import de.sciss.jump3r.mp3.ID3Tag;
import de.sciss.jump3r.mp3.Lame;
import de.sciss.jump3r.mp3.LameGlobalFlags;
import de.sciss.jump3r.mp3.MPEGMode;
import de.sciss.jump3r.mp3.Parse;
import de.sciss.jump3r.mp3.Presets;
import de.sciss.jump3r.mp3.Quantize;
import de.sciss.jump3r.mp3.QuantizePVT;
import de.sciss.jump3r.mp3.Reservoir;
import de.sciss.jump3r.mp3.Takehiro;
import de.sciss.jump3r.mp3.VBRTag;
import de.sciss.jump3r.mp3.VbrMode;
import de.sciss.jump3r.mp3.Version;
import de.sciss.jump3r.mpg.Common;
import de.sciss.jump3r.mpg.Interface;
import de.sciss.jump3r.mpg.MPGLib;

/** Codificador MP3 (LAME en Java puro, sin javax.sound). */
public final class Mp3Enc {
    private final Lame lame = new Lame();
    private final VBRTag vbr = new VBRTag();
    private final LameGlobalFlags gfp;
    private final int ch;
    private final OutputStream out;
    private final byte[] buf = new byte[1 << 17];

    /**
     * @param kbps   tasa fija en kbps, o negativo para VBR (-1 = V0 … -10 = V9)
     * @param outRate frecuencia de salida (0 = la misma)
     * @param mode   0 auto/joint, 1 estéreo, 2 mono
     */
    public Mp3Enc(int inRate, int channels, int kbps, int outRate, int mode, OutputStream out) {
        this.ch = channels;
        this.out = out;
        GetAudio gaud = new GetAudio();
        GainAnalysis ga = new GainAnalysis();
        BitStream bs = new BitStream();
        Presets p = new Presets();
        QuantizePVT qupvt = new QuantizePVT();
        Quantize qu = new Quantize();
        Version ver = new Version();
        ID3Tag id3 = new ID3Tag();
        Reservoir rv = new Reservoir();
        Takehiro tak = new Takehiro();
        Parse parse = new Parse();
        MPGLib mpg = new MPGLib();
        Interface intf = new Interface();
        Common common = new Common();
        lame.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg);
        bs.setModules(ga, mpg, ver, vbr);
        id3.setModules(bs, ver);
        p.setModules(lame);
        qu.setModules(bs, rv, qupvt, tak);
        qupvt.setModules(tak, rv, lame.enc.psy);
        rv.setModules(bs);
        tak.setModules(qupvt);
        vbr.setModules(lame, bs, ver);
        gaud.setModules(parse, mpg);
        parse.setModules(ver, id3, p);
        mpg.setModules(intf, common);
        intf.setModules(vbr, common);

        gfp = lame.lame_init();
        gfp.num_channels = channels;
        gfp.in_samplerate = inRate;
        if (outRate > 0) gfp.out_samplerate = outRate;
        if (mode == 2 || channels == 1) gfp.mode = MPEGMode.MONO;
        else if (mode == 1) gfp.mode = MPEGMode.STEREO;
        else gfp.mode = MPEGMode.JOINT_STEREO;
        if (kbps < 0) {
            gfp.VBR = VbrMode.vbr_default;
            gfp.VBR_q = Math.min(9, -kbps - 1);
            gfp.bWriteVbrTag = true;
        } else {
            gfp.VBR = VbrMode.vbr_off;
            gfp.brate = kbps;
            gfp.bWriteVbrTag = false;
        }
        gfp.quality = 2;   // alta calidad (q2), velocidad razonable
        id3.id3tag_init(gfp);
        gfp.write_id3tag_automatic = false;
        if (lame.lame_init_params(gfp) < 0) throw new IllegalArgumentException("Parámetros MP3 no válidos");
    }

    /** Muestras de 16 bits intercaladas (canales = los indicados). */
    public void encode(short[] pcm, int frames) throws IOException {
        int[] l = new int[frames], r = new int[frames];
        if (ch == 2) {
            for (int i = 0; i < frames; i++) { l[i] = pcm[i * 2] << 16; r[i] = pcm[i * 2 + 1] << 16; }
        } else {
            for (int i = 0; i < frames; i++) { l[i] = r[i] = pcm[i] << 16; }
        }
        int off = 0;
        while (off < frames) {
            int n = Math.min(4608, frames - off);
            int[] a = l, b = r;
            if (off != 0 || n != frames) {
                a = new int[n]; b = new int[n];
                System.arraycopy(l, off, a, 0, n);
                System.arraycopy(r, off, b, 0, n);
            }
            int w = lame.lame_encode_buffer_int(gfp, a, b, n, buf, 0, buf.length);
            if (w < 0) throw new IOException("Error MP3 " + w);
            if (w > 0) out.write(buf, 0, w);
            off += n;
        }
    }

    public void finish() throws IOException {
        int w = lame.lame_encode_flush(gfp, buf, 0, buf.length);
        if (w > 0) out.write(buf, 0, w);
        out.flush();
    }

    /** Escribe la cabecera VBR (Xing/LAME) tras la etiqueta ID3, para que la duración sea exacta. */
    public void writeVbrTag(RandomAccessFile f, long id3Size) {
        try {
            if (gfp.bWriteVbrTag) {
                byte[] t = new byte[VBRTag.MAXFRAMESIZE];
                int n = vbr.getLameTagFrame(gfp, t);
                if (n > 0 && n <= t.length) { f.seek(id3Size); f.write(t, 0, n); }
            }
        } catch (Exception ignored) { }
        lame.lame_close(gfp);
    }
}
