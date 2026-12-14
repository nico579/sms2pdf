package com.nico.sms2pdf.backup;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.Telephony;

import com.nico.sms2pdf.data.AddressKey;
import com.nico.sms2pdf.data.SmsRecord;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Réinsère des SMS dans la base Android.
 *
 * Android réserve l'écriture de {@code content://sms} à l'application de
 * messagerie par défaut : l'appelant doit avoir obtenu le rôle au préalable
 * (voir {@link DefaultSmsRole}). Les MMS ne sont pas gérés ici.
 */
public final class SmsRestorer {

    public static final class Result {
        public final int inserted;
        public final int failed;

        Result(int inserted, int failed) {
            this.inserted = inserted;
            this.failed = failed;
        }
    }

    private final Context context;

    public SmsRestorer(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Insère chaque message ; une erreur isolée n'interrompt pas les suivants.
     * Un refus de permission (rôle SMS absent) remonte immédiatement.
     */
    public Result restore(List<SmsRecord> records) {
        Map<String, Long> threads = new HashMap<>();
        int inserted = 0;
        int failed = 0;
        for (SmsRecord record : records) {
            try {
                Uri uri = insert(record.address, record.body, record.date,
                        record.isOutgoing() ? SmsRecord.TYPE_SENT : SmsRecord.TYPE_INBOX, threads);
                if (uri != null) {
                    inserted++;
                } else {
                    failed++;
                }
            } catch (SecurityException error) {
                throw error;
            } catch (RuntimeException error) {
                failed++;
            }
        }
        return new Result(inserted, failed);
    }

    /** Enregistre un SMS entrant pendant que l'application détient le rôle. */
    public static void insertIncoming(Context context, String address, String body, long date) {
        if (address == null || address.trim().isEmpty()) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = values(address, body, date, SmsRecord.TYPE_INBOX);
        values.put(Telephony.Sms.THREAD_ID, Telephony.Threads.getOrCreateThreadId(context, address));
        resolver.insert(Telephony.Sms.CONTENT_URI, values);
    }

    private Uri insert(String address, String body, long date, int type, Map<String, Long> threads) {
        if (address == null || address.trim().isEmpty()) {
            return null;
        }
        long threadId = threadId(address, threads);
        ContentValues values = values(address, body, date, type);
        values.put(Telephony.Sms.THREAD_ID, threadId);
        return context.getContentResolver().insert(Telephony.Sms.CONTENT_URI, values);
    }

    private long threadId(String address, Map<String, Long> threads) {
        String key = AddressKey.groupKey(address);
        Long cached = threads.get(key);
        if (cached != null) {
            return cached;
        }
        long threadId = Telephony.Threads.getOrCreateThreadId(context, address);
        threads.put(key, threadId);
        return threadId;
    }

    private static ContentValues values(String address, String body, long date, int type) {
        ContentValues values = new ContentValues();
        values.put(Telephony.Sms.ADDRESS, address);
        values.put(Telephony.Sms.BODY, body == null ? "" : body);
        values.put(Telephony.Sms.DATE, date);
        values.put(Telephony.Sms.DATE_SENT, date);
        values.put(Telephony.Sms.TYPE, type);
        // Les messages restaurés ne doivent pas déclencher de notification : ils
        // sont déjà lus, comme s'ils avaient été consultés dans le fil.
        values.put(Telephony.Sms.READ, 1);
        values.put(Telephony.Sms.SEEN, 1);
        values.put(Telephony.Sms.STATUS, -1);
        return values;
    }
}
