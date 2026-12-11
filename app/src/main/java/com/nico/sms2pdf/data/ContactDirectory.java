package com.nico.sms2pdf.data;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.ContactsContract;

import androidx.core.content.ContextCompat;

import java.util.HashMap;
import java.util.Map;

/** Annuaire minimal : associe un numéro à un nom d'affichage. */
public final class ContactDirectory {

    private final Map<String, String> namesByKey = new HashMap<>();

    private ContactDirectory() {
    }

    public static ContactDirectory empty() {
        return new ContactDirectory();
    }

    public static ContactDirectory load(Context context) {
        ContactDirectory directory = new ContactDirectory();
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            return directory;
        }
        String[] projection = {
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
        };
        try (Cursor cursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection, null, null, null)) {
            if (cursor == null) {
                return directory;
            }
            int nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
            int numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);
            if (nameIndex < 0 || numberIndex < 0) {
                return directory;
            }
            while (cursor.moveToNext()) {
                String name = cursor.getString(nameIndex);
                String number = cursor.getString(numberIndex);
                if (name == null || name.trim().isEmpty() || number == null) {
                    continue;
                }
                String key = AddressKey.groupKey(number);
                if (!key.isEmpty() && !directory.namesByKey.containsKey(key)) {
                    directory.namesByKey.put(key, name.trim());
                }
            }
        } catch (SecurityException ignored) {
            // Annuaire facultatif : les numéros restent affichés.
        }
        return directory;
    }

    public String nameForAddress(String address) {
        return namesByKey.get(AddressKey.groupKey(address));
    }
}
