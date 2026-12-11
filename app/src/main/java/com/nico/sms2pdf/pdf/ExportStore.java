package com.nico.sms2pdf.pdf;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.annotation.RequiresApi;
import androidx.core.content.FileProvider;

import com.nico.sms2pdf.BuildConfig;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Rend le PDF accessible : copie dans le cache (pour le partage via
 * FileProvider) et, si possible, dans Téléchargements/SMS2PDF.
 */
public final class ExportStore {

    private static final String MIME_PDF = "application/pdf";
    private static final String FOLDER = "SMS2PDF";

    private ExportStore() {
    }

    public static final class Saved {
        public final Uri shareUri;
        public final File cacheFile;
        public final String fileName;
        public final boolean inDownloads;

        Saved(Uri shareUri, File cacheFile, String fileName, boolean inDownloads) {
            this.shareUri = shareUri;
            this.cacheFile = cacheFile;
            this.fileName = fileName;
            this.inDownloads = inDownloads;
        }
    }

    public static Saved publish(Context context, File pdf, String fileName) throws IOException {
        Context app = context.getApplicationContext();
        File exportDir = new File(app.getCacheDir(), "exports");
        if (!exportDir.exists() && !exportDir.mkdirs()) {
            throw new IOException("Dossier de cache indisponible");
        }
        File shareFile = new File(exportDir, fileName);
        // PdfExporter écrit déjà dans ce dossier : ne pas recopier le fichier sur
        // lui-même, ce qui le tronquerait avant la copie vers Téléchargements.
        if (!pdf.getCanonicalFile().equals(shareFile.getCanonicalFile())) {
            copyFile(pdf, shareFile);
        }
        trimOldExports(exportDir, shareFile);

        Uri shareUri = FileProvider.getUriForFile(app, BuildConfig.APPLICATION_ID + ".fileprovider", shareFile);

        boolean inDownloads = false;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                inDownloads = saveToMediaStore(app, shareFile, fileName);
            } else {
                inDownloads = saveToLegacyDownloads(app, shareFile, fileName);
            }
        } catch (Exception ignored) {
            // Le partage depuis le cache reste disponible.
            inDownloads = false;
        }
        return new Saved(shareUri, shareFile, fileName, inDownloads);
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private static boolean saveToMediaStore(Context context, File source, String fileName) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, MIME_PDF);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            return false;
        }
        boolean success = false;
        try (OutputStream output = resolver.openOutputStream(uri)) {
            if (output == null) {
                return false;
            }
            copy(new FileInputStream(source), output);
            success = true;
        } finally {
            if (success) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                resolver.update(uri, done, null, null);
            } else {
                resolver.delete(uri, null, null);
            }
        }
        return success;
    }

    @SuppressWarnings("deprecation")
    private static boolean saveToLegacyDownloads(Context context, File source, String fileName) throws IOException {
        if (context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File folder = new File(downloads, FOLDER);
        if (!folder.exists() && !folder.mkdirs()) {
            return false;
        }
        File target = new File(folder, fileName);
        int suffix = 1;
        while (target.exists()) {
            target = new File(folder, fileName.replace(".pdf", " (" + suffix + ").pdf"));
            suffix++;
        }
        copyFile(source, target);
        android.media.MediaScannerConnection.scanFile(
                context, new String[]{target.getAbsolutePath()}, new String[]{MIME_PDF}, null);
        return true;
    }

    private static void trimOldExports(File dir, File keep) {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".pdf"));
        if (files == null || files.length <= 4) {
            return;
        }
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        for (int i = 3; i < files.length; i++) {
            if (!files[i].equals(keep)) {
                //noinspection ResultOfMethodCallIgnored
                files[i].delete();
            }
        }
    }

    private static void copyFile(File source, File target) throws IOException {
        try (InputStream input = new FileInputStream(source);
             OutputStream output = new FileOutputStream(target)) {
            copy(input, output);
        }
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        output.flush();
    }
}
