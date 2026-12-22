import eus.garbi.cat.CatalogBuilder;
import java.io.*;
import java.sql.*;
public class Indice {
    public static void main(String[] a) throws Exception {
        final boolean tracks = a[2].equals("1");
        new File(a[1]).delete(); new File(a[1] + ".st").delete();
        final Connection c = DriverManager.getConnection("jdbc:sqlite:" + a[1]);
        try (Statement s = c.createStatement()) { s.execute("PRAGMA journal_mode=OFF"); s.execute("PRAGMA synchronous=OFF"); s.execute("PRAGMA cache_size=-65536"); }
        CatalogBuilder.Db db = new CatalogBuilder.Db() {
            public void exec(String sql) throws Exception { try (Statement s = c.createStatement()) { s.execute(sql); } }
            public void begin() throws Exception { c.setAutoCommit(false); }
            public void commit() throws Exception { c.commit(); c.setAutoCommit(true); }
            public CatalogBuilder.St prepare(String sql) throws Exception {
                final PreparedStatement p = c.prepareStatement(sql);
                return new CatalogBuilder.St() {
                    public void l(int i, long v) throws Exception { p.setLong(i, v); }
                    public void s(int i, String v) throws Exception { p.setString(i, v); }
                    public void b(int i, byte[] v) throws Exception { p.setBytes(i, v); }
                    public void nul(int i) throws Exception { p.setNull(i, Types.INTEGER); }
                    public void run() throws Exception { p.executeUpdate(); }
                    public void close() throws Exception { p.close(); }
                };
            }
        };
        final long t0 = System.currentTimeMillis();
        final long[] last = {0};
        final long[] cnt = {0}; final String[] lt = {""};
        InputStream in = new FilterInputStream(new BufferedInputStream(new FileInputStream(a[0]), 1 << 20)) { public int read(byte[] b, int o, int l) throws IOException { int n = super.read(b, o, l); if (n > 0) cnt[0] += n; return n; } public int read() throws IOException { int n = super.read(); if (n >= 0) cnt[0]++; return n; } };
        CatalogBuilder.build(in, db, a[1] + ".st", tracks, a.length < 4, new CatalogBuilder.Progress() {
            public void at(String t, long rows) { if (!t.equals(lt[0])) { lt[0] = t; System.out.println("TABLA " + t + " en byte " + cnt[0] + " a los " + (System.currentTimeMillis() - t0) / 1000 + "s"); } long now = System.currentTimeMillis(); if (now - last[0] > 30000) { last[0] = now; System.out.println((now - t0) / 1000 + "s " + t + " " + rows + " heap " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576 + "M"); } }
            public boolean cancelled() { return false; }
        });
        c.close();
        System.out.println("leidos " + cnt[0]); System.out.println("HECHO en " + (System.currentTimeMillis() - t0) / 1000 + "s, " + new File(a[1]).length() / 1048576 + " MB");
    }
}
