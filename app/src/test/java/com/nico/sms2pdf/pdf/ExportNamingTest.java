package com.nico.sms2pdf.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ExportNamingTest {

    @Test
    public void removesAccentsAndSeparators() {
        assertEquals("Jean_Francois_Dupont", ExportNaming.sanitize("Jean-François Dupont"));
        assertEquals("06_12_34_56_78", ExportNaming.sanitize("06 12 34 56 78"));
        assertEquals("contact", ExportNaming.sanitize("!!!"));
        assertEquals("contact", ExportNaming.sanitize(null));
    }

    @Test
    public void limitsLength() {
        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 80; i++) {
            longName.append("abc ");
        }
        assertTrue(ExportNaming.sanitize(longName.toString()).length() <= 40);
    }

    @Test
    public void buildsFileNameWithTimestamp() {
        long timestamp = 1_700_000_000_000L;
        String expectedStamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date(timestamp));
        assertEquals("SMS_Maman_" + expectedStamp + ".pdf",
                ExportNaming.pdfFileName("Maman", timestamp));
    }

    @Test
    public void buildsArchiveFileName() {
        long timestamp = 1_700_000_000_000L;
        String expectedStamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date(timestamp));
        assertEquals("SMS2PDF_archive_" + expectedStamp + ".zip",
                ExportNaming.archiveFileName(timestamp));
    }
}
