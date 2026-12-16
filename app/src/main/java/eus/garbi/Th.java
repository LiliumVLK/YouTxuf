package eus.garbi;

/** Tema de la app: oscuro (el de siempre) o claro. Los colores están escritos para el oscuro; con el claro,
 *  {@link #c(int)} da el equivalente: los grises se invierten (fondo casi negro → gris muy claro, tarjetas → blanco,
 *  texto claro → texto oscuro) y los colores de verdad (rojo, azul…) se quedan como están. */
final class Th {
    static boolean light;

    private Th() { }

    static void init() { light = "light".equals(App.prefs.getString("theme", "dark")); }

    /** Color para el tema en uso. */
    static int c(int col) { return light ? map(col) : col; }

    static int map(int col) {
        int a = col >>> 24, r = (col >> 16) & 255, g = (col >> 8) & 255, b = col & 255;
        if (a == 0) return col;
        int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
        if (mx - mn > 12) {
            if ((col & 0xFFFFFF) == 0x3EA6FF) return (a << 24) | 0x065FD4;      // el azul de los enlaces, más oscuro sobre blanco
            return col;
        }
        int v = (r + g + b) / 3, o;
        if (a < 0xE0) {
            if (v < 0x40) return col;                       // velos y sombras negras: se quedan
            o = 255 - v;                                   // brillos blancos translúcidos → oscuros translúcidos
        }
        else if (v <= 0x12) o = 0xF2;                       // fondo
        else if (v <= 0x22) o = 0xFF;                       // tarjetas, hojas
        else if (v < 0x50) o = 255 - Math.round(v * 0.62f); // fichas, cajas
        else if (v < 0xB0) o = 255 - v;                     // textos secundarios
        else o = Math.max(0x0F, 255 - v);                   // texto principal
        return (a << 24) | (o << 16) | (o << 8) | o;
    }

    /** El mismo cálculo para un color CSS «#rrggbb» (para avisar a las páginas). */
    static String hex(int col) { return String.format("#%06x", c(col) & 0xFFFFFF); }
}
