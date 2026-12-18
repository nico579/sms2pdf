package com.nico.sms2pdf.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.URL;

/** Logique pure de la mise à jour : versions, release GitHub, empreintes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class ReleaseTest {

    private static final String TAG = "v1.6.0";
    private static final String APK = "SMS2PDF-v1.6.0.apk";
    private static final String URL =
            "https://github.com/nico579/sms2pdf/releases/download/v1.6.0/" + APK;
    private static final String SHA = "a".repeat(64);
    private static final String DIGEST = "sha256:" + SHA;

    private static JSONObject asset(String name, long size, String url) throws JSONException {
        return new JSONObject()
                .put("name", name)
                .put("size", size)
                .put("browser_download_url", url);
    }

    private static JSONObject release(JSONObject... assets) throws JSONException {
        JSONArray array = new JSONArray();
        for (JSONObject asset : assets) {
            array.put(asset);
        }
        return new JSONObject()
                .put("draft", false)
                .put("prerelease", false)
                .put("tag_name", TAG)
                .put("assets", array);
    }

    @Test
    public void comparesVersionsNumerically() throws Exception {
        assertTrue(Release.isNewer("v1.6.0", "1.5.0"));
        assertTrue(Release.isNewer("v1.10.0", "v1.9.9"));
        assertFalse(Release.isNewer("v1.5.0", "1.5.0"));
        assertFalse(Release.isNewer("v1.4.9", "1.5.0"));
    }

    @Test
    public void refusesVersionsOutsideMajorMinorPatch() {
        for (String invalid : new String[]{"1.6", "1.6.0.1", "01.6.0", "v1.6.0-beta", ""}) {
            try {
                Release.version(invalid);
                fail("Version acceptée à tort : " + invalid);
            } catch (UpdateException expected) {
                // attendu
            }
        }
    }

    @Test
    public void parsesNewerReleaseWithDigest() throws Exception {
        JSONObject apk = asset(APK, 1_500_000, URL).put("digest", DIGEST);

        Release release = Release.parse(release(apk), "1.5.0");

        assertEquals("1.6.0", release.version());
        assertEquals("v1.6.0", release.tag());
        assertEquals(APK, release.assetName());
        assertEquals(URL, release.downloadUrl());
        assertEquals(1_500_000, release.size());
        assertEquals(SHA, release.sha256());
        assertNull(release.checksumUrl());
    }

    @Test
    public void ignoresReleaseThatIsNotNewer() throws Exception {
        JSONObject apk = asset(APK, 1_500_000, URL).put("digest", DIGEST);

        assertNull(Release.parse(release(apk), "1.6.0"));
    }

    @Test
    public void rejectsDraftAndPrerelease() throws Exception {
        JSONObject apk = asset(APK, 1_500_000, URL).put("digest", DIGEST);
        for (String flag : new String[]{"draft", "prerelease"}) {
            JSONObject json = release(apk).put(flag, true);
            try {
                Release.parse(json, "1.5.0");
                fail("Publication " + flag + " acceptée");
            } catch (UpdateException expected) {
                // attendu
            }
        }
    }

    @Test
    public void rejectsMissingApk() throws Exception {
        JSONObject json = release(asset("autre.apk", 1_500_000, URL).put("digest", DIGEST));
        try {
            Release.parse(json, "1.5.0");
            fail("APK absent accepté");
        } catch (UpdateException expected) {
            // attendu
        }
    }

    @Test
    public void rejectsOversizedApkAndWrongAddress() throws Exception {
        JSONObject tooBig = asset(APK, Release.MAX_APK + 1, URL).put("digest", DIGEST);
        JSONObject wrongUrl = asset(APK, 1_500_000,
                "https://github.com/nico579/sms2pdf/releases/download/v1.6.0/autre.apk")
                .put("digest", DIGEST);
        for (JSONObject apk : new JSONObject[]{tooBig, wrongUrl}) {
            try {
                Release.parse(release(apk), "1.5.0");
                fail("APK hors des bornes accepté");
            } catch (UpdateException expected) {
                // attendu
            }
        }
    }

    @Test
    public void rejectsMalformedDigest() throws Exception {
        JSONObject apk = asset(APK, 1_500_000, URL).put("digest", "sha256:xyz");
        try {
            Release.parse(release(apk), "1.5.0");
            fail("Empreinte invalide acceptée");
        } catch (UpdateException expected) {
            // attendu
        }
    }

    @Test
    public void readsChecksumAssetWhenDigestIsAbsent() throws Exception {
        JSONObject apk = asset(APK, 1_500_000, URL);
        JSONObject checksum = asset(APK + ".sha256", 100, URL + ".sha256");

        Release release = Release.parse(release(apk, checksum), "1.5.0");

        assertNull(release.sha256());
        assertEquals(URL + ".sha256", release.checksumUrl());
    }

    @Test
    public void rejectsMissingChecksum() throws Exception {
        JSONObject apk = asset(APK, 1_500_000, URL);
        try {
            Release.parse(release(apk), "1.5.0");
            fail("Release sans empreinte acceptée");
        } catch (UpdateException expected) {
            // attendu
        }
    }

    @Test
    public void parsesChecksumInBothSha256sumFormats() throws Exception {
        assertEquals(SHA, Release.checksum(SHA + "  " + APK + "\n", APK));
        assertEquals(SHA, Release.checksum(SHA.toUpperCase() + " *" + APK + "\r\n", APK));
    }

    @Test
    public void rejectsChecksumForAnotherFileOrDuplicateEntries() {
        try {
            Release.checksum(SHA + "  autre.apk\n", APK);
            fail("Empreinte d'un autre fichier acceptée");
        } catch (UpdateException expected) {
            // attendu
        }
        try {
            Release.checksum(SHA + "  " + APK + "\n" + SHA + "  " + APK + "\n", APK);
            fail("Double empreinte acceptée");
        } catch (UpdateException expected) {
            // attendu
        }
    }

    @Test
    public void onlyAllowsHttpsToGitHubHosts() throws Exception {
        assertTrue(UpdateClient.isAllowed(new URL("https://api.github.com/repos/x/y/releases/latest")));
        assertTrue(UpdateClient.isAllowed(new URL("https://github.com/nico579/sms2pdf/releases/latest")));
        assertTrue(UpdateClient.isAllowed(new URL("https://release-assets.githubusercontent.com/file?sig=1")));
        assertFalse(UpdateClient.isAllowed(new URL("http://github.com/nico579/sms2pdf")));
        assertFalse(UpdateClient.isAllowed(new URL("https://github.com.evil.example/")));
        assertFalse(UpdateClient.isAllowed(new URL("https://github.com:444/")));
        assertFalse(UpdateClient.isAllowed(new URL("https://user@github.com/")));
    }

    @Test
    public void formatsSha256WithLeadingZerosAndUnsignedBytes() {
        assertEquals("ab0178bf", UpdateClient.hex(new byte[]{
                (byte) 0xab, 0x01, 0x78, (byte) 0xbf
        }));
    }
}
