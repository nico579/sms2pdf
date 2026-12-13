package com.nico.sms2pdf.pdf;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;

/**
 * Lit une photo de MMS depuis {@code content://mms/part/<id>}.
 *
 * L'image est réduite à {@link #MAX_DIMENSION} pixels avant d'être insérée dans
 * le PDF : un fil de plusieurs centaines de photos resterait sinon illisible à
 * produire et énorme à stocker.
 */
public final class MmsPhotoLoader implements PdfExporter.PhotoLoader {

    private static final Uri PART_URI = Uri.parse("content://mms/part/");
    private static final int MAX_DIMENSION = 600;

    private final ContentResolver resolver;

    public MmsPhotoLoader(Context context) {
        this.resolver = context.getApplicationContext().getContentResolver();
    }

    @Override
    public int[] size(long partId) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream stream = open(partId)) {
            if (stream == null) {
                return null;
            }
            BitmapFactory.decodeStream(stream, null, bounds);
        } catch (IOException | RuntimeException error) {
            return null;
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        return new int[]{bounds.outWidth, bounds.outHeight};
    }

    @Override
    public Bitmap load(long partId) {
        int[] size = size(partId);
        if (size == null) {
            return null;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize(size[0], size[1]);
        // Sans canal alpha, le PDF peut encoder la photo en JPEG : le fichier
        // reste plusieurs fois plus léger qu'en DEFLATE sur des pixels bruts.
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap bitmap;
        try (InputStream stream = open(partId)) {
            if (stream == null) {
                return null;
            }
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        } catch (IOException | RuntimeException error) {
            return null;
        }
        if (bitmap == null) {
            return null;
        }
        if (bitmap.hasAlpha()) {
            Bitmap opaque = bitmap.copy(Bitmap.Config.RGB_565, false);
            if (opaque != null) {
                bitmap.recycle();
                bitmap = opaque;
            }
        }
        int largest = Math.max(bitmap.getWidth(), bitmap.getHeight());
        if (largest <= MAX_DIMENSION) {
            return bitmap;
        }
        float ratio = MAX_DIMENSION / (float) largest;
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap,
                Math.max(1, Math.round(bitmap.getWidth() * ratio)),
                Math.max(1, Math.round(bitmap.getHeight() * ratio)), true);
        if (scaled != bitmap) {
            bitmap.recycle();
        }
        return scaled;
    }

    private InputStream open(long partId) throws IOException {
        if (partId <= 0) {
            return null;
        }
        return resolver.openInputStream(Uri.withAppendedPath(PART_URI, String.valueOf(partId)));
    }

    /** Puissance de deux qui maintient l'image au-dessus de la taille finale. */
    static int sampleSize(int width, int height) {
        int largest = Math.max(width, height);
        int sample = 1;
        while (largest / (sample * 2) >= MAX_DIMENSION) {
            sample *= 2;
        }
        return sample;
    }
}
