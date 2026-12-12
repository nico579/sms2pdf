package com.nico.sms2pdf.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class AttachmentsTest {

    @Test
    public void noAttachmentHasNoLabel() {
        assertNull(Attachments.label(0, 0));
        assertNull(Attachments.label(-1, 0));
    }

    @Test
    public void countsPhotos() {
        assertEquals("1 photo", Attachments.label(1, 1));
        assertEquals("2 photos", Attachments.label(2, 2));
    }

    @Test
    public void countsOtherFiles() {
        assertEquals("1 pièce jointe", Attachments.label(1, 0));
        assertEquals("3 pièces jointes", Attachments.label(3, 0));
        assertEquals("2 pièces jointes", Attachments.label(2, 1));
    }

    @Test
    public void displaysPhotoAloneWhenThereIsNoText() {
        assertEquals("1 photo", Attachments.display("", 1, 1));
        assertEquals("2 photos", Attachments.display("   ", 2, 2));
    }

    @Test
    public void appendsLabelAfterText() {
        assertEquals("Bonjour\n1 pièce jointe", Attachments.display("Bonjour", 1, 0));
        assertEquals("Coucou\n1 photo", Attachments.display("  Coucou  ", 1, 1));
    }

    @Test
    public void keepsPlainTextUnchanged() {
        assertEquals("Salut", Attachments.display("Salut", 0, 0));
    }

    @Test
    public void marksEmptyMessage() {
        assertEquals("—", Attachments.display("", 0, 0));
        assertEquals("—", Attachments.display(null, 0, 0));
    }
}
