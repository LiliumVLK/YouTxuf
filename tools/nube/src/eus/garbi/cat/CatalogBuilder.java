package eus.garbi.cat;

import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Convierte la copia oficial de MusicBrainz (mbdump.tar.bz2, tablas de PostgreSQL en texto) en una base SQLite pequeña
 *  para la app: un índice de todos los discos (título, artista, año, tipo) y, si se pide, las canciones de una edición
 *  de cada disco (la oficial más antigua). Lee el archivo de principio a fin una sola vez, sin guardarlo: las tablas
 *  vienen en orden alfabético, así que cuando llega «track» (casi al final) ya se sabe qué ediciones interesan.
 *  No depende de Android: la base se escribe a través de {@link Db}. */
public final class CatalogBuilder {

    public interface Db {
        void exec(String sql) throws Exception;
        St prepare(String sql) throws Exception;
        void begin() throws Exception;
        void commit() throws Exception;
    }
    public interface St {
        void l(int i, long v) throws Exception;
        void s(int i, String v) throws Exception;
        void b(int i, byte[] v) throws Exception;
        void nul(int i) throws Exception;
        void run() throws Exception;
        void close() throws Exception;
    }
    public interface Progress {
        /** Tabla que se está leyendo y filas útiles guardadas hasta ahora. */
        void at(String table, long rows);
        boolean cancelled();
    }
    public static final class Cancelled extends Exception { }

    private static final int BATCH = 100_000;
    private static final int NO_DATE = (1 << 21) - 1, UNOFFICIAL = 1 << 30;

    private CatalogBuilder() { }

    /** @param stagingPath archivo para una base auxiliar que se usa solo durante la conversión (lo borra quien llama) */
    public static void build(InputStream bz2, Db db, String stagingPath, boolean withTracks, Progress p) throws Exception { build(bz2, db, stagingPath, withTracks, true, p); }

