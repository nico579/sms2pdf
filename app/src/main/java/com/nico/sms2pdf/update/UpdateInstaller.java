package com.nico.sms2pdf.update;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;

import androidx.core.content.FileProvider;

import java.io.File;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Le contrôle de l'APK téléchargé avant de le confier à l'installateur :
 * même paquet, version annoncée, version plus récente et même signature que
 * l'application installée.
 */
public final class UpdateInstaller {

    private UpdateInstaller() {
    }

    /** Le dossier privé des APK téléchargés, le seul que partage le FileProvider. */
    public static File directory(Context context) {
        return new File(context.getCacheDir(), "updates");
    }

    public static Uri uri(Context context, File apk) {
        return FileProvider.getUriForFile(context, context.getPackageName() + ".update", apk);
    }

    public static Intent intent(Context context, File apk) {
        return new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri(context, apk), "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    public static void verify(Context context, File apk, Release release) throws UpdateException {
        PackageManager manager = context.getPackageManager();
        PackageInfo candidate = manager.getPackageArchiveInfo(apk.getAbsolutePath(), flags());
        if (candidate == null) {
            throw new UpdateException("L'APK téléchargé est illisible.");
        }
        PackageInfo installed;
        try {
            installed = manager.getPackageInfo(context.getPackageName(), flags());
        } catch (PackageManager.NameNotFoundException error) {
            throw new UpdateException("L'application installée est introuvable.", error);
        }
        long candidateCode = versionCode(candidate);
        long installedCode = versionCode(installed);
        if (!context.getPackageName().equals(candidate.packageName)
                || !release.version().equals(candidate.versionName)
                || candidateCode <= installedCode) {
            throw new UpdateException(
                    "L'APK téléchargé n'est pas une version plus récente de SMS → PDF.");
        }
        Set<String> expected = signers(installed);
        if (expected.isEmpty() || !expected.equals(signers(candidate))) {
            throw new UpdateException(
                    "La signature de la mise à jour ne correspond pas à celle de l'application installée.");
        }
    }

    @SuppressWarnings("deprecation")
    private static long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    @SuppressWarnings("deprecation")
    private static int flags() {
        return Build.VERSION.SDK_INT >= 28
                ? PackageManager.GET_SIGNING_CERTIFICATES
                : PackageManager.GET_SIGNATURES;
    }

    @SuppressWarnings("deprecation")
    private static Set<String> signers(PackageInfo info) {
        Signature[] signatures = Build.VERSION.SDK_INT >= 28
                ? info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()
                : info.signatures;
        Set<String> result = new HashSet<>();
        if (signatures == null) {
            return result;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (Signature signature : signatures) {
                result.add(hex(digest.digest(signature.toByteArray())));
            }
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
        return result;
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            text.append(String.format(Locale.ROOT, "%02x", value));
        }
        return text.toString();
    }
}
