package com.nico.sms2pdf.pdf;

import com.nico.sms2pdf.data.SmsRecord;
import com.nico.sms2pdf.util.Dates;

import java.util.ArrayList;
import java.util.List;

/**
 * Plage de dates d'un export PDF, en jours entiers et bornes comprises.
 *
 * L'interface choisit des jours ; un message est retenu dès la première
 * milliseconde du premier jour et jusqu'à la dernière du dernier jour, quelle
 * que soit son heure. La classe reste indépendante d'Android pour être couverte
 * par les tests JVM.
 */
public final class ExportRange {

    private final long from;
    private final long to;

    private ExportRange(long from, long to) {
        this.from = from;
        this.to = to;
    }

    /**
     * Plage entre deux jours, bornes incluses.
     *
     * @throws IllegalArgumentException si la date de début suit la date de fin
     */
    public static ExportRange ofDays(long fromDay, long toDay) {
        if (fromDay > toDay) {
            throw new IllegalArgumentException("La date de début doit précéder la date de fin");
        }
        return new ExportRange(Dates.startOfDay(fromDay), Dates.endOfDay(toDay));
    }

    /** Vrai si le message daté de {@code date} appartient à la plage. */
    public boolean contains(long date) {
        return date >= from && date <= to;
    }

    /** Messages de la plage, dans leur ordre d'origine. */
    public List<SmsRecord> select(List<SmsRecord> records) {
        List<SmsRecord> selected = new ArrayList<>(records.size());
        for (SmsRecord record : records) {
            if (record != null && contains(record.date)) {
                selected.add(record);
            }
        }
        return selected;
    }
}
