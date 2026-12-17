package com.nico.sms2pdf.backup;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;

/** Photos des MMS lues depuis {@code content://mms/part/<id>}, sans transformation. */
public final class MmsPhotoSource implements ArchiveWriter.PhotoSource {

    private static final Uri PART_URI = Uri.parse("content://mms/part/");

    private final ContentResolver resolver;

    public MmsPhotoSource(Context context) {
        this.resolver = context.getApplicationContext().getContentResolver();
    }

    @Override
    public InputStream open(long partId) throws IOException {
        if (partId <= 0) {
            return null;
        }
        return resolver.openInputStream(Uri.withAppendedPath(PART_URI, String.valueOf(partId)));
    }
}
