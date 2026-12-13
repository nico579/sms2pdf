package com.nico.sms2pdf.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PhotoFitTest {

    @Test
    public void keepsSmallPhotoUntouched() {
        float[] size = PhotoFit.fit(400, 300, 600f, 400f);
        assertEquals(400f, size[0], 0.01f);
        assertEquals(300f, size[1], 0.01f);
    }

    @Test
    public void fitsWidePhotoOnWidth() {
        float[] size = PhotoFit.fit(4000, 1000, 600f, 400f);
        assertEquals(600f, size[0], 0.01f);
        assertEquals(150f, size[1], 0.01f);
    }

    @Test
    public void fitsTallPhotoOnHeight() {
        float[] size = PhotoFit.fit(1000, 4000, 600f, 400f);
        assertEquals(100f, size[0], 0.01f);
        assertEquals(400f, size[1], 0.01f);
    }

    @Test
    public void rejectsMissingOrInvalidSize() {
        assertNull(PhotoFit.fit(0, 100, 600f, 400f));
        assertNull(PhotoFit.fit(100, 0, 600f, 400f));
        assertNull(PhotoFit.fit(100, 100, 0f, 400f));
        assertNull(PhotoFit.fit(100, 100, 600f, 0f));
    }
}
