package com.nico.sms2pdf.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ConversationIndexerTest {

    private static SmsRecord record(String address, String body, long date, int type) {
        return new SmsRecord(date, address, body, date, type);
    }

    @Test
    public void mergesNumberFormatsAndCountsDirections() {
        List<SmsRecord> newestFirst = Arrays.asList(
                record("+33 6 12 34 56 78", "Salut", 3000, SmsRecord.TYPE_INBOX),
                record("0612345678", "Oui", 2000, SmsRecord.TYPE_SENT),
                record("36123", "Info", 1000, SmsRecord.TYPE_INBOX)
        );

        List<SmsConversation> conversations = ConversationIndexer.build(newestFirst);

        assertEquals(2, conversations.size());
        SmsConversation first = conversations.get(0);
        assertEquals("612345678", first.key);
        assertEquals(2, first.messageCount);
        assertEquals(1, first.receivedCount);
        assertEquals(1, first.sentCount);
        assertEquals("Salut", first.snippet);
        assertEquals(3000, first.lastDate);
        assertEquals(2, first.addresses.size());
        assertTrue(first.addresses.contains("+33 6 12 34 56 78"));
        assertTrue(first.addresses.contains("0612345678"));
    }

    @Test
    public void sortsByMostRecentMessage() {
        List<SmsRecord> newestFirst = Arrays.asList(
                record("111", "ancien", 10, SmsRecord.TYPE_INBOX),
                record("222", "récent", 90, SmsRecord.TYPE_INBOX),
                record("333", "milieu", 50, SmsRecord.TYPE_INBOX)
        );

        List<SmsConversation> conversations = ConversationIndexer.build(newestFirst);

        assertEquals("222", conversations.get(0).key);
        assertEquals("333", conversations.get(1).key);
        assertEquals("111", conversations.get(2).key);
    }

    @Test
    public void keepsAllAddressFormatsSoEveryMessageCanBeQueried() {
        List<SmsRecord> newestFirst = new ArrayList<>();
        newestFirst.add(record("0612345678", "a", 30, SmsRecord.TYPE_INBOX));
        newestFirst.add(record("+33612345678", "b", 20, SmsRecord.TYPE_SENT));

        List<SmsConversation> conversations = ConversationIndexer.build(newestFirst);

        assertEquals(1, conversations.size());
        assertEquals(2, conversations.get(0).addresses.size());
        assertEquals("+33612345678", conversations.get(0).primaryAddress());
    }

    @Test
    public void skipsDraftsAndBlankAddresses() {
        List<SmsRecord> newestFirst = Arrays.asList(
                record("0612345678", "brouillon", 30, SmsRecord.TYPE_DRAFT),
                record("", "sans adresse", 20, SmsRecord.TYPE_INBOX),
                record("0612345678", "vrai", 10, SmsRecord.TYPE_INBOX)
        );

        List<SmsConversation> conversations = ConversationIndexer.build(newestFirst);

        assertEquals(1, conversations.size());
        assertEquals(1, conversations.get(0).messageCount);
        assertEquals("vrai", conversations.get(0).snippet);
    }

    @Test
    public void truncatesLongSnippet() {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            body.append('a');
        }
        SmsConversation conversation = ConversationIndexer.build(
                Arrays.asList(record("0612345678", body.toString(), 1, SmsRecord.TYPE_INBOX))).get(0);

        assertEquals(140, conversation.snippet.length());
        assertTrue(conversation.snippet.endsWith("…"));
    }

    @Test
    public void emptyInputProducesNoConversation() {
        assertTrue(ConversationIndexer.build(new ArrayList<>()).isEmpty());
    }

    @Test
    public void mergesMmsOfTheSameThread() {
        List<SmsRecord> newestFirst = Arrays.asList(
                SmsRecord.mms(2, 651, "+33687583812", "", 4000, SmsRecord.TYPE_INBOX, 2, 2),
                SmsRecord.sms(1, 651, "+33687583812", "Salut", 3000, SmsRecord.TYPE_SENT)
        );

        List<SmsConversation> conversations = ConversationIndexer.build(newestFirst);

        assertEquals(1, conversations.size());
        SmsConversation conversation = conversations.get(0);
        assertEquals(2, conversation.messageCount);
        assertEquals(1, conversation.receivedCount);
        assertEquals(1, conversation.sentCount);
        assertEquals("2 photos", conversation.snippet);
        assertEquals(Arrays.asList(651L), conversation.threadIds);
    }

    @Test
    public void collectsEveryThreadOfAConversation() {
        List<SmsRecord> newestFirst = Arrays.asList(
                SmsRecord.sms(3, 237, "0687583812", "groupe", 3000, SmsRecord.TYPE_INBOX),
                SmsRecord.sms(2, 651, "+33687583812", "simple", 2000, SmsRecord.TYPE_INBOX)
        );

        List<SmsConversation> conversation = ConversationIndexer.build(newestFirst);

        assertEquals(1, conversation.size());
        assertEquals(2, conversation.get(0).threadIds.size());
        assertTrue(conversation.get(0).threadIds.contains(651L));
        assertTrue(conversation.get(0).threadIds.contains(237L));
    }
}