    /** @param indexes false: solo las tablas, sin índices ni buscador (para empaquetarla; los crea luego {@link #finish}) */
    public static void build(InputStream bz2, Db db, String stagingPath, boolean withTracks, boolean indexes, Progress p) throws Exception {
        db.exec("CREATE TABLE album(id INTEGER PRIMARY KEY, gid BLOB, title TEXT, artist TEXT, ac INTEGER, type INTEGER, sec INTEGER DEFAULT 0, year INTEGER DEFAULT 0, n INTEGER DEFAULT 0)");
        if (withTracks) db.exec("CREATE TABLE track(rg INTEGER, disc INTEGER, pos INTEGER, name TEXT, secs INTEGER, artist TEXT)");
        db.exec("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT)");
        db.exec("ATTACH DATABASE '" + stagingPath.replace("'", "''") + "' AS st");
        db.exec("CREATE TABLE st.ac(id INTEGER PRIMARY KEY, name TEXT)");

        Tar tar = new Tar(new BZip2CompressorInputStream(bz2, true));
        IntArr medRel = new IntArr(), relRg = new IntArr(), relKey = new IntArr(), rgAc = new IntArr();
        IntArr rgCount = new IntArr(), rgYear = new IntArr();      // cuántas ediciones tiene cada disco y el año de la primera
        java.util.BitSet inserted = null;
        byte[] medPos = new byte[0];
        String stamp = "";
        boolean done = false;
        long albums = 0, tracks = 0;
        String name;
        while (!done && (name = tar.next()) != null) {
            if (p.cancelled()) throw new Cancelled();
            Rows r = new Rows(tar);
            switch (name) {
                case "TIMESTAMP": {
                    byte[] b = new byte[64];
                    int n = tar.read(b, 0, 64);
                    stamp = n > 0 ? new String(b, 0, n, StandardCharsets.UTF_8).trim() : "";
                    break;
                }
                case "mbdump/artist_credit": {          // id, name, …
                    St in = db.prepare("INSERT INTO st.ac(id,name) VALUES(?,?)");
                    db.begin();
                    long k = 0;
                    while (r.next()) {
                        in.l(1, r.num(0)); in.s(2, r.str(1)); in.run();
                        if (++k % BATCH == 0) { db.commit(); db.begin(); p.at(name, albums); if (p.cancelled()) throw new Cancelled(); }
                    }
                    db.commit();
                    in.close();
                    break;
                }
                case "mbdump/medium": {                  // id, release, position, …
                    if (!withTracks) break;
                    long k = 0;
                    while (r.next()) {
                        int id = (int) r.num(0);
                        medRel.set(id, (int) r.num(1));
                        if (id >= medPos.length) medPos = java.util.Arrays.copyOf(medPos, Math.max(id + 1, medPos.length + (medPos.length >> 1) + 1024));
                        medPos[id] = (byte) Math.min(127, Math.max(1, r.num(2)));
                        if (++k % 500_000 == 0) { p.at(name, albums); if (p.cancelled()) throw new Cancelled(); }
                    }
                    break;
                }
                case "mbdump/release": {                 // id, gid, name, artist_credit, release_group, status, …
                    long k = 0;
                    while (r.next()) {
                        int id = (int) r.num(0), rg = (int) r.num(4);
                        relRg.set(id, rg);
                        rgCount.set(rg, rgCount.get(rg) + 1);
                        if (withTracks) relKey.set(id, (r.num(5) == 1 ? 0 : UNOFFICIAL) | NO_DATE);
                        if (++k % 500_000 == 0) { p.at(name, albums); if (p.cancelled()) throw new Cancelled(); }
                    }
                    break;
                }
                case "mbdump/release_country":           // release, country, año, mes, día
                case "mbdump/release_unknown_country": { // release, año, mes, día
                    boolean late = name.endsWith("unknown_country");      // esta tabla llega después de los discos: se corrige el año de los que cambien
                    int c = late ? 1 : 2;
                    java.util.BitSet changed = late && inserted != null ? new java.util.BitSet() : null;
                    while (r.next()) {
                        long y = r.num(c);
                        if (y <= 0 || y > 9999) continue;
                        int id = (int) r.num(0);
                        int rg = relRg.get(id);
                        if (rg > 0) {
                            int oy = rgYear.get(rg);
                            if (oy == 0 || y < oy) { rgYear.set(rg, (int) y); if (changed != null) changed.set(rg); }
                        }
                        if (withTracks) {
                            int date = (int) Math.min(NO_DATE - 1, y * 372 + Math.max(0, r.num(c + 1)) * 31 + Math.max(0, r.num(c + 2)));
                            int old = relKey.get(id);
                            if (old != 0 && date < (old & NO_DATE)) relKey.set(id, (old & UNOFFICIAL) | date);
                        }
                    }
                    if (changed != null) {
                        St up = db.prepare("UPDATE album SET year=? WHERE id=?");
                        db.begin();
                        for (int rg = changed.nextSetBit(0); rg >= 0; rg = changed.nextSetBit(rg + 1)) { up.l(1, rgYear.get(rg)); up.l(2, rg); up.run(); }
                        db.commit();
                        up.close();
                    }
                    if (late && !withTracks) done = true;
                    break;
                }
                case "mbdump/release_group": {           // id, gid, name, artist_credit, type, …
                    St in = db.prepare("INSERT INTO album(id,gid,title,artist,ac,type,n,year) VALUES(?,?,?,(SELECT name FROM st.ac WHERE id=?),?,?,?,?)");
                    inserted = new java.util.BitSet();
                    db.begin();
                    while (r.next()) {
                        int id = (int) r.num(0), ac = (int) r.num(3);
                        in.l(1, id); in.b(2, uuid(r.str(1))); in.s(3, r.str(2)); in.l(4, ac); in.l(5, ac); in.l(6, Math.max(0, r.num(4))); in.l(7, rgCount.get(id)); in.l(8, rgYear.get(id)); in.run();
                        inserted.set(id);
                        if (withTracks) rgAc.set(id, ac);
                        if (++albums % BATCH == 0) { db.commit(); db.begin(); p.at(name, albums); if (p.cancelled()) throw new Cancelled(); }
                    }
                    db.commit();
                    in.close();
                    break;
                }
                case "mbdump/release_group_secondary_type_join": {   // release_group, secondary_type, …
                    St up = db.prepare("UPDATE album SET sec = sec | ? WHERE id=?");
                    db.begin();
                    long k = 0;
                    while (r.next()) {
                        long t = r.num(1);
                        if (t < 1 || t > 30) continue;
                        up.l(1, 1L << t); up.l(2, r.num(0)); up.run();
                        if (++k % BATCH == 0) { db.commit(); db.begin(); }
                    }
                    db.commit();
                    up.close();
                    break;
                }
                case "mbdump/track": {                   // id, gid, recording, medium, position, number, name, artist_credit, length, …
                    if (!withTracks) { done = true; break; }
                    /* para cada disco, la edición oficial con la fecha más antigua (a igualdad, la que se dio de alta antes) */
                    rgCount = null; rgYear = null;      // ya no hacen falta: se libera memoria antes de lo que viene
                    int maxRel = relRg.size();
                    IntArr bestRel = new IntArr(), bestKey = new IntArr();
                    for (int id = 1; id < maxRel; id++) {
                        int rg = relRg.get(id);
                        if (rg <= 0) continue;
                        int key = relKey.get(id) + 1;      // +1: el 0 queda para «todavía ninguna»
                        int bk = bestKey.get(rg);
                        if (bk == 0 || key < bk) { bestKey.set(rg, key); bestRel.set(rg, id); }
                    }
                    bestKey = null; relKey = null;
                    int maxMed = medRel.size();
                    for (int m = 1; m < maxMed; m++) {      // medRel pasa a decir de qué disco es cada soporte elegido (0 = no interesa)
                        int rel = medRel.get(m);
                        if (rel <= 0) continue;
                        int rg = relRg.get(rel);
                        medRel.set(m, rg > 0 && bestRel.get(rg) == rel ? rg : 0);
                    }
                    relRg = null; bestRel = null;
                    St in = db.prepare("INSERT INTO track(rg,disc,pos,name,secs,artist) VALUES(?,?,?,?,?,(SELECT name FROM st.ac WHERE id=?))");
                    db.begin();
                    while (r.next()) {
                        int med = (int) r.num(3);
                        int rg = medRel.get(med);
                        if (rg == 0) continue;
                        long len = r.num(8);
                        int ac = (int) r.num(7);
                        in.l(1, rg); in.l(2, medPos[med]); in.l(3, Math.max(0, r.num(4))); in.s(4, r.str(6));
                        in.l(5, len > 0 ? Math.round(len / 1000.0) : 0);
                        if (ac == rgAc.get(rg)) in.nul(6); else in.l(6, ac);
                        in.run();
                        if (++tracks % BATCH == 0) { db.commit(); db.begin(); p.at(name, tracks); if (p.cancelled()) throw new Cancelled(); }
                    }
                    db.commit();
                    in.close();
                    done = true;
                    break;
                }
                default:
                    break;
            }
        }
        if (albums == 0 || (withTracks && tracks == 0)) throw new IOException("la copia de MusicBrainz no tiene el formato esperado");
        if (p.cancelled()) throw new Cancelled();
        db.exec("DETACH DATABASE st");
        St m = db.prepare("INSERT INTO meta(k,v) VALUES(?,?)");
        db.begin();
        m.s(1, "stamp"); m.s(2, stamp); m.run();
        m.s(1, "tracks"); m.s(2, withTracks ? "1" : "0"); m.run();
        m.s(1, "albums"); m.s(2, String.valueOf(albums)); m.run();
        m.s(1, "ntracks"); m.s(2, String.valueOf(tracks)); m.run();
        db.commit();
        m.close();
        if (indexes) finish(db, withTracks, p);
    }

