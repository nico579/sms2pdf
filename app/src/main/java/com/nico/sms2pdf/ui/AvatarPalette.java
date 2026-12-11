package com.nico.sms2pdf.ui;

/** Couleurs stables des pastilles d'avatar, dérivées de la clé du correspondant. */
public final class AvatarPalette {

    private static final int[] COLORS = {
            0xFF0E6E5B,
            0xFF2F6F9F,
            0xFF8A5A2B,
            0xFF6B4C8A,
            0xFF9F4A54,
            0xFF3F6B3A,
            0xFF7A6A1E,
            0xFF4A5A6B
    };

    private AvatarPalette() {
    }

    public static int colorFor(String key) {
        if (key == null || key.isEmpty()) {
            return COLORS[0];
        }
        int hash = 0;
        for (int i = 0; i < key.length(); i++) {
            hash = 31 * hash + key.charAt(i);
        }
        return COLORS[Math.abs(hash % COLORS.length)];
    }
}
