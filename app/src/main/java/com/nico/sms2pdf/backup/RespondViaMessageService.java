package com.nico.sms2pdf.backup;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/**
 * Service requis par Android pour détenir le rôle d'application SMS par défaut
 * (réponse rapide depuis une notification d'appel).
 *
 * SMS → PDF ne propose pas cette fonction : le service ne fait rien et
 * s'arrête aussitôt. Le rôle n'est conservé que le temps d'une restauration.
 */
public final class RespondViaMessageService extends Service {

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        stopSelf(startId);
        return START_NOT_STICKY;
    }
}
