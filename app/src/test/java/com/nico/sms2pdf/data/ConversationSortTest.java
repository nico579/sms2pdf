package com.nico.sms2pdf.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ConversationSortTest {

    private static SmsConversation conversation(String name, String address, long lastDate, int count) {
        return new SmsConversation(address, Arrays.asList(address), name, "…", lastDate,
                count, count, 0);
    }

    private static List<String> names(List<SmsConversation> conversations) {
        List<String> out = new ArrayList<>();
        for (SmsConversation conversation : conversations) {
            out.add(conversation.displayName());
        }
        return out;
    }

    private static List<SmsConversation> sample() {
        return new ArrayList<>(Arrays.asList(
                conversation("Zoé", "+33600000003", 1000, 5),
                conversation("Alice", "+33600000001", 3000, 40),
                conversation("Bruno", "+33600000002", 2000, 5)
        ));
    }

    @Test
    public void defaultOrderIsMessageCount() {
        assertEquals(ConversationSort.Order.MESSAGES, ConversationSort.DEFAULT);
    }

    @Test
    public void sortsByMessageCountDescending() {
        List<SmsConversation> conversations = sample();

        ConversationSort.sort(conversations, ConversationSort.Order.MESSAGES);

        assertEquals(Arrays.asList("Alice", "Bruno", "Zoé"), names(conversations));
    }

    @Test
    public void sortsByMostRecentFirst() {
        List<SmsConversation> conversations = sample();

        ConversationSort.sort(conversations, ConversationSort.Order.RECENT);

        assertEquals(Arrays.asList("Alice", "Bruno", "Zoé"), names(conversations));
    }

    @Test
    public void sortsByNameFromAToZ() {
        List<SmsConversation> conversations = sample();

        ConversationSort.sort(conversations, ConversationSort.Order.NAME);

        assertEquals(Arrays.asList("Alice", "Bruno", "Zoé"), names(conversations));
    }

    @Test
    public void nameSortIgnoresCaseAndAccentsFreeOrder() {
        List<SmsConversation> conversations = new ArrayList<>(Arrays.asList(
                conversation("zoe", "+33600000003", 1000, 1),
                conversation("Alice", "+33600000001", 1000, 1),
                conversation("bruno", "+33600000002", 1000, 1)
        ));

        ConversationSort.sort(conversations, ConversationSort.Order.NAME);

        assertEquals(Arrays.asList("Alice", "bruno", "zoe"), names(conversations));
    }

    @Test
    public void equalCountsFallBackToMostRecent() {
        List<SmsConversation> conversations = new ArrayList<>(Arrays.asList(
                conversation("Ancien", "+33600000001", 1000, 7),
                conversation("Récent", "+33600000002", 5000, 7)
        ));

        ConversationSort.sort(conversations, ConversationSort.Order.MESSAGES);

        assertEquals(Arrays.asList("Récent", "Ancien"), names(conversations));
    }

    @Test
    public void nullOrderFallsBackToDefault() {
        List<SmsConversation> conversations = sample();

        ConversationSort.sort(conversations, null);

        assertEquals(Arrays.asList("Alice", "Bruno", "Zoé"), names(conversations));
    }

    @Test
    public void fromKeyReadsStoredPreference() {
        assertEquals(ConversationSort.Order.RECENT, ConversationSort.fromKey("RECENT"));
        assertEquals(ConversationSort.Order.NAME, ConversationSort.fromKey(" name "));
        assertEquals(ConversationSort.Order.MESSAGES, ConversationSort.fromKey("messages"));
        assertEquals(ConversationSort.Order.MESSAGES, ConversationSort.fromKey(null));
        assertEquals(ConversationSort.Order.MESSAGES, ConversationSort.fromKey("inconnu"));
    }

    @Test
    public void describeUsesEnumName() {
        assertEquals("recent", ConversationSort.describe(ConversationSort.Order.RECENT));
        assertEquals("messages", ConversationSort.describe(null));
    }

    @Test
    public void keepsSingleOrEmptyListUnchanged() {
        List<SmsConversation> single = new ArrayList<>(Arrays.asList(
                conversation("Seule", "+33600000001", 1000, 1)));
        ConversationSort.sort(single, ConversationSort.Order.NAME);
        assertEquals(1, single.size());

        List<SmsConversation> empty = new ArrayList<>();
        ConversationSort.sort(empty, ConversationSort.Order.NAME);
        assertEquals(0, empty.size());

        ConversationSort.sort(null, ConversationSort.Order.NAME);
    }
}
