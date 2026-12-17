package eus.garbi;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * Reinicio de la app. Vive en un proceso aparte (":restart"): cierra el proceso principal y vuelve a abrir la app.
 * Si el reinicio lo hace el propio proceso principal (abrirse y cerrarse a la vez), Android cancela la apertura en
 * algunos móviles y la app se queda cerrada.
 */
public class RestartActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int pid = getIntent().getIntExtra("pid", 0);
        if (pid > 0 && pid != android.os.Process.myPid()) { try { android.os.Process.killProcess(pid); } catch (Exception ignored) { } }
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                Intent li = getPackageManager().getLaunchIntentForPackage(getPackageName());
                if (li != null) { li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK); startActivity(li); }
            } catch (Exception ignored) { }
            finish();
            overridePendingTransition(0, 0);
            new Handler(Looper.getMainLooper()).postDelayed(() -> Runtime.getRuntime().exit(0), 400);
        }, 250);
    }
}
