package com.nico.sms2pdf.update;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * La dernière release publiée sur GitHub, telle que la décrit l'API.
 *
 * <p>Seule une version majeure.mineure.corrective strictement plus récente que
 * l'application installée est acceptée. L'APK doit porter le nom publié par le
 * workflow de release ({@code SMS2PDF-v1.6.0.apk}) et être accompagné d'une
 * empreinte SHA-256, fournie par le champ {@code digest} de l'API ou par un
 * fichier {@code .sha256} publié à côté.</p>
 */
public final class Release {

    public static final String REPOSITORY = "https://github.com/nico579/sms2pdf";
    public static final String LATEST =
            "https://api.github.com/repos/nico579/sms2pdf/releases/latest";
    public static final String ASSET_PREFIX = "SMS2PDF-";
    public static final long MAX_APK = 64L * 1024 * 1024;

    private static final Pattern VERSION =
            Pattern.compile("v?(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)");
    private static final Pattern DIGEST =
            Pattern.compile("sha256:[0-9a-fA-F]{64}");
    private static final Pattern CHECKSUM_LINE =
            Pattern.compile("([0-9a-fA-F]{64}) [ *](.+)");

    private final String version;
    private final String tag;
    private final String assetName;
    private final String downloadUrl;
    private final long size;
    private final String sha256;
    private final String checksumUrl;

    private Release(String version, String tag, String assetName, String downloadUrl,
                    long size, String sha256, String checksumUrl) {
        this.version = version;
        this.tag = tag;
        this.assetName = assetName;
        this.downloadUrl = downloadUrl;
        this.size = size;
        this.sha256 = sha256;
        this.checksumUrl = checksumUrl;
    }

    /** 1.6.0, sans le préfixe v ; refuse toute autre forme. */
    public static int[] version(String text) throws UpdateException {
        Matcher matcher = VERSION.matcher(text == null ? "" : text);
        if (!matcher.matches()) {
            throw new UpdateException("Version illisible : " + text + ".");
        }
        return new int[]{
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3))
        };
    }

    /** 1.10.0 est plus récente que 1.9.9, contrairement à un tri de texte. */
    public static boolean isNewer(String candidate, String current) throws UpdateException {
        int[] a = version(candidate);
        int[] b = version(current);
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return a[i] > b[i];
            }
        }
        return false;
    }

    /**
     * La release plus récente que {@code current}, ou null si l'application est
     * à jour. Une réponse hors de la forme attendue est refusée plutôt que
     * devinée.
     */
    public static Release parse(JSONObject json, String current) throws UpdateException {
        if (!Boolean.FALSE.equals(json.opt("draft"))
                || !Boolean.FALSE.equals(json.opt("prerelease"))) {
            throw new UpdateException("La dernière publication GitHub n'est pas une version stable.");
        }
        String tag = json.optString("tag_name", "");
        if (!isNewer(tag, current)) {
            return null;
        }
        JSONArray assets = json.optJSONArray("assets");
        if (assets == null) {
            throw new UpdateException("La release GitHub ne liste aucun fichier.");
        }

        String assetName = ASSET_PREFIX + tag + ".apk";
        String downloadUrl = REPOSITORY + "/releases/download/" + tag + "/" + assetName;
        List<JSONObject> matching = new ArrayList<>();
        List<JSONObject> checksums = new ArrayList<>();
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) {
                continue;
            }
            String name = asset.optString("name", "");
            if (name.equals(assetName)) {
                matching.add(asset);
            } else if (name.equals(assetName + ".sha256")) {
                checksums.add(asset);
            }
        }
        if (matching.size() != 1) {
            throw new UpdateException("L'APK de la mise à jour est absent de la release GitHub.");
        }
        JSONObject apk = matching.get(0);
        Object rawSize = apk.opt("size");
        if (!(rawSize instanceof Number)) {
            throw new UpdateException("La taille de l'APK est inconnue.");
        }
        long size = ((Number) rawSize).longValue();
        if (!downloadUrl.equals(apk.optString("browser_download_url", ""))
                || size < 1 || size > MAX_APK) {
            throw new UpdateException("La description de l'APK dans la release GitHub est invalide.");
        }

        String sha256 = null;
        String checksumUrl = null;
        Object rawDigest = apk.opt("digest");
        if (rawDigest != null && rawDigest != JSONObject.NULL) {
            String digest = String.valueOf(rawDigest);
            if (!DIGEST.matcher(digest).matches()) {
                throw new UpdateException("L'empreinte SHA-256 de l'APK est invalide.");
            }
            sha256 = digest.substring(7).toLowerCase(Locale.ROOT);
        } else {
            checksumUrl = downloadUrl + ".sha256";
            JSONObject checksum = checksums.size() == 1 ? checksums.get(0) : null;
            if (checksum == null
                    || !checksumUrl.equals(checksum.optString("browser_download_url", ""))) {
                throw new UpdateException("L'empreinte SHA-256 de l'APK est absente de la release GitHub.");
            }
        }

        return new Release(tag.startsWith("v") ? tag.substring(1) : tag, tag, assetName,
                downloadUrl, size, sha256, checksumUrl);
    }

    /**
     * L'empreinte d'un fichier .sha256 au format de sha256sum :
     * {@code <64 hexadécimaux>  SMS2PDF-v1.6.0.apk}.
     */
    public static String checksum(String text, String assetName) throws UpdateException {
        String found = null;
        for (String line : text.split("\\R")) {
            Matcher matcher = CHECKSUM_LINE.matcher(line.trim());
            if (!matcher.matches() || !matcher.group(2).equals(assetName)) {
                continue;
            }
            if (found != null) {
                throw new UpdateException("Le fichier d'empreinte contient plusieurs entrées.");
            }
            found = matcher.group(1).toLowerCase(Locale.ROOT);
        }
        if (found == null) {
            throw new UpdateException("Le fichier d'empreinte ne concerne pas cet APK.");
        }
        return found;
    }

    public String version() {
        return version;
    }

    public String tag() {
        return tag;
    }

    public String assetName() {
        return assetName;
    }

    public String downloadUrl() {
        return downloadUrl;
    }

    public long size() {
        return size;
    }

    /** L'empreinte connue par l'API, ou null s'il faut lire le fichier .sha256. */
    public String sha256() {
        return sha256;
    }

    /** L'adresse du fichier .sha256 quand l'API ne donne pas d'empreinte. */
    public String checksumUrl() {
        return checksumUrl;
    }
}
