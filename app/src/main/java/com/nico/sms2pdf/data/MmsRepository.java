package com.nico.sms2pdf.data;

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.Telephony;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lecture en lecture seule des MMS d'Android.
 *
 * Un MMS n'a ni texte ni adresse dans sa ligne principale : le texte vient des
 * parties ({@code content://mms/part}, type {@code text/plain}) et
 * l'interlocuteur de la table des adresses du message
 * ({@code content://mms/<id>/addr}). Les fils uniquement MMS sont rattachés au
 * contact grâce à cette table, les autres réutilisent l'adresse du fil SMS.
 */
public final class MmsRepository {

    /** URI virtuel qui expose toutes les parties de tous les MMS. */
    private static final Uri PARTS_URI = Uri.parse("content://mms/part");

    private static final String COL_ID = "_id";
    private static final String COL_THREAD = "thread_id";
    private static final String COL_DATE = "date";
    private static final String COL_DATE_SENT = "date_sent";
    private static final String COL_BOX = "msg_box";
    private static final String COL_SUBJECT = "sub";
    private static final String COL_MID = "mid";
    private static final String COL_CONTENT_TYPE = "ct";
    private static final String COL_TEXT = "text";
    private static final String COL_ADDRESS = "address";
    private static final String COL_ADDRESS_TYPE = "type";

    private final Context context;
    /** Adresse résolue par fil, pour ne pas relire la table à chaque message. */
    private final Map<Long, String> resolvedThreads = new HashMap<>();

    public MmsRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Tous les MMS, avec leur texte et le nombre de pièces jointes. */
    public List<SmsRecord> loadAll() {
        return load(null, null);
    }

    /** MMS des fils Android indiqués. */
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
        StringBuilder placeholders = new StringBuilder();
        String[] arguments = new String[clean.size()];
        for (int i = 0; i < clean.size(); i++) {
            if (i > 0) {
                placeholders.append(',');
            }
            placeholders.append('?');
            arguments[i] = String.valueOf(clean.get(i));
        }
        return load(COL_THREAD + " IN (" + placeholders + ")", arguments);
    }

    private List<SmsRecord> load(String selection, String[] arguments) {
        List<Row> rows = readRows(selection, arguments);
        if (rows.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, String> smsAddresses = new SmsRepository(context).threadAddresses();
        Map<Long, List<MmsContent.Part>> parts = readParts(rows);
        List<SmsRecord> records = new ArrayList<>(rows.size());
        for (Row row : rows) {
            if (row.msgBox == SmsRecord.TYPE_DRAFT || row.date <= 0) {
                continue;
            }
            MmsContent.Content content = MmsContent.content(parts.get(row.id));
            String body = content.text.trim().isEmpty() && !row.subject.trim().isEmpty()
                    ? row.subject.trim()
                    : content.text;
            String address = addressFor(row, smsAddresses);
            if (address.isEmpty()) {
                // Sans correspondant, le message ne peut être rattaché à aucun fil.
                continue;
            }
            int type = row.msgBox == SmsRecord.TYPE_INBOX
                    ? SmsRecord.TYPE_INBOX
                    : SmsRecord.TYPE_SENT;
            records.add(SmsRecord.mms(row.id, row.threadId, address, body, row.date, type,
                    content.attachments, content.photos, content.photoIds));
        }
        return records;
    }

    private static final class Row {
        final long id;
        final long threadId;
        final long date;
        final int msgBox;
        final String subject;

        Row(long id, long threadId, long rawDate, long rawDateSent, int msgBox, String subject) {
            this.id = id;
            this.threadId = threadId;
            // Quelques MMS n'ont pas de date de réception mais gardent la date
            // d'envoi : sans ce repli, ils disparaîtraient du fil.
            this.date = MmsContent.toMillis(rawDate > 0 ? rawDate : rawDateSent);
            this.msgBox = msgBox;
            this.subject = subject == null ? "" : subject;
        }
    }

    // READ_SMS est vérifiée à l'entrée de l'application ; l'annotation évite que
    // lint signale la requête alors que le contrôle est fait par l'appelant.
    @SuppressLint("MissingPermission")
    private List<Row> readRows(String selection, String[] arguments) {
        String[] projection = {COL_ID, COL_THREAD, COL_DATE, COL_DATE_SENT, COL_BOX, COL_SUBJECT};
        List<Row> rows = new ArrayList<>();
        try (Cursor cursor = context.getContentResolver().query(
                Telephony.Mms.CONTENT_URI, projection, selection, arguments, COL_DATE + " ASC")) {
            if (cursor == null) {
                return rows;
            }
            int idIndex = cursor.getColumnIndex(COL_ID);
            int threadIndex = cursor.getColumnIndex(COL_THREAD);
            int dateIndex = cursor.getColumnIndex(COL_DATE);
            int dateSentIndex = cursor.getColumnIndex(COL_DATE_SENT);
            int boxIndex = cursor.getColumnIndex(COL_BOX);
            int subjectIndex = cursor.getColumnIndex(COL_SUBJECT);
            while (cursor.moveToNext()) {
                rows.add(new Row(
                        idIndex >= 0 ? cursor.getLong(idIndex) : 0L,
                        threadIndex >= 0 ? cursor.getLong(threadIndex) : 0L,
                        dateIndex >= 0 ? cursor.getLong(dateIndex) : 0L,
                        dateSentIndex >= 0 ? cursor.getLong(dateSentIndex) : 0L,
                        boxIndex >= 0 ? cursor.getInt(boxIndex) : SmsRecord.TYPE_INBOX,
                        subjectIndex >= 0 ? cursor.getString(subjectIndex) : ""));
            }
        }
        return rows;
    }

    /**
     * Toutes les parties en une requête. Certains fournisseurs refusent l'URI
     * global : dans ce cas on retombe sur une requête par message.
     */
    @SuppressLint("MissingPermission")
    private Map<Long, List<MmsContent.Part>> readParts(List<Row> rows) {
        Map<Long, List<MmsContent.Part>> parts = new HashMap<>();
        boolean bulk = false;
        try (Cursor cursor = context.getContentResolver().query(
                PARTS_URI, new String[]{COL_ID, COL_MID, COL_CONTENT_TYPE, COL_TEXT}, null, null, null)) {
            if (cursor != null) {
                bulk = true;
                readParts(cursor, parts);
            }
        } catch (RuntimeException error) {
            bulk = false;
        }
        if (!bulk || parts.isEmpty()) {
            parts.clear();
            for (Row row : rows) {
                readPartsOfMessage(row.id, parts);
            }
        }
        return parts;
    }

    private static void readParts(Cursor cursor, Map<Long, List<MmsContent.Part>> parts) {
        int idIndex = cursor.getColumnIndex(COL_ID);
        int midIndex = cursor.getColumnIndex(COL_MID);
        int typeIndex = cursor.getColumnIndex(COL_CONTENT_TYPE);
        int textIndex = cursor.getColumnIndex(COL_TEXT);
        while (cursor.moveToNext()) {
            long mid = midIndex >= 0 ? cursor.getLong(midIndex) : 0L;
            if (mid <= 0) {
                continue;
            }
            long id = idIndex >= 0 ? cursor.getLong(idIndex) : 0L;
            String type = typeIndex >= 0 ? cursor.getString(typeIndex) : "";
            String text = textIndex >= 0 ? cursor.getString(textIndex) : "";
            parts.computeIfAbsent(mid, key -> new ArrayList<>())
                    .add(new MmsContent.Part(id, type, text));
        }
    }

    @SuppressLint("MissingPermission")
    private void readPartsOfMessage(long id, Map<Long, List<MmsContent.Part>> parts) {
        Uri uri = Uri.withAppendedPath(ContentUris.withAppendedId(Telephony.Mms.CONTENT_URI, id), "part");
        try (Cursor cursor = context.getContentResolver().query(
                uri, new String[]{COL_ID, COL_CONTENT_TYPE, COL_TEXT}, null, null, null)) {
            if (cursor == null) {
                return;
            }
            List<MmsContent.Part> own = new ArrayList<>();
            int partIdIndex = cursor.getColumnIndex(COL_ID);
            int typeIndex = cursor.getColumnIndex(COL_CONTENT_TYPE);
            int textIndex = cursor.getColumnIndex(COL_TEXT);
            while (cursor.moveToNext()) {
                long partId = partIdIndex >= 0 ? cursor.getLong(partIdIndex) : 0L;
                String type = typeIndex >= 0 ? cursor.getString(typeIndex) : "";
                String text = textIndex >= 0 ? cursor.getString(textIndex) : "";
                own.add(new MmsContent.Part(partId, type, text));
            }
            if (!own.isEmpty()) {
                parts.put(id, own);
            }
        }
    }

    private String addressFor(Row row, Map<Long, String> smsAddresses) {
        if (row.threadId > 0) {
            String known = smsAddresses.get(row.threadId);
            if (known != null && !known.trim().isEmpty()) {
                return known;
            }
            String cached = resolvedThreads.get(row.threadId);
            if (cached != null) {
                return cached;
            }
            String resolved = readAddress(row.id, row.msgBox);
            resolvedThreads.put(row.threadId, resolved);
            return resolved;
        }
        return readAddress(row.id, row.msgBox);
    }

    @SuppressLint("MissingPermission")
    private String readAddress(long id, int msgBox) {
        Uri uri = Uri.withAppendedPath(ContentUris.withAppendedId(Telephony.Mms.CONTENT_URI, id), "addr");
        List<MmsContent.Address> rows = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();
        try (Cursor cursor = resolver.query(uri, new String[]{COL_ADDRESS, COL_ADDRESS_TYPE}, null, null, null)) {
            if (cursor == null) {
                return "";
            }
            int addressIndex = cursor.getColumnIndex(COL_ADDRESS);
            int typeIndex = cursor.getColumnIndex(COL_ADDRESS_TYPE);
            while (cursor.moveToNext()) {
                String value = addressIndex >= 0 ? cursor.getString(addressIndex) : "";
                int type = typeIndex >= 0 ? cursor.getInt(typeIndex) : 0;
                rows.add(new MmsContent.Address(value, type));
            }
        }
        return MmsContent.pickAddress(rows, msgBox);
    }
}
