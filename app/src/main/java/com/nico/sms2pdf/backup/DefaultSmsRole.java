package com.nico.sms2pdf.backup;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.provider.Telephony;

/** Accès au rôle d'application SMS par défaut, seule voie d'écriture des SMS. */
public final class DefaultSmsRole {

    private DefaultSmsRole() {
    }

    public static boolean isDefault(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager manager = context.getSystemService(RoleManager.class);
            return manager != null && manager.isRoleHeld(RoleManager.ROLE_SMS);
        }
        return context.getPackageName().equals(Telephony.Sms.getDefaultSmsPackage(context));
    }

    /** Intent à lancer pour demander le rôle ; vérifier le résultat avec {@link #isDefault}. */
    public static Intent requestIntent(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager manager = context.getSystemService(RoleManager.class);
            return manager.createRequestRoleIntent(RoleManager.ROLE_SMS);
        }
        Intent intent = new Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT);
        intent.putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.getPackageName());
        return intent;
    }

    /** Réglages des applications par défaut, pour rendre le rôle à l'application précédente. */
    public static Intent settingsIntent() {
        return new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS);
    }

    /**
     * Nom de l'application de messagerie actuellement par défaut, ou null si
     * l'application elle-même l'est déjà ou si l'information est indisponible.
     */
    public static String previousAppLabel(Context context) {
        String packageName = currentDefaultPackage(context);
        if (packageName == null || packageName.equals(context.getPackageName())) {
            return null;
        }
        PackageManager manager = context.getPackageManager();
        try {
            ApplicationInfo info = manager.getApplicationInfo(packageName, 0);
            CharSequence label = manager.getApplicationLabel(info);
            return label == null ? null : label.toString();
        } catch (PackageManager.NameNotFoundException error) {
            return null;
        }
    }

    /**
     * Android n'expose pas le titulaire du rôle aux applications ordinaires :
     * la liste des titulaires exige la permission MANAGE_ROLE_HOLDERS. On passe
     * donc par l'application qui ouvre les liens « sms: », puis par l'ancien
     * réglage, que certains appareils laissent à null malgré un rôle attribué.
     */
    private static String currentDefaultPackage(Context context) {
        String handler = smsHandlerPackage(context);
        if (handler != null) {
            return handler;
        }
        try {
            String legacy = Telephony.Sms.getDefaultSmsPackage(context);
            if (legacy != null && !legacy.isEmpty()) {
                return legacy;
            }
        } catch (RuntimeException error) {
            // Certains appareils lèvent une exception au lieu de renvoyer null.
        }
        try {
            String secure = Settings.Secure.getString(
                    context.getContentResolver(), "sms_default_application");
            return secure == null || secure.isEmpty() ? null : secure;
        } catch (RuntimeException error) {
            return null;
        }
    }

    /** Application (autre que la nôtre) qui traite les liens « sms: ». */
    private static String smsHandlerPackage(Context context) {
        PackageManager manager = context.getPackageManager();
        String self = context.getPackageName();
        Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("sms:"));
        ResolveInfo preferred = manager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        if (preferred != null && preferred.activityInfo != null
                && preferred.activityInfo.packageName != null
                && !preferred.activityInfo.packageName.equals(self)) {
            return preferred.activityInfo.packageName;
        }
        for (ResolveInfo candidate : manager.queryIntentActivities(intent, 0)) {
            ActivityInfo activity = candidate.activityInfo;
            if (activity == null || activity.packageName == null) {
                continue;
            }
            if (!activity.packageName.equals(self)) {
                return activity.packageName;
            }
        }
        return null;
    }

    /** Ouvre les réglages des applications par défaut, avec un repli si besoin. */
    public static void openSettings(Activity activity) {
        try {
            activity.startActivity(settingsIntent());
        } catch (RuntimeException error) {
            try {
                activity.startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (RuntimeException ignored) {
                // Aucun réglage accessible : le dialogue explique le chemin manuel.
            }
        }
    }
}
