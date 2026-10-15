package net.folleach.dontaionalerts;

/**
 * Credentials of the DonationAlerts OAuth application created by the player,
 * plus the tokens received for it.
 */
public class OAuthCredentials {
    public static final String DefaultRedirectUri = "http://localhost:17846/daintegrate/callback";

    public String clientId;
    public String clientSecret;
    public String redirectUri;
    public String accessToken;
    public String refreshToken;

    public boolean hasApplication() {
        return notBlank(clientId) && notBlank(clientSecret);
    }

    public boolean hasTokens() {
        return notBlank(accessToken) || notBlank(refreshToken);
    }

    public String getRedirectUri() {
        return notBlank(redirectUri) ? redirectUri.trim() : DefaultRedirectUri;
    }

    public void clearTokens() {
        accessToken = null;
        refreshToken = null;
    }

    public static boolean isSet(String value) {
        return notBlank(value);
    }

    static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
