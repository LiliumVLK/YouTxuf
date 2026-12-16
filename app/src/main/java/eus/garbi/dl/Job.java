package eus.garbi.dl;

/** Una descarga en cola con todas sus opciones. */
public final class Job {
    public int nid;                       // id de la notificación
    public String vid, title, artist, year, thumb;
    public double dur;                    // segundos
    public boolean video;

    // vídeo
    public String container = "mp4";      // mp4 | webm
    public String vUrl; public long vLen;
    public String aUrl; public long aLen; public String aExt; // audio (vídeo o fuente de audio)
    public String subUrl, subLang;
    public String label;                  // p. ej. «1080p 60 fps · MP4»

    // audio
    public String fmt = "mp3";            // mp3 | m4a | wav | flac | opus | aac
    public int kbps = 320;                // MP3 negativo = VBR (-1 = V0 …)
    public int rate;                      // 0 = la de origen
    public int channels;                  // 0 = origen, 1 mono, 2 estéreo
    public int stereoMode;                // MP3: 0 conjunto, 1 estéreo
    public int bits = 16;                 // WAV / FLAC
    public int flacLevel = 5;
    public boolean tags = true;

    // recorte: guardar solo de clipFrom a clipTo (segundos); clipTo <= 0 = entero
    public double clipFrom, clipTo;

    public volatile boolean cancel;
    public volatile int pct = -1;
    public volatile String phase = "En cola";
}
