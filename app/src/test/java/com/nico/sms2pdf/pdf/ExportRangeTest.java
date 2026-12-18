package com.nico.sms2pdf.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.nico.sms2pdf.data.SmsRecord;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

public class ExportRangeTest {

    private static long millis(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(year, month, day, hour, minute, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    @Test
    public void includesWholeFirstAndLastDays() {
        ExportRange range = ExportRange.ofDays(
                millis(2024, Calendar.JANUARY, 1, 12, 0),
                millis(2024, Calendar.JANUARY, 31, 12, 0));

        assertTrue(range.contains(millis(2024, Calendar.JANUARY, 1, 0, 0)));
        assertTrue(range.contains(millis(2024, Calendar.JANUARY, 15, 9, 30)));
        assertTrue(range.contains(millis(2024, Calendar.JANUARY, 31, 23, 59)));
        assertFalse(range.contains(millis(2023, Calendar.DECEMBER, 31, 23, 59)));
        assertFalse(range.contains(millis(2024, Calendar.FEBRUARY, 1, 0, 0)));
    }

    @Test
    public void acceptsASingleDay() {
        ExportRange range = ExportRange.ofDays(
                millis(2024, Calendar.MARCH, 3, 8, 0),
                millis(2024, Calendar.MARCH, 3, 18, 0));

        assertTrue(range.contains(millis(2024, Calendar.MARCH, 3, 0, 0)));
        assertTrue(range.contains(millis(2024, Calendar.MARCH, 3, 23, 59)));
        assertFalse(range.contains(millis(2024, Calendar.MARCH, 2, 23, 59)));
        assertFalse(range.contains(millis(2024, Calendar.MARCH, 4, 0, 0)));
    }

    @Test
    public void selectsOnlyMessagesInsideRangeKeepingOrder() {
        SmsRecord before = SmsRecord.sms(1L, 1L, "+33612345678", "Avant",
                millis(2023, Calendar.DECEMBER, 31, 22, 0), SmsRecord.TYPE_INBOX);
        SmsRecord first = SmsRecord.sms(2L, 1L, "+33612345678", "Premier jour",
                millis(2024, Calendar.JANUARY, 1, 8, 0), SmsRecord.TYPE_INBOX);
        SmsRecord middle = SmsRecord.sms(3L, 1L, "+33612345678", "Milieu",
                millis(2024, Calendar.JANUARY, 15, 12, 0), SmsRecord.TYPE_SENT);
        SmsRecord last = SmsRecord.sms(4L, 1L, "+33612345678", "Dernier jour",
                millis(2024, Calendar.JANUARY, 31, 23, 30), SmsRecord.TYPE_INBOX);
        SmsRecord after = SmsRecord.sms(5L, 1L, "+33612345678", "Après",
                millis(2024, Calendar.FEBRUARY, 1, 0, 1), SmsRecord.TYPE_INBOX);

        ExportRange range = ExportRange.ofDays(
                millis(2024, Calendar.JANUARY, 1, 12, 0),
                millis(2024, Calendar.JANUARY, 31, 6, 0));
        List<SmsRecord> selected =
                range.select(Arrays.asList(before, first, middle, last, after));

        assertEquals(3, selected.size());
        assertEquals("Premier jour", selected.get(0).body);
        assertEquals("Milieu", selected.get(1).body);
        assertEquals("Dernier jour", selected.get(2).body);
    }

    @Test
    public void rejectsReversedDays() {
        try {
            ExportRange.ofDays(
                    millis(2024, Calendar.FEBRUARY, 2, 0, 0),
                    millis(2024, Calendar.FEBRUARY, 1, 0, 0));
            fail("Une plage inversée aurait dû être refusée");
        } catch (IllegalArgumentException expected) {
            // attendu
        }
    }
}
