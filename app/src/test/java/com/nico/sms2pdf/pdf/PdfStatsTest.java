package com.nico.sms2pdf.pdf;

import static org.junit.Assert.assertEquals;

import com.nico.sms2pdf.data.SmsRecord;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class PdfStatsTest {

    @Test
    public void countsDirectionsAndDates() {
        PdfStats stats = PdfStats.of(Arrays.asList(
                new SmsRecord(1, "06", "a", 100, SmsRecord.TYPE_INBOX),
                new SmsRecord(2, "06", "bbbb", 200, SmsRecord.TYPE_SENT),
                new SmsRecord(3, "06", "cc", 300, SmsRecord.TYPE_INBOX)
        ));

        assertEquals(3, stats.total);
        assertEquals(2, stats.received);
        assertEquals(1, stats.sent);
        assertEquals(100, stats.firstDate);
        assertEquals(300, stats.lastDate);
        assertEquals(4, stats.longestBody);
    }

    @Test
    public void emptyListHasNoDate() {
        PdfStats stats = PdfStats.of(Collections.emptyList());

        assertEquals(0, stats.total);
        assertEquals(0, stats.received);
        assertEquals(0, stats.sent);
        assertEquals(Long.MAX_VALUE, stats.firstDate);
        assertEquals(Long.MIN_VALUE, stats.lastDate);
    }
}
