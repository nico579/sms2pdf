package com.nico.sms2pdf.backup;

import com.nico.sms2pdf.data.SmsRecord;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Format d'archive des messages SMS et MMS, en texte séparé par des points-virgules.
 *
 * Le fichier commence par une signature de version, puis une ligne d'en-tête et
 * une ligne par message. Les guillemets, points-virgules et retours à la ligne
 * sont échappés comme en CSV (RFC 4180 avec « ; ») : une archive reste lisible
 * et modifiable à la main, sans dépendance à une bibliothèque JSON.
 *
 * Seuls les champs utiles à la reconstitution sont conservés : nature du
 * message, adresse, date, sens, texte, nombre de pièces jointes, et — depuis la
 * version 2 — les fichiers photos rangés dans le dossier {@code photos} du ZIP.
 * Les archives de version 1 restent lisibles.
 */
public final class ArchiveFile {

    public static final String SIGNATURE = "sms2pdf-archive";
    public static final int VERSION = 2;
    public static final String FILE_NAME = "messages.csv";

    private static final char SEPARATOR = ';';
    private static final String HEADER_V1 = "kind;address;date;type;body;attachments;photos";
    private static final String HEADER = HEADER_V1 + ";files";

    private ArchiveFile() {
    }

    /** Écrit la signature, l'en-tête puis chaque message, du plus récent au plus ancien. */
    public static void write(Writer writer, List<SmsRecord> records) throws IOException {
        write(writer, records, java.util.Collections.emptyMap());
    }

    /**
     * Écrit les messages en nommant les photos déjà rangées dans l'archive.
     *
     * @param files noms des fichiers photos par identifiant de MMS, vide quand
     *              les photos ne sont pas incluses
     */
    public static void write(Writer writer, List<SmsRecord> records,
                             Map<Long, List<String>> files) throws IOException {
        writer.write(SIGNATURE);
        writer.write(SEPARATOR);
        writer.write(Integer.toString(VERSION));
        writer.write('\n');
        writer.write(HEADER);
        writer.write('\n');
        for (SmsRecord record : records) {
            if (record == null || record.isDraft()) {
                continue;
            }
            // Un SMS et un MMS peuvent porter le même identifiant numérique :
            // seuls les MMS ont des fichiers, et seuls eux doivent les nommer.
            List<String> own = record.isMms() ? files.get(record.id) : null;
            String[] fields = {
                    record.isMms() ? "MMS" : "SMS",
                    record.address,
                    Long.toString(record.date),
                    Integer.toString(record.type),
                    record.body,
                    Integer.toString(record.attachments),
                    Integer.toString(record.photos),
                    own == null ? "" : join(own)
            };
            for (int i = 0; i < fields.length; i++) {
                if (i > 0) {
                    writer.write(SEPARATOR);
                }
                writeField(writer, fields[i]);
            }
            writer.write('\n');
        }
        writer.flush();
    }

    /** Noms de fichiers séparés par une espace : ils n'en contiennent jamais. */
    private static String join(List<String> names) {
        StringBuilder joined = new StringBuilder();
        for (String name : names) {
            if (name == null || name.isEmpty()) {
                continue;
            }
            if (joined.length() > 0) {
                joined.append(' ');
            }
            joined.append(name);
        }
        return joined.toString();
    }

    /** Relit une archive ; les messages ont un identifiant local nul. */
    public static List<SmsRecord> read(Reader reader) throws IOException {
        BufferedReader input = reader instanceof BufferedReader
                ? (BufferedReader) reader
                : new BufferedReader(reader);
        String signature = input.readLine();
        if (signature == null) {
            throw new IOException("Archive vide");
        }
        List<String> signatureFields = split(signature);
        if (signatureFields.size() != 2 || !SIGNATURE.equals(signatureFields.get(0))) {
            throw new IOException("Ce fichier n'est pas une archive SMS → PDF");
        }
        int version;
        try {
            version = Integer.parseInt(signatureFields.get(1));
        } catch (NumberFormatException error) {
            throw new IOException("Version d'archive illisible");
        }
        if (version > VERSION) {
            throw new IOException("Archive créée par une version plus récente");
        }
        String header = input.readLine();
        String expected = version >= 2 ? HEADER : HEADER_V1;
        if (header == null || !expected.equals(header.trim())) {
            throw new IOException("En-tête d'archive inattendu");
        }
        int fieldCount = version >= 2 ? 8 : 7;

        List<SmsRecord> records = new ArrayList<>();
        String line;
        while ((line = readRecord(input)) != null) {
            if (line.trim().isEmpty()) {
                continue;
            }
            List<String> fields = split(line);
            if (fields.size() != fieldCount) {
                throw new IOException("Ligne d'archive incomplète : " + line);
            }
            records.add(toRecord(fields));
        }
        return records;
    }

    /**
     * Lit un enregistrement CSV complet : un texte entre guillemets peut
     * contenir des retours à la ligne, contrairement à {@link BufferedReader#readLine()}.
     */
    private static String readRecord(BufferedReader input) throws IOException {
        StringBuilder record = new StringBuilder();
        boolean quoted = false;
        int read;
        while ((read = input.read()) != -1) {
            char c = (char) read;
            if (c == '"') {
                // Un guillemet doublé bascule deux fois : la parité reste juste.
                quoted = !quoted;
                record.append(c);
            } else if (!quoted && c == '\n') {
                return record.toString();
            } else if (!quoted && c == '\r') {
                // Fin de ligne Windows : le saut est ignoré.
            } else {
                record.append(c);
            }
        }
        return record.length() == 0 ? null : record.toString();
    }

    private static SmsRecord toRecord(List<String> fields) throws IOException {
        String kind = fields.get(0);
        String address = fields.get(1);
        long date;
        int type;
        int attachments;
        int photos;
        try {
            date = Long.parseLong(fields.get(2));
            type = Integer.parseInt(fields.get(3));
            attachments = Integer.parseInt(fields.get(5));
            photos = Integer.parseInt(fields.get(6));
        } catch (NumberFormatException error) {
            throw new IOException("Champ numérique illisible dans l'archive");
        }
        String body = fields.get(4);
        if ("SMS".equals(kind)) {
            return SmsRecord.sms(0L, 0L, address, body, date, type);
        }
        if ("MMS".equals(kind)) {
            return SmsRecord.mms(0L, 0L, address, body, date, type, attachments, photos);
        }
        throw new IOException("Type de message inconnu : " + kind);
    }

    private static void writeField(Writer writer, String value) throws IOException {
        String text = value == null ? "" : value;
        boolean quote = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == SEPARATOR || c == '"' || c == '\n' || c == '\r') {
                quote = true;
                break;
            }
        }
        if (!quote) {
            writer.write(text);
            return;
        }
        writer.write('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                writer.write('"');
            }
            writer.write(c);
        }
        writer.write('"');
    }

    /** Découpe une ligne CSV en respectant les guillemets doublés. */
    static List<String> split(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"' && field.length() == 0) {
                quoted = true;
            } else if (c == SEPARATOR) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        fields.add(field.toString());
        return fields;
    }
}
