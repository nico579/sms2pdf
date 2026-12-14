package com.nico.sms2pdf.backup;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

import com.nico.sms2pdf.R;

/**
 * Cible des liens {@code sms:} quand SMS → PDF est l'application SMS par défaut.
 *
 * L'application ne compose pas de messages : l'écran prévient l'utilisateur et
 * se ferme, pour que le rôle puisse être rendu à une vraie application de
 * messagerie.
 */
public final class ComposeSmsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Toast.makeText(this, R.string.compose_unsupported, Toast.LENGTH_LONG).show();
        finish();
    }
}
