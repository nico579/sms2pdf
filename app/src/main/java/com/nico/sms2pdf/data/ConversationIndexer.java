package com.nico.sms2pdf.data;

import com.nico.sms2pdf.util.Attachments;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Regroupe une liste de messages (du plus récent au plus ancien) par correspondant. */
public final class ConversationIndexer {

    private ConversationIndexer() {
    }

    public static List<SmsConversation> build(List<SmsRecord> newestFirst) {
        Map<String, Builder> builders = new LinkedHashMap<>();
        for (SmsRecord record : newestFirst) {
            if (record == null || record.isDraft() || record.address.trim().isEmpty()) {
                continue;
            }
            String key = AddressKey.groupKey(record.address);
            if (key.isEmpty()) {
                continue;
            }
            Builder builder = builders.get(key);
            if (builder == null) {
                builder = new Builder(key);
                builders.put(key, builder);
            }
            builder.add(record);
        }

        List<SmsConversation> result = new ArrayList<>(builders.size());
        for (Builder builder : builders.values()) {
            result.add(builder.build());
        }
        result.sort(Comparator.comparingLong((SmsConversation c) -> c.lastDate).reversed()
                .thenComparing(SmsConversation::displayName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    private static final class Builder {
        private final String key;
        private final Set<String> addresses = new LinkedHashSet<>();
        private final Set<Long> threadIds = new LinkedHashSet<>();
        private String snippet = "";
        private long lastDate = Long.MIN_VALUE;
        private int total;
        private int received;
        private int sent;

        Builder(String key) {
            this.key = key;
        }

        void add(SmsRecord record) {
            addresses.add(record.address);
            if (record.threadId > 0) {
                threadIds.add(record.threadId);
            }
            total++;
            if (record.isOutgoing()) {
                sent++;
            } else {
                received++;
            }
            if (record.date >= lastDate) {
                lastDate = record.date;
                snippet = snippetOf(record);
            }
        }

        SmsConversation build() {
            // Toutes les écritures rencontrées sont conservées : la requête de
            // messages doit interroger chaque format exact stocké par Android.
            List<String> ordered = new ArrayList<>(addresses);
            ordered.sort((a, b) -> {
                int byLength = Integer.compare(b.length(), a.length());
                return byLength != 0 ? byLength : a.compareTo(b);
            });
            return new SmsConversation(key, ordered, new ArrayList<>(threadIds), null, snippet,
                    lastDate, total, received, sent);
        }

        private static String snippetOf(SmsRecord record) {
            if (record.body.trim().isEmpty() && record.hasAttachments()) {
                String label = Attachments.label(record.attachments, record.photos);
                return label == null ? "" : label;
            }
            return snippetOf(record.body);
        }

        static String snippetOf(String body) {
            String flat = body.replaceAll("\\s+", " ").trim();
            if (flat.length() > 140) {
                return flat.substring(0, 139) + "…";
            }
            return flat;
        }
    }
}
