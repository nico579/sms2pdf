package com.nico.sms2pdf.util;

/**
 * Mention des pièces jointes d'un MMS, partagée par la liste, le fil et le PDF.
 *
 * Les fichiers eux-mêmes ne sont jamais lus : seul leur nombre est affiché.
 */
public final class Attachments {

    private Attachments() {
    }

    /** « 1 photo », « 3 photos », « 2 pièces jointes », ou null sans pièce. */
    public static String label(int attachments, int photos) {
        if (attachments <= 0) {
            return null;
        }
        if (photos == attachments) {
            return photos == 1 ? "1 photo" : photos + " photos";
        }
        return attachments == 1 ? "1 pièce jointe" : attachments + " pièces jointes";
    }

    /** Texte affiché : le corps, puis la mention des pièces sur une ligne. */
    public static String display(String body, int attachments, int photos) {
        String label = label(attachments, photos);
        String text = body == null ? "" : body.trim();
        if (label == null) {
            return text.isEmpty() ? "—" : text;
        }
        return text.isEmpty() ? label : text + "\n" + label;
    }
}
