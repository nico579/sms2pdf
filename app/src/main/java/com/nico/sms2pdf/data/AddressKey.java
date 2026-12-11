package com.nico.sms2pdf.data;

/**
 * Clés de rapprochement entre les différentes écritures d'un même numéro.
 *
 * Un fil SMS peut contenir « +33 6 12 34 56 78 », « 0612345678 » et
 * « 06 12 34 56 78 » selon l'expéditeur. Retirer l'indicatif français ou le
 * zéro initial les réunit sans confondre deux numéros étrangers distincts.
 */
public final class AddressKey {

    private AddressKey() {
    }

    public static String digits(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '0' && c <= '9') {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Clé stable utilisée pour regrouper les messages d'un même correspondant. */
    public static String groupKey(String address) {
        String digits = digits(address);
        if (digits.isEmpty()) {
            return address == null ? "" : address.trim().toLowerCase(java.util.Locale.ROOT);
        }
        // Écritures françaises : +33 6 12 34 56 78 et 06 12 34 56 78 donnent
        // tous deux 612345678. Les autres numéros gardent tous leurs chiffres,
        // pour ne pas confondre deux abonnés qui ne diffèrent que du premier.
        if (digits.length() == 11 && digits.startsWith("33")) {
            return digits.substring(2);
        }
        if (digits.length() == 10 && digits.startsWith("0")) {
            return digits.substring(1);
        }
        return digits;
    }

    /** Vrai si l'adresse contient la suite de chiffres recherchée. */
    public static boolean digitsContain(String address, String queryDigits) {
        if (queryDigits == null || queryDigits.isEmpty()) {
            return false;
        }
        return digits(address).contains(queryDigits);
    }
}
