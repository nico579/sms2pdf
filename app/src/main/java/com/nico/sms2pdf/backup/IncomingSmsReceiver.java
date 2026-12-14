package com.nico.sms2pdf.backup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.widget.Toast;

import com.nico.sms2pdf.R;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reçoit les SMS pendant que SMS → PDF détient le rôle d'application SMS par
 * défaut et les enregistre, pour ne pas les perdre.
 *
 * Le rôle n'est demandé que le temps d'une restauration ; ce récepteur est
 * néanmoins obligatoire pour qu'Android accepte de confier le rôle.
 */
public final class IncomingSmsReceiver extends BroadcastReceiver {

    private static final class Pending {
        final StringBuilder body = new StringBuilder();
        long date;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null
                || !Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) {
            return;
        }
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0) {
            return;
        }

        Map<String, Pending> byAddress = new LinkedHashMap<>();
        for (SmsMessage part : parts) {
            if (part == null) {
                continue;
            }
            String address = part.getDisplayOriginatingAddress();
            if (address == null || address.trim().isEmpty()) {
                continue;
            }
            Pending pending = byAddress.get(address);
            if (pending == null) {
                pending = new Pending();
                pending.date = part.getTimestampMillis();
                byAddress.put(address, pending);
            }
            String body = part.getDisplayMessageBody();
            if (body != null) {
                pending.body.append(body);
            }
        }

        boolean saved = false;
        for (Map.Entry<String, Pending> entry : byAddress.entrySet()) {
            try {
                SmsRestorer.insertIncoming(context, entry.getKey(),
                        entry.getValue().body.toString(), entry.getValue().date);
                saved = true;
            } catch (RuntimeException error) {
                saved = false;
            }
        }
        if (!byAddress.isEmpty()) {
            Toast.makeText(context, saved
                    ? R.string.incoming_sms_saved
                    : R.string.incoming_sms_failed, Toast.LENGTH_LONG).show();
        }
    }
}
