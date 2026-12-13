package com.nico.sms2pdf.data;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Filtrage local de la liste des conversations.
 *
 * La comparaison ignore les accents : « Élodie » doit retrouver « elodie »,
 * comme le fait la saisie avec correction automatique du clavier.
 */
public final class ConversationSearch {

    private ConversationSearch() {
    }

    public static boolean matches(SmsConversation conversation, String query) {
        if (query == null) {
            return true;
        }
        String needle = normalize(query);
        if (needle.isEmpty()) {
            return true;
        }
        if (normalize(conversation.displayName()).contains(needle)) {
            return true;
        }
        if (normalize(conversation.snippet).contains(needle)) {
            return true;
        }
        String digits = AddressKey.digits(needle);
        if (!digits.isEmpty()) {
            for (String address : conversation.addresses) {
                if (AddressKey.digitsContain(address, digits)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Minuscules sans accents ni ponctuation, pour une comparaison tolérante. */
    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD);
        String withoutMarks = decomposed.replaceAll("\\p{M}+", "");
        return withoutMarks.toLowerCase(Locale.FRENCH)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim();
    }
}
