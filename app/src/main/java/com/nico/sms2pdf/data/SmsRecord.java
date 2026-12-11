package com.nico.sms2pdf.data;

/** Un SMS lu dans le fournisseur Android, sans dépendance au framework. */
public final class SmsRecord {

    public static final int TYPE_INBOX = 1;
    public static final int TYPE_SENT = 2;
    public static final int TYPE_DRAFT = 3;
    public static final int TYPE_OUTBOX = 4;
    public static final int TYPE_FAILED = 5;
    public static final int TYPE_QUEUED = 6;

    public final long id;
    public final String address;
    public final String body;
    public final long date;
    public final int type;

    public SmsRecord(long id, String address, String body, long date, int type) {
        this.id = id;
        this.address = address == null ? "" : address;
        this.body = body == null ? "" : body;
        this.date = date;
        this.type = type;
    }

    public boolean isOutgoing() {
        return type == TYPE_SENT || type == TYPE_OUTBOX || type == TYPE_FAILED || type == TYPE_QUEUED;
    }

    public boolean isDraft() {
        return type == TYPE_DRAFT;
    }
}
