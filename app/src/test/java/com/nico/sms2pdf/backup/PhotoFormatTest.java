package com.nico.sms2pdf.backup;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PhotoFormatTest {

    @Test
    public void recognisesCommonFormats() {
        assertEquals("jpg", PhotoFormat.extension(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}, 4));
        assertEquals("png", PhotoFormat.extension(header(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A), 8));
        assertEquals("gif", PhotoFormat.extension(header('G', 'I', 'F', '8', '9', 'a'), 6));
        assertEquals("webp", PhotoFormat.extension(
                header('R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'), 12));
        assertEquals("bmp", PhotoFormat.extension(header('B', 'M', 0, 0), 4));
        assertEquals("heic", PhotoFormat.extension(
                header(0, 0, 0, 0, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c'), 12));
        assertEquals("avif", PhotoFormat.extension(
                header(0, 0, 0, 0, 'f', 't', 'y', 'p', 'a', 'v', 'i', 'f'), 12));
    }

    @Test
    public void fallsBackOnUnknownContent() {
        assertEquals("bin", PhotoFormat.extension(null, 0));
        assertEquals("bin", PhotoFormat.extension(new byte[0], 0));
        assertEquals("bin", PhotoFormat.extension(header('h', 'e', 'l', 'l', 'o'), 5));
        assertEquals("bin", PhotoFormat.extension(header('R', 'I', 'F', 'F'), 4));
    }

    private static byte[] header(int... values) {
        byte[] bytes = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            bytes[i] = (byte) values[i];
        }
        return bytes;
    }
}
