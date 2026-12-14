package com.nico.sms2pdf.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Un message lu dans le fournisseur Android : SMS ou MMS.
 *
 * Le modèle reste indépendant du framework (aucun import Android) pour être
 * couvert par les tests JVM. Pour un MMS, {@link #body} contient le texte des
 * parties {@code text/plain} et {@link #attachments} le nombre de pièces
 * jointes (photos, vidéos, fichiers). Seules les photos sont référencées par
 * leur identifiant de partie, afin de pouvoir les insérer dans le PDF sur
 * demande ; les fichiers ne sont jamais lus sans cette option.
 */
public final class SmsRecord {

    public static final int KIND_SMS = 0;
    public static final int KIND_MMS = 1;

    public static final int TYPE_INBOX = 1;
    public static final int TYPE_SENT = 2;
    public static final int TYPE_DRAFT = 3;
    public static final int TYPE_OUTBOX = 4;
    public static final int TYPE_FAILED = 5;
    public static final int TYPE_QUEUED = 6;

    public final long id;
    public final long threadId;
    public final String address;
    public final String body;
    public final long date;
    public final int type;
    public final int kind;
    public final int attachments;
    public final int photos;
    /** Parties image du MMS, dans l'ordre du message (vide pour un SMS). */
    public final List<Long> photoIds;

    /** Constructeur historique : un SMS sans numéro de fil connu. */
    public SmsRecord(long id, String address, String body, long date, int type) {
        this(id, 0L, address, body, date, type, KIND_SMS, 0, 0, null);
    }

    private SmsRecord(long id, long threadId, String address, String body, long date, int type,
                      int kind, int attachments, int photos, List<Long> photoIds) {
        this.id = id;
        this.threadId = threadId;
        this.address = address == null ? "" : address;
        this.body = body == null ? "" : body;
        this.date = date;
        this.type = type;
        this.kind = kind;
        this.attachments = Math.max(0, attachments);
        this.photos = Math.max(0, Math.min(this.attachments, photos));
        this.photoIds = photoIds == null || photoIds.isEmpty()
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(photoIds));
    }

    public static SmsRecord sms(long id, long threadId, String address, String body, long date, int type) {
        return new SmsRecord(id, threadId, address, body, date, type, KIND_SMS, 0, 0, null);
    }

    public static SmsRecord mms(long id, long threadId, String address, String body, long date, int type,
                                int attachments, int photos) {
        return mms(id, threadId, address, body, date, type, attachments, photos, null);
    }

    public static SmsRecord mms(long id, long threadId, String address, String body, long date, int type,
                                int attachments, int photos, List<Long> photoIds) {
        return new SmsRecord(id, threadId, address, body, date, type, KIND_MMS, attachments, photos, photoIds);
    }

    /** Vrai pour un MMS, faux pour un SMS. */
    public boolean isMms() {
        return kind == KIND_MMS;
    }

    public boolean isOutgoing() {
        return type == TYPE_SENT || type == TYPE_OUTBOX || type == TYPE_FAILED || type == TYPE_QUEUED;
    }

    public boolean isDraft() {
        return type == TYPE_DRAFT;
    }

    public boolean hasAttachments() {
        return attachments > 0;
    }
}
