package com.nico.sms2pdf.backup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.widget.Toast;

import com.nico.sms2pdf.R;

/**
 * Reçoit les MMS pendant que SMS → PDF détient le rôle d'application SMS par
 * défaut.
 *
 * Android ne fournit pas d'API publique pour réécrire un MMS reçu (PDU binaire,
 * parties, table d'adresses) : le message ne peut pas être conservé. Le
 * récepteur existe pour que le rôle puisse être accordé, et prévient
 * l'utilisateur au lieu de laisser croire que tout a été enregistré.
 */
public final class IncomingMmsReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null
                || !Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION.equals(intent.getAction())) {
            return;
        }
        Toast.makeText(context, R.string.incoming_mms_unsupported, Toast.LENGTH_LONG).show();
    }
}
