package com.nico.sms2pdf.data;

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.provider.Telephony;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Accès en lecture seule au fournisseur SMS d'Android. */
public final class SmsRepository {

    private final Context context;

    public SmsRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Tous les SMS, du plus récent au plus ancien. */
    public List<SmsRecord> loadAll() {
        return query(null, null, Telephony.Sms.DATE + " DESC");
    }

    /** Messages d'une conversation, du plus ancien au plus récent. */
    public List<SmsRecord> loadForAddresses(Collection<String> addresses) {
        List<String> clean = new ArrayList<>();
        for (String address : addresses) {
            if (address != null && !address.trim().isEmpty()) {
                clean.add(address);
            }
        }
        if (clean.isEmpty()) {
            return new ArrayList<>();
        }
        String selection = Telephony.Sms.ADDRESS + " IN (" + placeholders(clean.size()) + ") AND "
                + Telephony.Sms.TYPE + " != " + SmsRecord.TYPE_DRAFT;
        return query(selection, clean.toArray(new String[0]), Telephony.Sms.DATE + " ASC");
    }

    /** Messages des fils Android indiqués, du plus ancien au plus récent. */
    public List<SmsRecord> loadForThreads(Collection<Long> threadIds) {
        List<Long> clean = new ArrayList<>();
        for (Long threadId : threadIds) {
            if (threadId != null && threadId > 0) {
                clean.add(threadId);
            }
        }
        if (clean.isEmpty()) {
            return new ArrayList<>();
        }
        String[] arguments = new String[clean.size()];
        for (int i = 0; i < clean.size(); i++) {
            arguments[i] = String.valueOf(clean.get(i));
        }
        String selection = Telephony.Sms.THREAD_ID + " IN (" + placeholders(clean.size()) + ") AND "
                + Telephony.Sms.TYPE + " != " + SmsRecord.TYPE_DRAFT;
        return query(selection, arguments, Telephony.Sms.DATE + " ASC");
    }

    /**
     * Numéro de fil Android → écriture d'adresse utilisée dans ce fil.
     *
     * Les MMS ne portent pas d'adresse dans leur ligne principale : c'est ce
     * rapprochement par fil qui les rattache au bon correspondant.
     */
    public Map<Long, String> threadAddresses() {
        Map<Long, String> addresses = new HashMap<>();
        for (SmsRecord record : loadAll()) {
            if (record.threadId <= 0 || record.address.trim().isEmpty()) {
                continue;
            }
            addresses.putIfAbsent(record.threadId, record.address);
        }
        return addresses;
    }

    private static String placeholders(int count) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append('?');
        }
        return builder.toString();
    }

    // READ_SMS est vérifiée à l'entrée de l'application ; l'annotation évite que
    // lint signale la requête alors que le contrôle est fait par l'appelant.
    @SuppressLint("MissingPermission")
    private List<SmsRecord> query(String selection, String[] arguments, String sortOrder) {
        ContentResolver resolver = context.getContentResolver();
        String[] projection = {
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE
        };
        List<SmsRecord> records = new ArrayList<>();
        try (Cursor cursor = resolver.query(Telephony.Sms.CONTENT_URI, projection, selection, arguments, sortOrder)) {
            if (cursor == null) {
                return records;
            }
            int idIndex = cursor.getColumnIndex(Telephony.Sms._ID);
            int threadIndex = cursor.getColumnIndex(Telephony.Sms.THREAD_ID);
            int addressIndex = cursor.getColumnIndex(Telephony.Sms.ADDRESS);
            int bodyIndex = cursor.getColumnIndex(Telephony.Sms.BODY);
            int dateIndex = cursor.getColumnIndex(Telephony.Sms.DATE);
            int typeIndex = cursor.getColumnIndex(Telephony.Sms.TYPE);
            while (cursor.moveToNext()) {
                long id = idIndex >= 0 ? cursor.getLong(idIndex) : 0L;
                long threadId = threadIndex >= 0 ? cursor.getLong(threadIndex) : 0L;
                String address = addressIndex >= 0 ? cursor.getString(addressIndex) : "";
                String body = bodyIndex >= 0 ? cursor.getString(bodyIndex) : "";
                long date = dateIndex >= 0 ? cursor.getLong(dateIndex) : 0L;
                int type = typeIndex >= 0 ? cursor.getInt(typeIndex) : SmsRecord.TYPE_INBOX;
                records.add(SmsRecord.sms(id, threadId, address, body, date, type));
            }
        }
        return records;
    }
}
