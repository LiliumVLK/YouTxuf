package eus.garbi;

import android.content.Context;

import com.google.android.gms.cast.CastMediaControlIntent;
import com.google.android.gms.cast.framework.CastOptions;
import com.google.android.gms.cast.framework.OptionsProvider;
import com.google.android.gms.cast.framework.SessionProvider;
import com.google.android.gms.cast.framework.media.CastMediaOptions;
import com.google.android.gms.cast.framework.media.NotificationOptions;

import java.util.List;

/** Configuración de Chromecast: receptor multimedia por defecto de Google (reproduce nuestros flujos sin anuncios). */
public class CastOptionsProvider implements OptionsProvider {
    @Override
    public CastOptions getCastOptions(Context c) {
        NotificationOptions no = new NotificationOptions.Builder()
                .setTargetActivityClassName(MainActivity.class.getName())
                .build();
        CastMediaOptions mo = new CastMediaOptions.Builder()
                .setNotificationOptions(no)
                .setExpandedControllerActivityClassName(null)
                .build();
        return new CastOptions.Builder()
                .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
                .setStopReceiverApplicationWhenEndingSession(true)
                .setCastMediaOptions(mo)
                .build();
    }

    @Override
    public List<SessionProvider> getAdditionalSessionProviders(Context c) { return null; }
}
