import eus.garbi.cat.SearchCore;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.zip.Deflater;

/**
 * El catálogo de MusicBrainz «en la nube»: archivos que YouTxuf lee a trozos (peticiones con Range), sin servidor.
 *
 *  nube-terms.bin  para cada palabra, las fichas de los discos que la llevan (en el título o el artista), de la más
 *                  conocida a la menos, en trozos comprimidos: [u32 tamaño][u16 fichas][deflate…]…
 *  nube-dict.bin   las palabras en orden, en bloques comprimidos de 512: palabra, nº de discos, dónde están y cuánto ocupan
 *  nube-dict.idx   (pequeño, se guarda en el móvil) la primera palabra de cada bloque y dónde está el bloque
 *  nube.json       versión y tamaños
 *
 * Una ficha: gid (16 bytes), tipo (1), sec (varint), año (u16), ediciones (varint), título y artista (varint + UTF-8).
 * Uso: java NubeBuilder index.db carpeta_de_salida
 */
public class NubeBuilder {
    static final int PER_CHUNK = 200, PER_BLOCK = 512;

    public static void main(String[] a) throws Exception {
        long t0 = System.currentTimeMillis();
        File out = new File(a[1]);
        out.mkdirs();
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + a[0]);
        String stamp = "";
        try (ResultSet r = c.createStatement().executeQuery("SELECT v FROM meta WHERE k='stamp'")) { if (r.next()) stamp = r.getString(1); }
        int total;
        try (ResultSet r = c.createStatement().executeQuery("SELECT count(*) FROM album")) { r.next(); total = r.getInt(1); }
        System.out.println(total + " discos, copia del " + stamp);
        // cada versión con sus propios nombres: mientras se sube la nueva, la anterior sigue entera (nube.json, el último, dice cuál vale)
        String tag = stamp.replaceAll("[^0-9]", "");
        tag = tag.length() >= 8 ? tag.substring(0, 8) : String.valueOf(System.currentTimeMillis() / 1000);
        String fTerms = "nube-terms-" + tag + ".bin", fDict = "nube-dict-" + tag + ".bin", fIdx = "nube-dict-" + tag + ".idx";

        // 1. las fichas, ordenadas de la más conocida a la menos (así cada palabra tiene primero lo que más se busca)
        int[] order;
        int[] nArr = new int[total];
        byte[][] rec = new byte[total][];
        String[][] text = new String[total][];
        int i = 0;
        try (ResultSet r = c.createStatement().executeQuery("SELECT gid,title,artist,type,sec,year,n FROM album ORDER BY n DESC, id")) {
            while (r.next()) {
                byte[] gid = r.getBytes(1);
                String title = r.getString(2) == null ? "" : r.getString(2), artist = r.getString(3) == null ? "" : r.getString(3);
                ByteArrayOutputStream b = new ByteArrayOutputStream(80);
                b.write(gid == null || gid.length != 16 ? new byte[16] : gid);
                b.write(r.getInt(4) & 0xFF);
                varint(b, r.getInt(5));
                int y = r.getInt(6);
                b.write((y >> 8) & 0xFF); b.write(y & 0xFF);
                varint(b, r.getInt(7));
                str(b, title); str(b, artist);
                rec[i] = b.toByteArray();
                text[i] = new String[]{title, artist};
                if (++i % 1000000 == 0) System.out.println("  fichas " + i + " · " + secs(t0));
            }
        }
        c.close();

        // 2. palabra → discos (por su puesto en el orden de arriba)
        HashMap<String, Integer> tid = new HashMap<>(4_000_000);
        ArrayList<String> terms = new ArrayList<>(4_000_000);
        long[] pairs = new long[40_000_000];
        int np = 0;
        HashSet<String> seen = new HashSet<>();
        for (int k = 0; k < total; k++) {
            seen.clear();
            for (String s : text[k]) for (String w : SearchCore.tokens(s)) if (w.length() <= 60) seen.add(w);
            text[k] = null;
            for (String w : seen) {
                Integer id = tid.get(w);
                if (id == null) { id = terms.size(); tid.put(w, id); terms.add(w); }
                if (np == pairs.length) pairs = Arrays.copyOf(pairs, pairs.length + pairs.length / 2);
                pairs[np++] = ((long) id << 32) | k;
            }
            if ((k + 1) % 1000000 == 0) System.out.println("  palabras " + (k + 1) + " · " + terms.size() + " distintas · " + np + " enlaces · " + secs(t0));
        }
        text = null; tid = null;
        // las palabras en orden alfabético (el mismo compareTo que usará el móvil)
        Integer[] idx = new Integer[terms.size()];
        for (int k = 0; k < idx.length; k++) idx[k] = k;
        final ArrayList<String> tt = terms;
        Arrays.sort(idx, (x, y) -> tt.get(x).compareTo(tt.get(y)));
        int[] rankOf = new int[idx.length];
        for (int k = 0; k < idx.length; k++) rankOf[idx[k]] = k;
        for (int k = 0; k < np; k++) pairs[k] = ((long) rankOf[(int) (pairs[k] >>> 32)] << 32) | (pairs[k] & 0xFFFFFFFFL);
        Arrays.sort(pairs, 0, np);
        System.out.println("ordenado · " + secs(t0));

