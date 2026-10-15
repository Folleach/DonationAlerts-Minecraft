package net.folleach.dontaionalerts;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Stores {@link OAuthCredentials} in a properties file (by default ~/.donation-alerts-oauth).
 */
public class OAuthCredentialsStore {
    private static final String ClientId = "client_id";
    private static final String ClientSecret = "client_secret";
    private static final String RedirectUri = "redirect_uri";
    private static final String AccessToken = "access_token";
    private static final String RefreshToken = "refresh_token";

    private static final Pattern Separators = Pattern.compile("[\\s,;:]+");
    private static final Pattern Digits = Pattern.compile("\\d+");

    private final Path file;

    public OAuthCredentialsStore(Path file) {
        this.file = file;
    }

    public Path getFile() {
        return file;
    }

    public synchronized OAuthCredentials load() throws IOException {
        var credentials = new OAuthCredentials();
        if (!Files.exists(file))
            return credentials;
        var properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        credentials.clientId = properties.getProperty(ClientId);
        credentials.clientSecret = properties.getProperty(ClientSecret);
        credentials.redirectUri = properties.getProperty(RedirectUri);
        credentials.accessToken = properties.getProperty(AccessToken);
        credentials.refreshToken = properties.getProperty(RefreshToken);
        return credentials;
    }

    public synchronized void save(OAuthCredentials credentials) throws IOException {
        var properties = new Properties();
        put(properties, ClientId, credentials.clientId);
        put(properties, ClientSecret, credentials.clientSecret);
        put(properties, RedirectUri, credentials.redirectUri);
        put(properties, AccessToken, credentials.accessToken);
        put(properties, RefreshToken, credentials.refreshToken);

        var parent = file.toAbsolutePath().getParent();
        if (parent != null)
            Files.createDirectories(parent);
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            properties.store(writer, "DonationAlerts Integrate: OAuth application and tokens. Keep this file private.");
        }
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // not a POSIX file system (Windows): the file stays in the user's home directory
        }
    }

    /**
     * Applies text copied by the player (used by the "set" command).
     * Accepts "client_id client_secret" together, or one of them at a time:
     * a value of digits only is the client id, anything else is the client secret.
     *
     * @return the credentials after the change, already saved
     */
    public synchronized OAuthCredentials applyCopiedText(String text) throws IOException {
        var parts = Separators.split(text == null ? "" : text.trim());
        var credentials = load();
        var previousId = credentials.clientId;
        var previousSecret = credentials.clientSecret;
        if (parts.length >= 2) {
            credentials.clientId = parts[0];
            credentials.clientSecret = parts[1];
        } else if (parts.length == 1 && !parts[0].isEmpty()) {
            if (Digits.matcher(parts[0]).matches())
                credentials.clientId = parts[0];
            else
                credentials.clientSecret = parts[0];
        } else {
            throw new IllegalArgumentException("empty value");
        }
        if (!same(previousId, credentials.clientId) || !same(previousSecret, credentials.clientSecret))
            credentials.clearTokens();
        save(credentials);
        return credentials;
    }

    private static boolean same(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static void put(Properties properties, String key, String value) {
        if (OAuthCredentials.notBlank(value))
            properties.setProperty(key, value.trim());
    }
}
