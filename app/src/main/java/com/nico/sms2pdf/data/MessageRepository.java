package com.nico.sms2pdf.data;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Vue unifiée des messages d'Android : SMS et MMS.
 *
 * Les deux fournisseurs restent interrogés séparément (dates en millisecondes
 * pour les SMS, en secondes pour les MMS) puis fusionnés et triés ici.
 */
public final class MessageRepository {

    private static final Comparator<SmsRecord> OLDEST_FIRST =
            Comparator.comparingLong(record -> record.date);

    private final Context context;

    public MessageRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Tous les messages, du plus récent au plus ancien. */
    public List<SmsRecord> loadAll() {
        List<SmsRecord> records = new ArrayList<>();
        records.addAll(new SmsRepository(context).loadAll());
        records.addAll(new MmsRepository(context).loadAll());
        records.sort(OLDEST_FIRST.reversed());
        return records;
    }

    /** Messages des fils Android indiqués, du plus ancien au plus récent. */
    public List<SmsRecord> loadForThreads(Collection<Long> threadIds) {
        List<SmsRecord> records = new ArrayList<>();
        records.addAll(new SmsRepository(context).loadForThreads(threadIds));
        records.addAll(new MmsRepository(context).loadForThreads(threadIds));
        records.sort(OLDEST_FIRST);
        return records;
    }

    /**
     * Repli quand l'écran ne connaît que les adresses : les fils sont déduits
     * des SMS, puis les MMS de ces mêmes fils sont ajoutés.
     */
    public List<SmsRecord> loadForAddresses(Collection<String> addresses) {
        List<SmsRecord> sms = new SmsRepository(context).loadForAddresses(addresses);
        Set<Long> threadIds = new LinkedHashSet<>();
        for (SmsRecord record : sms) {
            if (record.threadId > 0) {
                threadIds.add(record.threadId);
            }
        }
        List<SmsRecord> records = new ArrayList<>(sms);
        records.addAll(new MmsRepository(context).loadForThreads(threadIds));
        records.sort(OLDEST_FIRST);
        return records;
    }
}