        // 3. escribir
        Deflater d = new Deflater(6);
        try (BufferedOutputStream tb = new BufferedOutputStream(new FileOutputStream(new File(out, fTerms)), 1 << 20);
             BufferedOutputStream db = new BufferedOutputStream(new FileOutputStream(new File(out, fDict)), 1 << 20)) {
            ByteArrayOutputStream idxOut = new ByteArrayOutputStream();
            ByteArrayOutputStream block = new ByteArrayOutputStream();
            long tOff = 0, dOff = 0;
            int inBlock = 0, blocks = 0;
            String firstOfBlock = null;
            int p = 0;
            ByteArrayOutputStream raw = new ByteArrayOutputStream(1 << 16);
            while (p < np) {
                int term = (int) (pairs[p] >>> 32);
                int q = p;
                while (q < np && (int) (pairs[q] >>> 32) == term) q++;
                int count = q - p;
                long start = tOff;
                int firstLen = 0;
                for (int s = p; s < q; s += PER_CHUNK) {
                    raw.reset();
                    int e = Math.min(q, s + PER_CHUNK);
                    for (int k = s; k < e; k++) raw.write(rec[(int) pairs[k]]);
                    byte[] z = deflate(d, raw.toByteArray());
                    writeU32(tb, z.length); tb.write(((e - s) >> 8) & 0xFF); tb.write((e - s) & 0xFF); tb.write(z);
                    int len = 6 + z.length;
                    if (s == p) firstLen = len;
                    tOff += len;
                }
                String w = terms.get(idx[term]);
                if (inBlock == 0) firstOfBlock = w;
                str(block, w); varint(block, count); varlong(block, start); varlong(block, tOff - start); varint(block, firstLen);
                if (++inBlock == PER_BLOCK) { dOff += flushBlock(d, db, block, idxOut, firstOfBlock, dOff); inBlock = 0; blocks++; }
                p = q;
            }
            if (inBlock > 0) { dOff += flushBlock(d, db, block, idxOut, firstOfBlock, dOff); blocks++; }
            ByteArrayOutputStream head = new ByteArrayOutputStream();
            varint(head, blocks);
            head.write(idxOut.toByteArray());
            try (FileOutputStream f = new FileOutputStream(new File(out, fIdx))) { f.write(deflate(d, head.toByteArray())); }
            String json = "{\"v\":1,\"stamp\":\"" + stamp + "\",\"terms_file\":\"" + fTerms + "\",\"dict_file\":\"" + fDict + "\",\"idx_file\":\"" + fIdx + "\",\"albums\":" + total + ",\"terms\":" + terms.size() + ",\"blocks\":" + blocks
                    + ",\"termsBytes\":" + tOff + ",\"dictBytes\":" + dOff + "}\n";
            try (FileOutputStream f = new FileOutputStream(new File(out, "nube.json"))) { f.write(json.getBytes(StandardCharsets.UTF_8)); }
            System.out.println(json.trim() + " · " + secs(t0));
        }
    }

    static long flushBlock(Deflater d, OutputStream db, ByteArrayOutputStream block, ByteArrayOutputStream idx, String first, long off) throws IOException {
        byte[] z = deflate(d, block.toByteArray());
        db.write(z);
        block.reset();
        str(idx, first); varlong(idx, off); varint(idx, z.length);
        return z.length;
    }

    static byte[] deflate(Deflater d, byte[] in) {
        d.reset();
        d.setInput(in);
        d.finish();
        ByteArrayOutputStream o = new ByteArrayOutputStream(in.length / 2 + 64);
        byte[] buf = new byte[65536];
        while (!d.finished()) { int n = d.deflate(buf); o.write(buf, 0, n); }
        return o.toByteArray();
    }

    static void writeU32(OutputStream o, int v) throws IOException { o.write(v >>> 24); o.write((v >>> 16) & 0xFF); o.write((v >>> 8) & 0xFF); o.write(v & 0xFF); }
    static void varint(OutputStream o, int v) throws IOException { varlong(o, v & 0xFFFFFFFFL); }
    static void varlong(OutputStream o, long v) throws IOException { while ((v & ~0x7FL) != 0) { o.write((int) ((v & 0x7F) | 0x80)); v >>>= 7; } o.write((int) v); }
    static void str(OutputStream o, String s) throws IOException { byte[] b = s.getBytes(StandardCharsets.UTF_8); varint(o, b.length); o.write(b); }
    static String secs(long t0) { return (System.currentTimeMillis() - t0) / 1000 + " s"; }
}
