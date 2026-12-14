package com.nico.sms2pdf.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.nico.sms2pdf.data.SmsRecord;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.List;

public class ArchiveFileTest {

    @Test
    public void roundTripsSmsAndMmsWithAwkwardText() {
        List<SmsRecord> source = Arrays.asList(
                SmsRecord.sms(4L, 651L, "+33612345678", "Salut ; \"toi\"\nà demain", 1700000000000L,
                        SmsRecord.TYPE_INBOX),
                SmsRecord.mms(5L, 651L, "+33612345678", "Vacances", 1700000001000L,
                        SmsRecord.TYPE_SENT, 3, 2)
        );

        List<SmsRecord> parsed = roundTrip(source);

        assertEquals(2, parsed.size());
        SmsRecord first = parsed.get(0);
        assertEquals("+33612345678", first.address);
        assertEquals("Salut ; \"toi\"\nà demain", first.body);
        assertEquals(1700000000000L, first.date);
        assertEquals(SmsRecord.TYPE_INBOX, first.type);
        assertEquals(SmsRecord.KIND_SMS, first.kind);

        SmsRecord second = parsed.get(1);
        assertEquals(SmsRecord.KIND_MMS, second.kind);
        assertEquals("Vacances", second.body);
        assertEquals(3, second.attachments);
        assertEquals(2, second.photos);
        assertEquals(SmsRecord.TYPE_SENT, second.type);
    }

    @Test
    public void keepsEmptyBody() {
        List<SmsRecord> parsed = roundTrip(Arrays.asList(
                SmsRecord.mms(1L, 1L, "+33600000000", "", 1000L, SmsRecord.TYPE_INBOX, 1, 1)));

        assertEquals(1, parsed.size());
        assertEquals("", parsed.get(0).body);
        assertTrue(parsed.get(0).photoIds.isEmpty());
    }

    @Test
    public void skipsDraftsOnWrite() {
        List<SmsRecord> parsed = roundTrip(Arrays.asList(
                SmsRecord.sms(1L, 1L, "06", "brouillon", 1000L, SmsRecord.TYPE_DRAFT),
                SmsRecord.sms(2L, 1L, "06", "vrai", 2000L, SmsRecord.TYPE_INBOX)));

        assertEquals(1, parsed.size());
        assertEquals("vrai", parsed.get(0).body);
    }

    @Test
    public void rejectsForeignFile() {
        assertFails("Bonjour\n");
        assertFails("sms2pdf-archive;1\nkind;address;date;type;body;attachments;photos\nSMS;06;1;1\n");
        assertFails("sms2pdf-archive;99\nkind;address;date;type;body;attachments;photos\n");
        assertFails("sms2pdf-archive;1\nkind;address;date;type;body;attachments;photos\n"
                + "MAIL;06;1;1;texte;0;0\n");
    }

    private static void assertFails(String content) {
        try {
            ArchiveFile.read(new StringReader(content));
            fail("L'archive aurait dû être refusée");
        } catch (IOException expected) {
            // attendu
        }
    }

    private static List<SmsRecord> roundTrip(List<SmsRecord> source) {
        try {
            StringWriter writer = new StringWriter();
            ArchiveFile.write(writer, source);
            return ArchiveFile.read(new StringReader(writer.toString()));
        } catch (IOException error) {
            throw new AssertionError(error);
        }
    }
}