    /** Lo último: los índices y el buscador de texto, y la marca de que el catálogo está completo. */
    public static void finish(Db db, boolean withTracks, Progress p) throws Exception {
        p.at("index", 0);
        db.exec("CREATE INDEX album_gid ON album(gid)");
        if (withTracks) db.exec("CREATE INDEX track_rg ON track(rg)");
        if (p.cancelled()) throw new Cancelled();
        try { db.exec("CREATE VIRTUAL TABLE album_fts USING fts4(content=\"album\", title, artist, tokenize=unicode61)"); }
        catch (Exception e) { db.exec("CREATE VIRTUAL TABLE album_fts USING fts4(content=\"album\", title, artist)"); }      // por si el móvil no trae ese separador de palabras
        db.exec("INSERT INTO album_fts(album_fts) VALUES('rebuild')");
        db.exec("INSERT INTO album_fts(album_fts) VALUES('optimize')");
        try { db.exec("CREATE VIRTUAL TABLE album_terms USING fts4aux(album_fts)"); } catch (Exception ignored) { }      // la lista de palabras, para corregir erratas
        addTop(db);
        St m = db.prepare("INSERT OR REPLACE INTO meta(k,v) VALUES(?,?)");
        db.begin();
        m.s(1, "ok"); m.s(2, "1"); m.run();
        db.commit();
        m.close();
    }

