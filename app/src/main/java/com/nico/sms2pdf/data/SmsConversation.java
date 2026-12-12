package com.nico.sms2pdf.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Résumé d'une conversation, construit à partir des SMS et MMS bruts. */
public final class SmsConversation {

    public final String key;
    public final List<String> addresses;
    /** Fils Android couverts par la conversation (SMS et MMS y sont rattachés). */
    public final List<Long> threadIds;
    public final String name;
    public final String snippet;
    public final long lastDate;
    public final int messageCount;
    public final int receivedCount;
    public final int sentCount;

    public SmsConversation(String key, List<String> addresses, String name, String snippet,
                           long lastDate, int messageCount, int receivedCount, int sentCount) {
        this(key, addresses, null, name, snippet, lastDate, messageCount, receivedCount, sentCount);
    }

    public SmsConversation(String key, List<String> addresses, List<Long> threadIds, String name,
                           String snippet, long lastDate, int messageCount, int receivedCount,
                           int sentCount) {
        this.key = key;
        this.addresses = Collections.unmodifiableList(new ArrayList<>(addresses));
        this.threadIds = threadIds == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(threadIds));
        this.name = name;
        this.snippet = snippet;
        this.lastDate = lastDate;
        this.messageCount = messageCount;
        this.receivedCount = receivedCount;
        this.sentCount = sentCount;
    }

    /** Nom du contact, ou à défaut son numéro. */
    public String displayName() {
        return name != null && !name.trim().isEmpty() ? name.trim() : primaryAddress();
    }

    public String primaryAddress() {
        return addresses.isEmpty() ? "" : addresses.get(0);
    }

    public char initial() {
        String label = displayName();
        for (int i = 0; i < label.length(); i++) {
            char c = label.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                return Character.toUpperCase(c);
            }
        }
        return '#';
    }
}
