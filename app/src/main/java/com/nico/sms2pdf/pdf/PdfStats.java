package com.nico.sms2pdf.pdf;

import com.nico.sms2pdf.data.SmsRecord;

import java.util.List;

/** Statistiques affichées en tête du PDF et dans le dialogue d'export. */
public final class PdfStats {

    public final int total;
    public final int received;
    public final int sent;
    public final long firstDate;
    public final long lastDate;
    public final int longestBody;

    private PdfStats(int total, int received, int sent, long firstDate, long lastDate, int longestBody) {
        this.total = total;
        this.received = received;
        this.sent = sent;
        this.firstDate = firstDate;
        this.lastDate = lastDate;
        this.longestBody = longestBody;
    }

    public static PdfStats of(List<SmsRecord> ascending) {
        int total = 0;
        int received = 0;
        int sent = 0;
        long first = Long.MAX_VALUE;
        long last = Long.MIN_VALUE;
        int longest = 0;
        for (SmsRecord record : ascending) {
            if (record == null) {
                continue;
            }
            total++;
            if (record.isOutgoing()) {
                sent++;
            } else {
                received++;
            }
            first = Math.min(first, record.date);
            last = Math.max(last, record.date);
            longest = Math.max(longest, record.body.length());
        }
        return new PdfStats(total, received, sent, first, last, longest);
    }
}
