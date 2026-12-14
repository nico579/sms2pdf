package com.nico.sms2pdf.backup;

import com.nico.sms2pdf.data.AddressKey;
import com.nico.sms2pdf.data.SmsRecord;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Prépare une restauration : ne garde que les SMS absents du téléphone.
 *
 * La comparaison se fait sur le correspondant, la date, le sens et le texte,
 * sans tenir compte de l'identifiant local (forcément différent après une
 * restauration) ni de l'écriture du numéro (« +33 6… » ou « 06… »).
 */
public final class RestorePlan {

    public static final class Plan {
        public final List<SmsRecord> inserts;
        public final int smsTotal;
        public final int duplicates;
        public final int mmsSkipped;

        Plan(List<SmsRecord> inserts, int smsTotal, int duplicates, int mmsSkipped) {
            this.inserts = inserts;
            this.smsTotal = smsTotal;
            this.duplicates = duplicates;
            this.mmsSkipped = mmsSkipped;
        }
    }

    private RestorePlan() {
    }

    public static Plan build(List<SmsRecord> archive, List<SmsRecord> existing) {
        Set<String> known = new HashSet<>();
        for (SmsRecord record : existing) {
            if (record != null && !record.isMms() && !record.isDraft()) {
                known.add(key(record));
            }
        }

        List<SmsRecord> inserts = new ArrayList<>();
        int smsTotal = 0;
        int duplicates = 0;
        int mmsSkipped = 0;
        for (SmsRecord record : archive) {
            if (record == null || record.isDraft()) {
                continue;
            }
            if (record.isMms()) {
                mmsSkipped++;
                continue;
            }
            smsTotal++;
            if (known.add(key(record))) {
                inserts.add(record);
            } else {
                duplicates++;
            }
        }
        return new Plan(inserts, smsTotal, duplicates, mmsSkipped);
    }

    private static String key(SmsRecord record) {
        return AddressKey.groupKey(record.address)
                + "|" + record.date
                + "|" + (record.isOutgoing() ? "2" : "1")
                + "|" + record.body.trim();
    }
}
