package com.nico.sms2pdf.backup;

import com.nico.sms2pdf.data.SmsRecord;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Écrit une archive ZIP autonome : {@code messages.csv}, un mode d'emploi et,
 * en option, les photos des MMS.
 *
 * Sans photos, l'archive reste légère et son contenu est un simple texte,
 * lisible sans l'application. Avec photos, les images d'origine sont recopiées
 * telles quelles dans le dossier {@code photos} et nommées dans la dernière
 * colonne du CSV.
 */
public final class ArchiveWriter {

    public static final String README_NAME = "LISEZ-MOI.txt";

    private static final String PHOTOS_DIR = "photos/";

    private static final String README =
            "Archive SMS → PDF\n"
            + "=================\n\n"
            + "messages.csv contient un message par ligne, champs séparés par des points-virgules :\n"
            + "kind;address;date;type;body;attachments;photos;files\n\n"
            + "- kind : SMS ou MMS\n"
            + "- date : horodatage en millisecondes\n"
            + "- type : 1 reçu, 2 envoyé (les autres valeurs sont conservées)\n"
            + "- attachments : nombre de pièces jointes du MMS\n"
            + "- photos : nombre de photos du MMS\n"
            + "- files : fichiers du dossier photos, séparés par une espace (vide sans les photos)\n\n"
            + "Les guillemets, points-virgules et retours à la ligne sont échappés comme en CSV.\n"
            + "Les photos sont copiées sans modification ; les vidéos et les autres fichiers ne sont pas inclus.\n\n"
            + "Réimportation : ouvrir SMS → PDF, « Importer une archive », puis « Restaurer ».\n"
            + "Seuls les SMS sont réinsérés dans la base Android ; les MMS et leurs photos sont ignorés.\n";

    private ArchiveWriter() {
    }

    /** Source des photos d'un MMS ; {@code content://mms/part/<id>} sur Android. */
    public interface PhotoSource {
        /** Flux de la photo indiquée, ou null si elle est introuvable. */
        InputStream open(long partId) throws IOException;
    }

    /** Écrit l'archive complète sans photos ; le flux fourni n'est pas fermé. */
    public static int write(OutputStream output, List<SmsRecord> records) throws IOException {
        return write(output, records, false, null);
    }

    /**
     * Écrit l'archive, photos comprises si demandé ; le flux n'est pas fermé.
     *
     * @return nombre de photos réellement écrites
     */
    public static int write(OutputStream output, List<SmsRecord> records,
                            boolean includePhotos, PhotoSource source) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(output, StandardCharsets.UTF_8);
        Map<Long, List<String>> files = includePhotos && source != null
                ? writePhotos(zip, records, source)
                : new HashMap<>();

        zip.putNextEntry(new ZipEntry(ArchiveFile.FILE_NAME));
        Writer writer = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
        ArchiveFile.write(writer, records, files);
        writer.flush();
        zip.closeEntry();

        zip.putNextEntry(new ZipEntry(README_NAME));
        zip.write(README.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();

        zip.finish();
        zip.flush();

        int count = 0;
        for (List<String> names : files.values()) {
            count += names.size();
        }
        return count;
    }

    /** Copie les photos avant le CSV, qui les nomme ensuite. */
    private static Map<Long, List<String>> writePhotos(ZipOutputStream zip, List<SmsRecord> records,
                                                       PhotoSource source) {
        Map<Long, List<String>> files = new HashMap<>();
        int unnamed = 0;
        for (SmsRecord record : records) {
            if (record == null || record.isDraft() || !record.isMms() || record.photoIds.isEmpty()) {
                continue;
            }
            String base = record.id > 0 ? Long.toString(record.id) : "m" + (++unnamed);
            List<String> names = new ArrayList<>();
            int index = 0;
            for (Long partId : record.photoIds) {
                if (partId == null || partId <= 0) {
                    continue;
                }
                index++;
                try {
                    String name = writePhoto(zip, source, partId, base + "_" + index);
                    if (name != null) {
                        names.add(name);
                    }
                } catch (IOException error) {
                    // Une photo illisible ne doit pas priver l'archive des autres.
                }
            }
            if (!names.isEmpty()) {
                files.put(record.id, names);
            }
        }
        return files;
    }

    private static String writePhoto(ZipOutputStream zip, PhotoSource source, long partId, String base)
            throws IOException {
        InputStream opened = source.open(partId);
        if (opened == null) {
            return null;
        }
        try (InputStream input = new BufferedInputStream(opened)) {
            input.mark(16);
            byte[] head = new byte[16];
            int read = readHead(input, head);
            input.reset();
            if (read <= 0) {
                return null;
            }
            String name = PHOTOS_DIR + base + "." + PhotoFormat.extension(head, read);
            // Le ZIP compresse l'image comme le reste de l'archive. Changer de
            // niveau en cours de flux (setLevel pour stocker sans DEFLATE) a
            // produit, sur Android, un messages.csv déclaré compressé mais écrit
            // brut et décalé : illisible par les outils standards.
            zip.putNextEntry(new ZipEntry(name));
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                zip.write(buffer, 0, count);
            }
            zip.closeEntry();
            return name;
        }
    }

    private static int readHead(InputStream input, byte[] head) throws IOException {
        int total = 0;
        while (total < head.length) {
            int read = input.read(head, total, head.length - total);
            if (read == -1) {
                break;
            }
            total += read;
        }
        return total;
    }
}
