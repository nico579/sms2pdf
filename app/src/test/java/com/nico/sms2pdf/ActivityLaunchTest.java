package com.nico.sms2pdf;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;

/**
 * Vérifie que les écrans s'ouvrent réellement : thème, ressources, mise en page
 * et initialisation d'AppCompat sont exercés, comme au lancement sur l'appareil.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class ActivityLaunchTest {

    @Test
    public void mainActivitySouvreSansException() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        assertNotNull(activity);
        assertFalse(activity.isFinishing());
        controller.destroy();
    }

    @Test
    public void conversationActivitySouvreSansException() {
        Intent intent = new Intent(
                org.robolectric.RuntimeEnvironment.getApplication(), ConversationActivity.class);
        ArrayList<String> addresses = new ArrayList<>();
        addresses.add("0612345678");
        intent.putStringArrayListExtra(ConversationActivity.EXTRA_ADDRESSES, addresses);
        intent.putExtra(ConversationActivity.EXTRA_NAME, "Contact fictif");

        ActivityController<ConversationActivity> controller =
                Robolectric.buildActivity(ConversationActivity.class, intent).setup();
        ConversationActivity activity = controller.get();
        assertNotNull(activity);
        assertFalse(activity.isFinishing());
        controller.destroy();
    }
}
