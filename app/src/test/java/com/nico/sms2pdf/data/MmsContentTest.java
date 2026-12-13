package com.nico.sms2pdf.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class MmsContentTest {

    @Test
    public void convertsSecondsToMillis() {
        assertEquals(1_795_595_964_000L, MmsContent.toMillis(1_795_595_964L));
    }

    @Test
    public void keepsDatesAlreadyInMillis() {
        assertEquals(1_795_595_964_000L, MmsContent.toMillis(1_795_595_964_000L));
    }

    @Test
    public void ignoresMissingDate() {
        assertEquals(0L, MmsContent.toMillis(0L));
        assertEquals(0L, MmsContent.toMillis(-5L));
    }

    @Test
    public void extractsTextAndCountsAttachments() {
        List<MmsContent.Part> parts = Arrays.asList(
                new MmsContent.Part("application/smil", "<smil/>"),
                new MmsContent.Part("text/plain", "Coucou"),
                new MmsContent.Part("image/jpeg", null),
                new MmsContent.Part("image/png", null),
                new MmsContent.Part("video/mp4", null)
        );

        MmsContent.Content content = MmsContent.content(parts);

        assertEquals("Coucou", content.text);
        assertEquals(3, content.attachments);
        assertEquals(2, content.photos);
    }

    @Test
    public void joinsSeveralTextParts() {
        MmsContent.Content content = MmsContent.content(Arrays.asList(
                new MmsContent.Part("text/plain", "Première ligne"),
                new MmsContent.Part("text/plain", "Seconde ligne")
        ));

        assertEquals("Première ligne\nSeconde ligne", content.text);
        assertEquals(0, content.attachments);
    }

    @Test
    public void ignoresBlankTextAndSmil() {
        MmsContent.Content content = MmsContent.content(Arrays.asList(
                new MmsContent.Part("text/plain", "   "),
                new MmsContent.Part("application/smil", "<smil/>")
        ));

        assertEquals("", content.text);
        assertEquals(0, content.attachments);
    }

    @Test
    public void keepsPhotoOnlyMessageAsAttachment() {
        MmsContent.Content content = MmsContent.content(Collections.singletonList(
                new MmsContent.Part("image/jpeg", null)));

        assertTrue(content.text.isEmpty());
        assertEquals(1, content.attachments);
        assertEquals(1, content.photos);
        assertTrue(content.photoIds.isEmpty());
    }

    @Test
    public void collectsPhotoPartIdsInOrder() {
        MmsContent.Content content = MmsContent.content(Arrays.asList(
                new MmsContent.Part(11L, "text/plain", "Vacances"),
                new MmsContent.Part(12L, "image/jpeg", null),
                new MmsContent.Part(13L, "video/mp4", null),
                new MmsContent.Part(14L, "image/png", null)
        ));

        assertEquals(2, content.photos);
        assertEquals(2, content.photoIds.size());
        assertEquals(Long.valueOf(12L), content.photoIds.get(0));
        assertEquals(Long.valueOf(14L), content.photoIds.get(1));
    }

    @Test
    public void ignoresPhotoIdsWithoutIdentifier() {
        MmsContent.Content content = MmsContent.content(Collections.singletonList(
                new MmsContent.Part("image/jpeg", null)));

        assertEquals(1, content.photos);
        assertTrue(content.photoIds.isEmpty());
    }

    @Test
    public void receivedMessageUsesSender() {
        String address = MmsContent.pickAddress(Arrays.asList(
                new MmsContent.Address("+33687583812", MmsContent.ADDRESS_FROM),
                new MmsContent.Address("+33600000000", MmsContent.ADDRESS_TO)
        ), SmsRecord.TYPE_INBOX);

        assertEquals("+33687583812", address);
    }

    @Test
    public void sentMessageUsesRecipient() {
        String address = MmsContent.pickAddress(Arrays.asList(
                new MmsContent.Address(MmsContent.INSERT_ADDRESS_TOKEN, MmsContent.ADDRESS_FROM),
                new MmsContent.Address("+33687583812", MmsContent.ADDRESS_TO)
        ), SmsRecord.TYPE_SENT);

        assertEquals("+33687583812", address);
    }

    @Test
    public void fallsBackOnTheOtherAddressType() {
        String address = MmsContent.pickAddress(Collections.singletonList(
                new MmsContent.Address("+33687583812", MmsContent.ADDRESS_FROM)
        ), SmsRecord.TYPE_SENT);

        assertEquals("+33687583812", address);
    }

    @Test
    public void ignoresInsertAddressTokenAndEmptyRows() {
        assertEquals("", MmsContent.pickAddress(Collections.singletonList(
                new MmsContent.Address(MmsContent.INSERT_ADDRESS_TOKEN, MmsContent.ADDRESS_FROM)
        ), SmsRecord.TYPE_INBOX));
        assertEquals("", MmsContent.pickAddress(Collections.emptyList(), SmsRecord.TYPE_INBOX));
        assertEquals("", MmsContent.pickAddress(null, SmsRecord.TYPE_INBOX));
    }
}