    /** Un índice aparte, pequeño, con solo los discos conocidos (los que tienen cinco ediciones o más) y preparado para
     *  buscar por comienzo de palabra: es el que se consulta mientras se teclea, y responde al momento aunque se hayan
     *  escrito una o dos letras. También sirve para catálogos creados con versiones anteriores de la app. */
    public static void addTop(Db db) throws Exception {
        try { db.exec("CREATE VIRTUAL TABLE IF NOT EXISTS album_terms USING fts4aux(album_fts)"); } catch (Exception ignored) { }
        db.exec("DROP TABLE IF EXISTS top_fts");
        db.exec("DROP TABLE IF EXISTS top");
        db.exec("CREATE TABLE top(id INTEGER PRIMARY KEY, gid BLOB, title TEXT, artist TEXT, type INTEGER, sec INTEGER, year INTEGER, n INTEGER)");
        db.exec("INSERT INTO top SELECT id,gid,title,artist,type,sec,year,n FROM album WHERE n>=5");
        try { db.exec("CREATE VIRTUAL TABLE top_fts USING fts4(content=\"top\", title, artist, tokenize=unicode61, prefix=\"1,2,3\")"); }
        catch (Exception e) { db.exec("CREATE VIRTUAL TABLE top_fts USING fts4(content=\"top\", title, artist, prefix=\"1,2,3\")"); }
        db.exec("INSERT INTO top_fts(top_fts) VALUES('rebuild')");
        St m = db.prepare("INSERT OR REPLACE INTO meta(k,v) VALUES(?,?)");
        db.begin();
        m.s(1, "top"); m.s(2, "1"); m.run();
        db.commit();
        m.close();
    }

    /** «f5093c06-23e3-404f-aeaa-40f72885ee3a» → 16 bytes. */
    public static byte[] uuid(String s) {
        byte[] out = new byte[16];
        if (s == null) return out;
        int k = 0, hi = -1;
        for (int i = 0; i < s.length() && k < 16; i++) {
            int d = Character.digit(s.charAt(i), 16);
            if (d < 0) continue;
            if (hi < 0) hi = d; else { out[k++] = (byte) ((hi << 4) | d); hi = -1; }
        }
        return out;
    }

    public static String uuid(byte[] b) {
        if (b == null || b.length != 16) return "";
        StringBuilder sb = new StringBuilder(36);
        for (int i = 0; i < 16; i++) {
            if (i == 4 || i == 6 || i == 8 || i == 10) sb.append('-');
            sb.append(Character.forDigit((b[i] >> 4) & 15, 16)).append(Character.forDigit(b[i] & 15, 16));
        }
        return sb.toString();
    }

    /** Lista de enteros indexada por id, que crece sola. */
    static final class IntArr {
        private int[] a = new int[1 << 16];
        private int n;
        void set(int i, int v) {
            if (i < 0) return;
            if (i >= a.length) a = java.util.Arrays.copyOf(a, Math.max(i + 1, a.length + (a.length >> 2)));
            a[i] = v;
            if (i >= n) n = i + 1;
        }
        int get(int i) { return i < 0 || i >= n ? 0 : a[i]; }
        int size() { return n; }
    }

    /** Lector mínimo de tar: va dando el nombre de cada archivo y deja leer su contenido. */
    static final class Tar extends InputStream {
        private final InputStream in;
        private long left, pad;
        private final byte[] head = new byte[512], skip = new byte[1 << 16];
        Tar(InputStream in) { this.in = in; }

