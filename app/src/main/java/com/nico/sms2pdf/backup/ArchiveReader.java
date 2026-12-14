package com.nico.sms2pdf.backup;

import com.nico.sms2pdf.data.SmsRecord;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;

/**
 * Relit une archive créée par {@link ArchiveWriter}.
 *
 * Le ZIP est reconnu à sa signature ; un simple {@code messages.csv} est aussi
 * accepté, pour une archive extraite ou modifiée à la main. La taille
 * décompressée est bornée afin de refuser un fichier piégé.
 */
public final class ArchiveReader {

    /** 16 Mo de texte couvrent largement des dizaines de milliers de messages. */
    private static final int MAX_TEXT_BYTES = 16 * 1024 * 1024;

    private ArchiveReader() {
    }

    public static List<SmsRecord> read(InputStream raw) throws IOException {
        BufferedInputStream input = raw instanceof BufferedInputStream
                ? (BufferedInputStream) raw
                : new BufferedInputStream(raw);
        input.mark(2);
        int first = input.read();
        int second = input.read();
        input.reset();

        if (first == 'P' && second == 'K') {
            return readZip(input);
        }
        return readCsv(readText(input));
    }

    private static List<SmsRecord> readZip(InputStream input) throws IOException {
        ZipInputStream zip = new ZipInputStream(input, StandardCharsets.UTF_8);
        try {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if (name.endsWith(ArchiveFile.FILE_NAME)
                        || (name.toLowerCase(java.util.Locale.ROOT).endsWith(".csv"))) {
                    return readCsv(readText(zip));
                }
            }
        } catch (ZipException error) {
            throw new IOException("Ce fichier n'est pas une archive ZIP lisible", error);
        }
        throw new IOException("L'archive ne contient aucun fichier " + ArchiveFile.FILE_NAME);
    }

    private static List<SmsRecord> readCsv(String text) throws IOException {
        String content = text.startsWith("\uFEFF") ? text.substring(1) : text;
        return ArchiveFile.read(new StringReader(content));
    }

    private static String readText(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(chunk)) != -1) {
            total += read;
            if (total > MAX_TEXT_BYTES) {
                throw new IOException("Archive trop volumineuse");
            }
            buffer.write(chunk, 0, read);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
}
