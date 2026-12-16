package eus.garbi;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;

/** Abrir enlaces que no son de YouTube en el navegador del móvil, nombrándolo expresamente. */
final class LinkRouter {

    /** Abre el enlace en el navegador de verdad, nombrándolo expresamente (si no, volvería aquí: un bucle). */
    static boolean forward(Context c, Uri u, Bundle extras) {
        for (String pkg : browsers(c)) {
            try {
                Intent f = new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (extras != null) f.putExtras(extras);       // p. ej. los datos de «pestaña personalizada» que mandó la otra app
                c.startActivity(f);
                return true;
            } catch (Exception ignored) { }
        }
        return false;
    }

    private static boolean usable(Context c, String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.equals(c.getPackageName())) return false;
        try { ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0); return ai.enabled; } catch (Exception e) { return false; }
    }

    /** ¿Es un navegador de verdad? (abre cualquier dirección web, no solo las de un sitio) */
    private static boolean isBrowser(ResolveInfo r) {
        if (r.filter == null) return true;       // el enlace de prueba (example.com) no es de ninguna app: quien lo abre es un navegador
        return r.filter.countDataAuthorities() == 0 && (r.filter.hasDataScheme("http") || r.filter.hasDataScheme("https"));
    }

    /** Navegadores a los que pasar los enlaces, por orden: el que tenía el usuario, Chrome y cualquier otro. */
    static List<String> browsers(Context c) {
        List<String> out = new ArrayList<>();
        String saved = App.prefs == null ? null : App.prefs.getString("realBrowser", null);
        if (usable(c, saved)) out.add(saved);
        if (usable(c, MainActivity.CHROME) && !out.contains(MainActivity.CHROME)) out.add(MainActivity.CHROME);
        try {
            Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/")).addCategory(Intent.CATEGORY_BROWSABLE);
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(probe, PackageManager.MATCH_ALL | PackageManager.GET_RESOLVED_FILTER)) {
                if (r.activityInfo == null || !isBrowser(r)) continue;
                String p = r.activityInfo.packageName;
                if (usable(c, p) && !out.contains(p)) out.add(p);
            }
        } catch (Exception ignored) { }
        return out;
    }
}
