package com.nico.sms2pdf.backup;

/**
 * Reconnaissance du format d'une photo d'après ses premiers octets.
 *
 * Les photos sont recopiées telles quelles dans l'archive : l'extension du
 * fichier doit donc refléter le format d'origine, sans dépendre du fournisseur
 * de MMS ni du type déclaré dans sa base.
 */
public final class PhotoFormat {

    private static final String FALLBACK = "bin";

    private PhotoFormat() {
    }

    /** Extension (sans point) du format reconnu, ou « bin » à défaut. */
    public static String extension(byte[] head, int length) {
        if (head == null || length <= 0) {
            return FALLBACK;
        }
        int size = Math.min(length, head.length);
        if (matches(head, size, 0, new int[]{0xFF, 0xD8, 0xFF})) {
            return "jpg";
        }
        if (matches(head, size, 0, new int[]{0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})) {
            return "png";
        }
        if (matches(head, size, 0, new int[]{'G', 'I', 'F', '8'})) {
            return "gif";
        }
        if (matches(head, size, 0, new int[]{'R', 'I', 'F', 'F'})
                && matches(head, size, 8, new int[]{'W', 'E', 'B', 'P'})) {
            return "webp";
        }
        if (matches(head, size, 0, new int[]{'B', 'M'})) {
            return "bmp";
        }
        if (matches(head, size, 4, new int[]{'f', 't', 'y', 'p'})) {
            if (matches(head, size, 8, new int[]{'a', 'v', 'i', 'f'})) {
                return "avif";
            }
            return "heic";
        }
        return FALLBACK;
    }

    private static boolean matches(byte[] head, int size, int offset, int[] pattern) {
        if (offset + pattern.length > size) {
            return false;
        }
        for (int i = 0; i < pattern.length; i++) {
            if ((head[offset + i] & 0xFF) != pattern[i]) {
                return false;
            }
        }
        return true;
    }
}
