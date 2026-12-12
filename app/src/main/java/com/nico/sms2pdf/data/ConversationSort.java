package com.nico.sms2pdf.data;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Ordres d'affichage de la liste des conversations. Logique pure, testée en JVM.
 *
 * Le tri ne modifie pas les données : il ne fait que réordonner la liste déjà
 * construite par {@link ConversationIndexer}.
 */
public final class ConversationSort {

    /** Critères proposés dans le menu de tri. */
    public enum Order {
        /** Nombre de messages décroissant (ordre par défaut). */
        MESSAGES,
        /** Dernier message le plus récent d'abord. */
        RECENT,
        /** Nom du contact, de A à Z. */
        NAME
    }

    public static final Order DEFAULT = Order.MESSAGES;

    private ConversationSort() {
    }

    /** Retrouve un critère depuis la valeur enregistrée dans les préférences. */
    public static Order fromKey(String key) {
        if (key != null) {
            for (Order order : Order.values()) {
                if (order.name().equalsIgnoreCase(key.trim())) {
                    return order;
                }
            }
        }
        return DEFAULT;
    }

    /** Réordonne la liste sur place. */
    public static void sort(List<SmsConversation> conversations, Order order) {
        if (conversations == null || conversations.size() < 2) {
            return;
        }
        conversations.sort(comparator(order));
    }

    public static Comparator<SmsConversation> comparator(Order order) {
        Comparator<SmsConversation> byName = (a, b) ->
                a.displayName().compareToIgnoreCase(b.displayName());
        Comparator<SmsConversation> byRecent = Comparator
                .comparingLong((SmsConversation conversation) -> conversation.lastDate)
                .reversed();
        Comparator<SmsConversation> byCount = Comparator
                .comparingInt((SmsConversation conversation) -> conversation.messageCount)
                .reversed();

        if (order == null) {
            order = DEFAULT;
        }
        switch (order) {
            case NAME:
                return byName.thenComparing(byRecent);
            case RECENT:
                return byRecent.thenComparing(byName);
            case MESSAGES:
            default:
                // À volume égal, le fil le plus récent passe devant.
                return byCount.thenComparing(byRecent).thenComparing(byName);
        }
    }

    /** Libellé technique du critère, pour les traces et les tests. */
    public static String describe(Order order) {
        return (order == null ? DEFAULT : order).name().toLowerCase(Locale.ROOT);
    }
}
