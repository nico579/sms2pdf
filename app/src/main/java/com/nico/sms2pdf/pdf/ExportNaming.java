package com.nico.sms2pdf.pdf;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Construction du nom de fichier, indépendante d'Android (testable en JVM). */
public final class ExportNaming {

    private ExportNaming() {
    }

    public static String pdfFileName(String contactLabel, long timestamp) {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date(timestamp));
        return "SMS_" + sanitize(contactLabel) + "_" + stamp + ".pdf";
    }

    /** Nom proposé pour une archive complète, tous contacts confondus. */
    public static String archiveFileName(long timestamp) {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date(timestamp));
        return "SMS2PDF_archive_" + stamp + ".zip";
    }

    static String sanitize(String label) {
        if (label == null) {
            return "contact";
        }
        String decomposed = Normalizer.normalize(label.trim(), Normalizer.Form.NFD);
        String withoutMarks = decomposed.replaceAll("\\p{M}+", "");
        String cleaned = withoutMarks.replaceAll("[^A-Za-z0-9]+", "_");
        cleaned = cleaned.replaceAll("^_+|_+$", "");
        if (cleaned.length() > 40) {
            cleaned = cleaned.substring(0, 40).replaceAll("_+$", "");
        }
        return cleaned.isEmpty() ? "contact" : cleaned;
    }
}
