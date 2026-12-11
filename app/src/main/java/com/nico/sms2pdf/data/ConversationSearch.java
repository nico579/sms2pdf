package com.nico.sms2pdf.data;

import java.util.Locale;

/** Filtrage local de la liste des conversations. */
public final class ConversationSearch {

    private ConversationSearch() {
    }

    public static boolean matches(SmsConversation conversation, String query) {
        if (query == null) {
            return true;
        }
        String needle = query.trim().toLowerCase(Locale.FRENCH);
        if (needle.isEmpty()) {
            return true;
        }
        String name = conversation.displayName().toLowerCase(Locale.FRENCH);
        if (name.contains(needle)) {
            return true;
        }
        if (conversation.snippet.toLowerCase(Locale.FRENCH).contains(needle)) {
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
}
