package com.nico.sms2pdf.backup;

import com.nico.sms2pdf.data.SmsRecord;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Écrit une archive ZIP autonome : {@code messages.csv} et un mode d'emploi.
 *
 * Aucune photo ni pièce jointe n'est incluse : l'archive reste légère et son
 * contenu est un simple texte, lisible sans l'application.
 */
public final class ArchiveWriter {

    public static final String README_NAME = "LISEZ-MOI.txt";

    private static final String README =
            "Archive SMS → PDF\n"
            + "=================\n\n"
            + "messages.csv contient un message par ligne, champs séparés par des points-virgules :\n"
            + "kind;address;date;type;body;attachments;photos\n\n"
            + "- kind : SMS ou MMS\n"
            + "- date : horodatage en millisecondes\n"
            + "- type : 1 reçu, 2 envoyé (les autres valeurs sont conservées)\n"
            + "- attachments : nombre de pièces jointes du MMS\n"
            + "- photos : nombre de photos du MMS\n\n"
            + "Les guillemets, points-virgules et retours à la ligne sont échappés comme en CSV.\n"
            + "Les photos et autres pièces jointes ne sont pas incluses dans cette archive.\n\n"
            + "Réimportation : ouvrir SMS → PDF, « Importer une archive », puis « Restaurer ».\n"
            + "Seuls les SMS sont réinsérés dans la base Android ; les MMS sont ignorés.\n";

    private ArchiveWriter() {
    }

    /** Écrit l'archive complète ; le flux fourni n'est pas fermé. */
    public static void write(OutputStream output, List<SmsRecord> records) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(output, StandardCharsets.UTF_8);
        zip.putNextEntry(new ZipEntry(ArchiveFile.FILE_NAME));
        Writer writer = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
        ArchiveFile.write(writer, records);
        writer.flush();
        zip.closeEntry();

        zip.putNextEntry(new ZipEntry(README_NAME));
        zip.write(README.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();

        zip.finish();
        zip.flush();
    }
}
