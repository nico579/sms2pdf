package com.nico.sms2pdf.pdf;

/**
 * Mise à l'échelle d'une photo dans la largeur d'une bulle, sans déformation.
 *
 * Logique pure, testée en JVM : le PDF ne doit jamais dépasser la page ni
 * étirer une image.
 */
public final class PhotoFit {

    private PhotoFit() {
    }

    /**
     * Dimensions d'affichage (largeur, hauteur) qui tiennent dans le cadre, ou
     * null si la photo est inutilisable. Une petite image n'est pas agrandie.
     */
    public static float[] fit(int width, int height, float maxWidth, float maxHeight) {
        if (width <= 0 || height <= 0 || maxWidth <= 0f || maxHeight <= 0f) {
            return null;
        }
        float scale = Math.min(maxWidth / width, maxHeight / height);
        scale = Math.min(1f, scale);
        return new float[]{width * scale, height * scale};
    }
}
