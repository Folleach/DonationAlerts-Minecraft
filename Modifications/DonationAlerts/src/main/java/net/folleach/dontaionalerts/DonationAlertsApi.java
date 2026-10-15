package net.folleach.dontaionalerts;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Official DonationAlerts API v1: OAuth 2.0 and REST.
 * https://www.donationalerts.com/apidoc
 */
public class DonationAlertsApi {
    public static final String BaseUrl = "https://www.donationalerts.com";
    public static final String AuthorizeUrl = BaseUrl + "/oauth/authorize";
    public static final String TokenUrl = BaseUrl + "/oauth/token";
    public static final String UserUrl = BaseUrl + "/api/v1/user/oauth";
    public static final String SubscribeUrl = BaseUrl + "/api/v1/centrifuge/subscribe";
    public static final String Scopes = "oauth-user-show oauth-donation-subscribe";

    private static final Gson gson = new Gson();
    private final HttpClient http;
    private final String baseUrl;

    public DonationAlertsApi() {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .proxy(ProxySelector.getDefault())
                .build(), BaseUrl);
    }

    /**
     * @param baseUrl {@link #BaseUrl}, or another server for tests
     */
    public DonationAlertsApi(HttpClient http, String baseUrl) {
        this.http = http;
        this.baseUrl = baseUrl;
    }

    public HttpClient getHttpClient() {
        return http;
    }

    public static String authorizeUrl(OAuthCredentials credentials, String state) {
        return authorizeUrl(AuthorizeUrl, credentials, state);
    }

    public String getAuthorizeUrl(OAuthCredentials credentials, String state) {
        return authorizeUrl(baseUrl + "/oauth/authorize", credentials, state);
    }

    private static String authorizeUrl(String authorizeUrl, OAuthCredentials credentials, String state) {
        var query = new LinkedHashMap<String, String>();
        query.put("client_id", credentials.clientId);
        query.put("redirect_uri", credentials.getRedirectUri());
        query.put("response_type", "code");
        query.put("scope", Scopes);
        query.put("state", state);
        return authorizeUrl + "?" + form(query);
    }

    public TokenResponse exchangeCode(OAuthCredentials credentials, String code) throws IOException, InterruptedException {
        var body = new LinkedHashMap<String, String>();
        body.put("grant_type", "authorization_code");
        body.put("client_id", credentials.clientId);
        body.put("client_secret", credentials.clientSecret);
        body.put("redirect_uri", credentials.getRedirectUri());
        body.put("code", code);
        return requestToken(body);
    }

    public TokenResponse refresh(OAuthCredentials credentials) throws IOException, InterruptedException {
        var body = new LinkedHashMap<String, String>();
        body.put("grant_type", "refresh_token");
        body.put("refresh_token", credentials.refreshToken);
        body.put("client_id", credentials.clientId);
        body.put("client_secret", credentials.clientSecret);
        body.put("scope", Scopes);
        return requestToken(body);
    }

    public UserInfo getUser(String accessToken) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/user/oauth"))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();
        var json = send(request);
        var data = json.getAsJsonObject("data");
        if (data == null)
            throw new IOException("unexpected response from " + request.uri());
        return gson.fromJson(data, UserInfo.class);
    }

    /**
     * @return token for the channel, to be sent in the Centrifugo subscribe command
     */
    public String subscribe(String accessToken, String channel, String centrifugoClientId) throws IOException, InterruptedException {
        var body = new JsonObject();
        var channels = new JsonArray();
        channels.add(channel);
        body.add("channels", channels);
        body.addProperty("client", centrifugoClientId);
        var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/centrifuge/subscribe"))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        var json = send(request);
        var result = json.getAsJsonArray("channels");
        if (result != null) {
            for (var item : result) {
                var obj = item.getAsJsonObject();
                if (channel.equals(obj.get("channel").getAsString()))
                    return obj.get("token").getAsString();
            }
        }
        throw new IOException("no token for channel " + channel + " in subscribe response");
    }

    private TokenResponse requestToken(Map<String, String> body) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(baseUrl + "/oauth/token"))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(form(body)))
                .build();
        var json = send(request);
        var token = gson.fromJson(json, TokenResponse.class);
        if (token.access_token == null || token.access_token.isEmpty())
            throw new IOException("token response does not contain access_token");
        return token;
    }

    private JsonObject send(HttpRequest request) throws IOException, InterruptedException {
        var response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        var status = response.statusCode();
        if (status == 401 || status == 403)
            throw new UnauthorizedException(request.uri() + " answered " + status);
        if (status == 400 && request.uri().getPath().equals("/oauth/token"))
            throw new UnauthorizedException("token request rejected: " + shorten(response.body()));
        if (status < 200 || status >= 300)
            throw new IOException(request.uri() + " answered " + status + ": " + shorten(response.body()));
        try {
            return new JsonParser().parse(response.body()).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IOException("invalid JSON from " + request.uri(), e);
        }
    }

    private static String shorten(String text) {
        if (text == null)
            return "";
        return text.length() > 300 ? text.substring(0, 300) + "..." : text;
    }

    static String form(Map<String, String> values) {
        return values.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue() == null ? "" : e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    public static class TokenResponse {
        public String token_type;
        public long expires_in;
        public String access_token;
        public String refresh_token;
    }

    public static class UserInfo {
        public long id;
        public String code;
        public String name;
        public String socket_connection_token;
    }

    /**
     * The access token or the refresh token is no longer accepted.
     */
    public static class UnauthorizedException extends IOException {
        public UnauthorizedException(String message) {
            super(message);
        }
    }
}