        /** Pasa al archivo siguiente (saltando lo que quedara del actual); null al acabar. */
        String next() throws IOException {
            while (true) {
                long s = left + pad;
                while (s > 0) { int n = in.read(skip, 0, (int) Math.min(skip.length, s)); if (n < 0) throw new EOFException(); s -= n; }
                left = pad = 0;
                int got = 0;
                while (got < 512) { int n = in.read(head, got, 512 - got); if (n < 0) { if (got == 0) return null; throw new EOFException(); } got += n; }
                boolean zero = true;
                for (int i = 0; i < 512 && zero; i++) zero = head[i] == 0;
                if (zero) return null;
                int e = 0;
                while (e < 100 && head[e] != 0) e++;
                String name = new String(head, 0, e, StandardCharsets.UTF_8);
                long size = 0;
                for (int i = 124; i < 136; i++) { int c = head[i]; if (c >= '0' && c <= '7') size = size * 8 + (c - '0'); }
                left = size;
                pad = (512 - size % 512) % 512;
                byte type = head[156];
                if (type == '0' || type == 0) return name;      // lo demás (carpetas, nombres largos…) se salta
            }
        }
        @Override public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) < 0 ? -1 : b[0] & 255; }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            if (left <= 0) return -1;
            int n = in.read(b, off, (int) Math.min(len, left));
            if (n < 0) throw new EOFException();
            left -= n;
            return n;
        }
    }

    /** Filas de una tabla en el formato de texto de PostgreSQL: campos separados por tabulador, «\N» = vacío. */
    static final class Rows {
        private final InputStream in;
        private final byte[] buf = new byte[1 << 18];
        private int pos, lim;
        private byte[] line = new byte[4096];
        private int len;
        private final int[] st = new int[64], en = new int[64];
        private int nf;
        Rows(InputStream in) { this.in = in; }

        boolean next() throws IOException {
            len = 0;
            boolean any = false;
            while (true) {
                if (pos >= lim) { lim = in.read(buf, 0, buf.length); pos = 0; if (lim <= 0) { lim = 0; if (!any) return false; break; } }
                int s = pos;
                while (pos < lim && buf[pos] != '\n') pos++;
                int n = pos - s;
                if (len + n > line.length) line = java.util.Arrays.copyOf(line, Math.max(len + n, line.length * 2));
                System.arraycopy(buf, s, line, len, n);
                len += n;
                any = true;
                if (pos < lim) { pos++; break; }
            }
            nf = 0;
            int s = 0;
            for (int i = 0; i <= len; i++) {
                if (i == len || line[i] == '\t') { if (nf < st.length) { st[nf] = s; en[nf] = i; nf++; } s = i + 1; }
            }
            return true;
        }

        boolean isNull(int c) { return c >= nf || (en[c] - st[c] == 2 && line[st[c]] == '\\' && line[st[c] + 1] == 'N'); }

        /** Número del campo (-1 si está vacío o no es un número). */
        long num(int c) {
            if (isNull(c)) return -1;
            long v = 0;
            int i = st[c], e = en[c];
            if (i >= e) return -1;
            boolean neg = line[i] == '-';
            if (neg) i++;
            for (; i < e; i++) { int d = line[i] - '0'; if (d < 0 || d > 9) return -1; v = v * 10 + d; }
            return neg ? -v : v;
        }

        String str(int c) {
            if (isNull(c)) return "";
            int s = st[c], e = en[c];
            boolean esc = false;
            for (int i = s; i < e && !esc; i++) esc = line[i] == '\\';
            if (!esc) return new String(line, s, e - s, StandardCharsets.UTF_8);
            byte[] o = new byte[e - s];
            int k = 0;
            for (int i = s; i < e; i++) {
                byte b = line[i];
                if (b == '\\' && i + 1 < e) {
                    byte x = line[++i];
                    o[k++] = x == 'n' ? (byte) '\n' : x == 't' ? (byte) '\t' : x == 'r' ? (byte) '\r' : x;
                } else o[k++] = b;
            }
            return new String(o, 0, k, StandardCharsets.UTF_8);
        }
    }
}
