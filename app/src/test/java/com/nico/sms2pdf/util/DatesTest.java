package com.nico.sms2pdf.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;

public class DatesTest {

    private static long millis(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(year, month, day, hour, minute, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    @Test
    public void formatsTime() {
        assertEquals("14:32", Dates.time(millis(2026, Calendar.MARCH, 3, 14, 32)));
    }

    @Test
    public void labelsTodayAndYesterday() {
        long now = millis(2026, Calendar.MARCH, 3, 18, 0);

        assertEquals("Aujourd'hui", Dates.dayLabel(millis(2026, Calendar.MARCH, 3, 8, 0), now));
        assertEquals("Hier", Dates.dayLabel(millis(2026, Calendar.MARCH, 2, 23, 59), now));
    }

    @Test
    public void labelsOlderDaysWithWeekday() {
        assertEquals("Dimanche 1 mars 2026",
                Dates.dayLabel(millis(2026, Calendar.MARCH, 1, 8, 0), millis(2026, Calendar.MARCH, 3, 18, 0)));
        assertEquals("Mardi 3 mars 2026",
                Dates.longDate(millis(2026, Calendar.MARCH, 3, 8, 0)));
    }

    @Test
    public void shortDateUsesTimeForTodayAndLabelForYesterday() {
        long now = millis(2026, Calendar.MARCH, 3, 18, 0);

        assertEquals("09:05", Dates.shortDate(millis(2026, Calendar.MARCH, 3, 9, 5), now));
        assertEquals("Hier", Dates.shortDate(millis(2026, Calendar.MARCH, 2, 22, 0), now));
        assertEquals("1 mars", Dates.shortDate(millis(2026, Calendar.MARCH, 1, 12, 0), now));
    }

    @Test
    public void formatsFullStampInFrench() {
        assertEquals("3 mars 2026 à 14:32",
                Dates.fullStamp(millis(2026, Calendar.MARCH, 3, 14, 32)));
    }

    @Test
    public void recognizesSameDay() {
        assertTrue(Dates.sameDay(
                millis(2026, Calendar.MARCH, 3, 0, 1),
                millis(2026, Calendar.MARCH, 3, 23, 59)));
        assertFalse(Dates.sameDay(
                millis(2026, Calendar.MARCH, 3, 23, 59),
                millis(2026, Calendar.MARCH, 4, 0, 0)));
    }

    @Test
    public void capitalizes() {
        assertEquals("Mardi", Dates.capitalize("mardi"));
        assertEquals("", Dates.capitalize(""));
    }

    @Test
    public void coversWholeDay() {
        long day = millis(2026, Calendar.MARCH, 3, 12, 0);

        assertEquals(millis(2026, Calendar.MARCH, 3, 0, 0), Dates.startOfDay(day));
        assertEquals(millis(2026, Calendar.MARCH, 4, 0, 0) - 1, Dates.endOfDay(day));
        assertEquals("03/03/2026", Dates.numericDate(day));
    }
}
