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
        int[] idOf = new int[total];
        byte[][] rec = new byte[total][];
        String[][] text = new String[total][];
        int i = 0;
        try (ResultSet r = c.createStatement().executeQuery("SELECT gid,title,artist,type,sec,year,n,id FROM album ORDER BY n DESC, id")) {
            while (r.next()) {
                idOf[i] = r.getInt(8);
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
        boolean withTracks = false;
        try (ResultSet r = c.createStatement().executeQuery("SELECT v FROM meta WHERE k='tracks'")) { if (r.next()) withTracks = "1".equals(r.getString(1)); }
        String tracksJson = "";
        if (withTracks) tracksJson = tracks(c, out, tag, rec, idOf, t0);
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
                    + ",\"termsBytes\":" + tOff + ",\"dictBytes\":" + dOff + tracksJson + "}\n";
            try (FileOutputStream f = new FileOutputStream(new File(out, "nube.json"))) { f.write(json.getBytes(StandardCharsets.UTF_8)); }
            System.out.println(json.trim() + " · " + secs(t0));
        }
    }

    /**
     * Las canciones de cada disco (de su edición oficial más antigua), por gid:
     *  nube-tracks-X.bin  trozos comprimidos de 64 discos, ordenados por gid; cada disco: su ficha (como en terms) y sus canciones
     *                     (nº, y por canción: disco, posición, segundos, título, artista o "" si es el del disco)
     *  nube-tracks-X.dir  por trozo: primer gid, dónde y cuánto; en bloques comprimidos de 256 trozos
     *  nube-tracks-X.idx  (pequeño, se guarda en el móvil) por bloque del .dir: primer gid, dónde y cuánto
     */
    static String tracks(Connection c, File out, String tag, byte[][] rec, int[] idOf, long t0) throws Exception {
        int maxId = 0;
        for (int id : idOf) maxId = Math.max(maxId, id);
        int[] rankOfId = new int[maxId + 1];
        Arrays.fill(rankOfId, -1);
        for (int k = 0; k < idOf.length; k++) rankOfId[idOf[k]] = k;
        byte[][] trk = new byte[rec.length][];
        int[] nTr = new int[rec.length];
        // las canciones de cada disco, en el orden en que vienen (luego se ordenan por disco y posición)
        int cur = -1;
        ArrayList<Object[]> list = new ArrayList<>();
        long rows = 0;
        try (Statement st = c.createStatement()) {
            st.setFetchSize(10000);
            try (ResultSet r = st.executeQuery("SELECT rg,disc,pos,name,secs,artist FROM track ORDER BY rg")) {
                while (true) {
                    boolean more = r.next();
                    int rg = more ? r.getInt(1) : -2;
                    if (rg != cur && cur >= 0 && !list.isEmpty()) {
                        int rank = cur < rankOfId.length ? rankOfId[cur] : -1;
                        if (rank >= 0) { trk[rank] = encodeTracks(list, rec[rank]); nTr[rank] = list.size(); }
                        list.clear();
                    }
                    if (!more) break;
                    cur = rg;
                    list.add(new Object[]{r.getInt(2), r.getInt(3), r.getString(4), r.getInt(5), r.getString(6)});
                    if (++rows % 5000000 == 0) System.out.println("  canciones " + rows + " · " + secs(t0));
                }
            }
        }
        System.out.println("canciones: " + rows + " · " + secs(t0));
        // los discos con canciones, ordenados por gid
        Integer[] ord;
        {
            ArrayList<Integer> l = new ArrayList<>();
            for (int k = 0; k < rec.length; k++) if (trk[k] != null) l.add(k);
            ord = l.toArray(new Integer[0]);
        }
        Arrays.sort(ord, (x, y) -> cmpGid(rec[x], rec[y]));
        String fBin = "nube-tracks-" + tag + ".bin", fDir = "nube-tracks-" + tag + ".dir", fIdx = "nube-tracks-" + tag + ".idx";
        Deflater d = new Deflater(6);
        long off = 0, dirOff = 0;
        int chunks = 0, pieces = 0, inPiece = 0;
        ByteArrayOutputStream piece = new ByteArrayOutputStream(), top = new ByteArrayOutputStream(), raw = new ByteArrayOutputStream(1 << 16);
        byte[] pieceFirst = null;
        try (BufferedOutputStream bo = new BufferedOutputStream(new FileOutputStream(new File(out, fBin)), 1 << 20);
             BufferedOutputStream dout = new BufferedOutputStream(new FileOutputStream(new File(out, fDir)), 1 << 20)) {
            for (int s = 0; s < ord.length; s += 64) {
                raw.reset();
                int e = Math.min(ord.length, s + 64);
                for (int k = s; k < e; k++) { raw.write(rec[ord[k]]); raw.write(trk[ord[k]]); }
                byte[] z = deflate(d, raw.toByteArray());
                bo.write(z);
                byte[] first = Arrays.copyOf(rec[ord[s]], 16);
                if (inPiece == 0) pieceFirst = first;
                piece.write(first); varlong(piece, off); varint(piece, z.length);
                off += z.length;
                chunks++;
                if (++inPiece == 256) { dirOff += flushPiece(d, dout, piece, top, pieceFirst, dirOff); inPiece = 0; pieces++; }
            }
            if (inPiece > 0) { dirOff += flushPiece(d, dout, piece, top, pieceFirst, dirOff); pieces++; }
        }
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        varint(head, pieces);
        head.write(top.toByteArray());
        try (FileOutputStream f = new FileOutputStream(new File(out, fIdx))) { f.write(deflate(d, head.toByteArray())); }
        for (int k = 0; k < trk.length; k++) trk[k] = null;
        System.out.println("canciones escritas: " + ord.length + " discos, " + chunks + " trozos, " + off + " bytes · " + secs(t0));
        return ",\"tracks_file\":\"" + fBin + "\",\"tracks_dir\":\"" + fDir + "\",\"tracks_idx\":\"" + fIdx + "\",\"tracksAlbums\":" + ord.length + ",\"tracksBytes\":" + off;
    }

    static byte[] encodeTracks(ArrayList<Object[]> l, byte[] rec) throws IOException {
        l.sort((a, b) -> { int x = Integer.compare((Integer) a[0], (Integer) b[0]); return x != 0 ? x : Integer.compare((Integer) a[1], (Integer) b[1]); });
        String albumArtist = recArtist(rec);
        ByteArrayOutputStream b = new ByteArrayOutputStream(l.size() * 30);
        varint(b, l.size());
        for (Object[] t : l) {
            varint(b, (Integer) t[0]); varint(b, (Integer) t[1]); varint(b, Math.max(0, (Integer) t[3]));
            str(b, t[2] == null ? "" : (String) t[2]);
            String a = t[4] == null ? "" : (String) t[4];
            str(b, a.equals(albumArtist) ? "" : a);
        }
        return b.toByteArray();
    }

    /** El artista de una ficha (lo último que lleva). */
    static String recArtist(byte[] r) {
        int p = 17;
        p = skipVar(r, p); p += 2; p = skipVar(r, p);
        int[] q = {p};
        readStr(r, q);
        return readStr(r, q);
    }
    static int skipVar(byte[] r, int p) { while ((r[p] & 0x80) != 0) p++; return p + 1; }
    static String readStr(byte[] r, int[] q) {
        long v = 0; int s = 0; int p = q[0];
        while (true) { int x = r[p++] & 0xFF; v |= (long) (x & 0x7F) << s; if ((x & 0x80) == 0) break; s += 7; }
        String out = new String(r, p, (int) v, StandardCharsets.UTF_8);
        q[0] = p + (int) v;
        return out;
    }
    static int cmpGid(byte[] a, byte[] b) { for (int k = 0; k < 16; k++) { int x = (a[k] & 0xFF) - (b[k] & 0xFF); if (x != 0) return x; } return 0; }

    static long flushPiece(Deflater d, OutputStream o, ByteArrayOutputStream piece, ByteArrayOutputStream top, byte[] first, long off) throws IOException {
        byte[] z = deflate(d, piece.toByteArray());
        o.write(z);
        piece.reset();
        top.write(first); varlong(top, off); varint(top, z.length);
        return z.length;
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
