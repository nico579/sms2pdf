package com.nico.sms2pdf.data;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class ConversationSearchTest {

    private static SmsConversation conversation() {
        return new SmsConversation("612345678",
                Arrays.asList("+33 6 12 34 56 78", "0612345678"),
                "Maman", "On passe à table ?", 1000, 3, 2, 1);
    }

    @Test
    public void blankQueryMatchesEverything() {
        assertTrue(ConversationSearch.matches(conversation(), ""));
        assertTrue(ConversationSearch.matches(conversation(), "   "));
        assertTrue(ConversationSearch.matches(conversation(), null));
    }

    @Test
    public void matchesNameIgnoringCase() {
        assertTrue(ConversationSearch.matches(conversation(), "MAM"));
        assertTrue(ConversationSearch.matches(conversation(), "maman"));
    }

    @Test
    public void matchesSnippet() {
        assertTrue(ConversationSearch.matches(conversation(), "table"));
    }

    @Test
    public void matchesPartialPhoneNumber() {
        assertTrue(ConversationSearch.matches(conversation(), "6123"));
        assertTrue(ConversationSearch.matches(conversation(), "06 12 34"));
    }

    @Test
    public void rejectsUnrelatedQuery() {
        assertFalse(ConversationSearch.matches(conversation(), "papa"));
        assertFalse(ConversationSearch.matches(conversation(), "9999"));
    }
}
