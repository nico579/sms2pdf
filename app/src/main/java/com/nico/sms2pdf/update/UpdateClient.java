package com.nico.sms2pdf.update;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Le dialogue avec GitHub : adresses officielles en HTTPS, redirections
 * contrôlées, tailles et délais bornés.
 *
 * <p>Les messages ne passent jamais par le réseau. Seules la liste des releases
 * et l'APK de mise à jour sont téléchargés, puis l'APK est contrôlé par sa
 * taille et son SHA-256 avant d'être confié à l'installateur d'Android.</p>
 */
public final class UpdateClient {

    public static final Set<String> HOSTS = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("api.github.com", "github.com", "release-assets.githubusercontent.com",
                    "objects.githubusercontent.com")));

    private static final int MAX_JSON = 1 << 20;
    private static final int MAX_CHECKSUM = 64 * 1024;
    private static final int CONNECT_TIMEOUT = 15_000;
    private static final int READ_TIMEOUT = 30_000;

    private final Opener opener;

    public UpdateClient() {
        this(url -> (HttpURLConnection) url.openConnection());
    }

    /** L'ouverture des connexions est remplaçable, pour les tests hors réseau. */
    UpdateClient(Opener opener) {
        this.opener = opener;
    }

    public interface Opener {
        HttpURLConnection open(URL url) throws IOException;
    }

    public interface Progress {
        void update(long received, long total);
    }

    /** La release plus récente que {@code current}, ou null si l'application est à jour. */
    public Release latest(String current) throws UpdateException {
        String body = text(Release.LATEST, MAX_JSON, "application/vnd.github+json");
        try {
            return Release.parse(new JSONObject(body), current);
        } catch (JSONException error) {
            throw new UpdateException("La réponse de GitHub est illisible.", error);
        }
    }

    /**
     * L'APK dans {@code directory}, contrôlé par sa taille et son SHA-256.
     * {@code keepGoing} permet d'interrompre le téléchargement.
     */
    public File download(Release release, File directory, Progress progress,
                         BooleanSupplier keepGoing) throws UpdateException {
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new UpdateException("Le dossier de téléchargement est inaccessible.");
        }
        String expected = release.sha256();
        if (expected == null) {
            expected = Release.checksum(
                    text(release.checksumUrl(), MAX_CHECKSUM, "text/plain"), release.assetName());
        }

        File part = new File(directory, "telechargement-" + UUID.randomUUID() + ".part");
        File apk = new File(directory, release.assetName());
        HttpURLConnection connection = connection(release.downloadUrl(), "application/octet-stream");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long received = 0;
            try (InputStream input = connection.getInputStream();
                 OutputStream output = new FileOutputStream(part)) {
                byte[] block = new byte[65536];
                while (true) {
                    if (!keepGoing.getAsBoolean()) {
                        throw new UpdateException("Téléchargement annulé.");
                    }
                    int count = input.read(block);
                    if (count < 0) {
                        break;
                    }
                    received += count;
                    if (received > release.size()) {
                        throw new UpdateException("L'APK téléchargé est plus gros qu'annoncé.");
                    }
                    output.write(block, 0, count);
                    digest.update(block, 0, count);
                    if (progress != null) {
                        progress.update(received, release.size());
                    }
                }
            }
            if (received != release.size() || !hex(digest.digest()).equals(expected)) {
                throw new UpdateException("L'APK téléchargé est incomplet ou corrompu.");
            }
            Files.move(part.toPath(), apk.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return apk;
        } catch (IOException error) {
            throw new UpdateException("Le téléchargement de la mise à jour a échoué.", error);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        } finally {
            connection.disconnect();
            if (part.exists()) {
                part.delete();
            }
        }
    }

    private String text(String address, int limit, String accept) throws UpdateException {
        HttpURLConnection connection = connection(address, accept);
        try (InputStream input = connection.getInputStream()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] block = new byte[8192];
            while (true) {
                int count = input.read(block);
                if (count < 0) {
                    break;
                }
                if (output.size() + count > limit) {
                    throw new UpdateException("La réponse de GitHub est trop volumineuse.");
                }
                output.write(block, 0, count);
            }
            return output.toString("UTF-8");
        } catch (IOException error) {
            throw new UpdateException("La connexion à GitHub a échoué.", error);
        } finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection connection(String address, String accept) throws UpdateException {
        URL url = url(address);
        for (int redirect = 0; redirect < 6; redirect++) {
            if (!isAllowed(url)) {
                throw new UpdateException("Adresse de mise à jour refusée : " + url.getHost() + ".");
            }
            HttpURLConnection connection;
            try {
                connection = opener.open(url);
            } catch (IOException error) {
                throw new UpdateException("La connexion à GitHub a échoué.", error);
            }
            try {
                connection.setConnectTimeout(CONNECT_TIMEOUT);
                connection.setReadTimeout(READ_TIMEOUT);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("User-Agent", "sms2pdf");
                connection.setRequestProperty("Accept", accept);
                connection.setRequestProperty("Accept-Encoding", "identity");
                int code = connection.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String location = connection.getHeaderField("Location");
                    connection.disconnect();
                    if (location == null) {
                        throw new UpdateException("La redirection de GitHub est invalide.");
                    }
                    url = url(url, location);
                } else if (code == 200) {
                    return connection;
                } else {
                    connection.disconnect();
                    throw new UpdateException(message(code));
                }
            } catch (IOException error) {
                connection.disconnect();
                throw new UpdateException("La connexion à GitHub a échoué.", error);
            }
        }
        throw new UpdateException("Trop de redirections depuis GitHub.");
    }

    private static String message(int code) {
        if (code == 403 || code == 429) {
            return "GitHub limite les vérifications pour le moment. Réessayez plus tard.";
        }
        if (code == 404) {
            return "Aucune mise à jour n'a été trouvée sur GitHub.";
        }
        return "GitHub a répondu " + code + ".";
    }

    /** HTTPS uniquement, vers les hôtes officiels de GitHub. */
    static boolean isAllowed(URL url) {
        return "https".equalsIgnoreCase(url.getProtocol())
                && HOSTS.contains(url.getHost().toLowerCase(Locale.ROOT))
                && url.getUserInfo() == null
                && (url.getPort() == -1 || url.getPort() == 443);
    }

    private static URL url(String address) throws UpdateException {
        try {
            return new URL(address);
        } catch (MalformedURLException error) {
            throw new UpdateException("Adresse de mise à jour illisible.", error);
        }
    }

    private static URL url(URL base, String location) throws UpdateException {
        try {
            return new URL(base, location);
        } catch (MalformedURLException error) {
            throw new UpdateException("Redirection de GitHub illisible.", error);
        }
    }

    static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            text.append(String.format(Locale.ROOT, "%02x", value));
        }
        return text.toString();
    }
}
