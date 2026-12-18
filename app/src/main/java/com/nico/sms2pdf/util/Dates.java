package com.nico.sms2pdf.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Dates lisibles en français, partagées par l'interface et le PDF. */
public final class Dates {

    private static final Locale FR = Locale.FRENCH;

    private Dates() {
    }

    public static Locale locale() {
        return FR;
    }

    public static String time(long millis) {
        return format(millis, "HH:mm");
    }

    public static String compactDate(long millis) {
        return format(millis, "d MMM yyyy");
    }

    /** Date courte sans mois en lettres, pour les boutons de plage. */
    public static String numericDate(long millis) {
        return format(millis, "dd/MM/yyyy");
    }

    public static String longDate(long millis) {
        return capitalize(format(millis, "EEEE d MMMM yyyy"));
    }

    public static String fullStamp(long millis) {
        return format(millis, "d MMMM yyyy 'à' HH:mm");
    }

    public static String range(long first, long last) {
        Calendar a = Calendar.getInstance();
        a.setTimeInMillis(first);
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(last);
        if (a.get(Calendar.YEAR) == b.get(Calendar.YEAR)) {
            return format(first, "d MMM") + " – " + format(last, "d MMM yyyy");
        }
        return compactDate(first) + " – " + compactDate(last);
    }

    /** « Aujourd'hui », « Hier » ou une date ; utilisé dans la liste. */
    public static String shortDate(long millis, long now) {
        Calendar day = dayOf(millis);
        Calendar today = dayOf(now);
        if (sameDay(day, today)) {
            return time(millis);
        }
        Calendar yesterday = dayOf(now);
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(day, yesterday)) {
            return "Hier";
        }
        if (day.get(Calendar.YEAR) == today.get(Calendar.YEAR)) {
            return format(millis, "d MMM");
        }
        return compactDate(millis);
    }

    public static String dayLabel(long millis, long now) {
        Calendar day = dayOf(millis);
        Calendar today = dayOf(now);
        if (sameDay(day, today)) {
            return "Aujourd'hui";
        }
        Calendar yesterday = dayOf(now);
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(day, yesterday)) {
            return "Hier";
        }
        return longDate(millis);
    }

    public static long startOfDay(long millis) {
        Calendar calendar = dayOf(millis);
        return calendar.getTimeInMillis();
    }

    /** Dernière milliseconde du jour de {@code millis} (23:59:59.999). */
    public static long endOfDay(long millis) {
        Calendar calendar = dayOf(millis);
        calendar.add(Calendar.DAY_OF_YEAR, 1);
        return calendar.getTimeInMillis() - 1;
    }

    public static boolean sameDay(long first, long second) {
        return sameDay(dayOf(first), dayOf(second));
    }

    private static Calendar dayOf(long millis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(millis);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar;
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private static String format(long millis, String pattern) {
        return new SimpleDateFormat(pattern, FR).format(new Date(millis));
    }

    public static String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
