package com.nico.sms2pdf.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Interprétation d'un MMS à partir de ses parties et de ses adresses.
 *
 * Logique pure, sans Android ni curseur : les tests JVM couvrent la conversion
 * de date (le fournisseur MMS stocke des secondes), l'extraction du texte, le
 * comptage des pièces jointes et le choix du correspondant.
 */
public final class MmsContent {

    /** Partie de structure WAP : ni texte affichable, ni pièce jointe. */
    public static final String CONTENT_SMIL = "application/smil";

    /** Adresses d'un MMS : 137 = expéditeur, 151 = destinataire. */
    public static final int ADDRESS_FROM = 137;
    public static final int ADDRESS_TO = 151;

    /** Valeur posée par Android à la place de l'expéditeur d'un MMS envoyé. */
    public static final String INSERT_ADDRESS_TOKEN = "insert-address-token";

    /**
     * Au-delà de cette valeur, la date est déjà en millisecondes. En dessous,
     * elle est en secondes (le fournisseur MMS d'Android n'utilise pas la même
     * unité que celui des SMS).
     */
    private static final long MILLIS_LIMIT = 100_000_000_000L;

    private MmsContent() {
    }

    public static final class Part {
        /** Identifiant de la partie, pour la relire depuis content://mms/part. */
        public final long id;
        public final String contentType;
        public final String text;

        public Part(String contentType, String text) {
            this(0L, contentType, text);
        }

        public Part(long id, String contentType, String text) {
            this.id = id;
            this.contentType = contentType == null ? "" : contentType;
            this.text = text == null ? "" : text;
        }
    }

    public static final class Content {
        public final String text;
        public final int attachments;
        public final int photos;
        /** Parties image, dans l'ordre du message, pour l'option « photos ». */
        public final List<Long> photoIds;

        Content(String text, int attachments, int photos, List<Long> photoIds) {
            this.text = text;
            this.attachments = attachments;
            this.photos = photos;
            this.photoIds = Collections.unmodifiableList(new ArrayList<>(photoIds));
        }
    }

    public static final class Address {
        public final String value;
        public final int type;

        public Address(String value, int type) {
            this.value = value == null ? "" : value;
            this.type = type;
        }
    }

    /** Convertit une date MMS en millisecondes depuis l'époque Unix. */
    public static long toMillis(long rawDate) {
        if (rawDate <= 0L) {
            return 0L;
        }
        return rawDate < MILLIS_LIMIT ? rawDate * 1000L : rawDate;
    }

    /** Texte lisible et pièces jointes d'un MMS. */
    public static Content content(List<Part> parts) {
        StringBuilder text = new StringBuilder();
        List<Long> photoIds = new ArrayList<>();
        int attachments = 0;
        int photos = 0;
        if (parts != null) {
            for (Part part : parts) {
                if (part == null) {
                    continue;
                }
                String type = part.contentType.trim().toLowerCase(Locale.ROOT);
                if (type.equals(CONTENT_SMIL)) {
                    continue;
                }
                if (type.startsWith("text/")) {
                    String value = part.text.trim();
                    if (!value.isEmpty()) {
                        if (text.length() > 0) {
                            text.append('\n');
                        }
                        text.append(part.text);
                    }
                    continue;
                }
                attachments++;
                if (type.startsWith("image/")) {
                    photos++;
                    if (part.id > 0) {
                        photoIds.add(part.id);
                    }
                }
            }
        }
        return new Content(text.toString(), attachments, photos, photoIds);
    }

    /**
     * Adresse du correspondant : l'expéditeur pour un message reçu, le premier
     * destinataire pour un message envoyé, avec repli sur l'autre type.
     */
    public static String pickAddress(List<Address> rows, int msgBox) {
        if (rows == null || rows.isEmpty()) {
            return "";
        }
        int preferred = msgBox == SmsRecord.TYPE_INBOX ? ADDRESS_FROM : ADDRESS_TO;
        String value = firstUsable(rows, preferred);
        if (!value.isEmpty()) {
            return value;
        }
        return firstUsable(rows, preferred == ADDRESS_FROM ? ADDRESS_TO : ADDRESS_FROM);
    }

    private static String firstUsable(List<Address> rows, int type) {
        for (Address row : rows) {
            if (row == null || row.type != type) {
                continue;
            }
            String value = row.value.trim();
            if (!value.isEmpty() && !value.equalsIgnoreCase(INSERT_ADDRESS_TOKEN)) {
                return value;
            }
        }
        return "";
    }
}
