package com.nico.sms2pdf.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.nico.sms2pdf.data.SmsRecord;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class ArchiveWriterTest {

    @Test
    public void writesReadableZip() throws IOException {
        List<SmsRecord> source = Arrays.asList(
                SmsRecord.sms(1L, 1L, "+33612345678", "Salut ; \"toi\"\nà demain", 1000L,
                        SmsRecord.TYPE_INBOX),
                SmsRecord.mms(2L, 1L, "0612345678", "Vacances", 2000L,
                        SmsRecord.TYPE_SENT, 2, 1));

        byte[] zip = toZip(source);

        assertTrue("signature ZIP", zip.length > 2 && zip[0] == 'P' && zip[1] == 'K');
        assertTrue(entryNames(zip).contains(ArchiveFile.FILE_NAME));
        assertTrue(entryNames(zip).contains(ArchiveWriter.README_NAME));

        List<SmsRecord> parsed = ArchiveReader.read(new ByteArrayInputStream(zip));
        assertEquals(2, parsed.size());
        assertEquals("Salut ; \"toi\"\nà demain", parsed.get(0).body);
        assertEquals(SmsRecord.KIND_MMS, parsed.get(1).kind);
        assertEquals(2, parsed.get(1).attachments);
        assertEquals(1, parsed.get(1).photos);
    }

    @Test
    public void readsPlainCsvWithoutZip() throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        ArchiveFile.write(new java.io.OutputStreamWriter(buffer, StandardCharsets.UTF_8),
                Arrays.asList(SmsRecord.sms(1L, 1L, "06", "Bonjour", 1000L, SmsRecord.TYPE_INBOX)));

        List<SmsRecord> parsed = ArchiveReader.read(new ByteArrayInputStream(buffer.toByteArray()));

        assertEquals(1, parsed.size());
        assertEquals("Bonjour", parsed.get(0).body);
    }

    @Test
    public void toleratesUtf8Bom() throws IOException {
        String csv = "\uFEFFsms2pdf-archive;1\n"
                + "kind;address;date;type;body;attachments;photos\n"
                + "SMS;06;1000;1;Bonjour;0;0\n";

        List<SmsRecord> parsed = ArchiveReader.read(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));

        assertEquals(1, parsed.size());
    }

    @Test
    public void rejectsZipWithoutMessagesFile() throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(buffer);
        zip.putNextEntry(new ZipEntry("photos.jpg"));
        zip.write(new byte[]{1, 2, 3});
        zip.closeEntry();
        zip.finish();

        assertFails(buffer.toByteArray());
    }

    @Test
    public void rejectsGarbage() {
        assertFails("ceci n'est pas une archive\n".getBytes(StandardCharsets.UTF_8));
    }

    private static void assertFails(byte[] content) {
        try (InputStream input = new ByteArrayInputStream(content)) {
            ArchiveReader.read(input);
            fail("Le fichier aurait dû être refusé");
        } catch (IOException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    private static byte[] toZip(List<SmsRecord> records) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        ArchiveWriter.write(buffer, records);
        return buffer.toByteArray();
    }

    private static java.util.List<String> entryNames(byte[] zip) throws IOException {
        java.util.List<String> names = new java.util.ArrayList<>();
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                names.add(entry.getName());
            }
        }
        return names;
    }
}
