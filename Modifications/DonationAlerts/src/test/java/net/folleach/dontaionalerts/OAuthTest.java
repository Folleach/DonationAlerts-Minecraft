package net.folleach.dontaionalerts;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class OAuthTest {
    @TempDir
    Path dir;

    @Test
    void setAcceptsBothValuesOrOneAtATime() throws Exception {
        var store = new OAuthCredentialsStore(dir.resolve(".donation-alerts-oauth"));

        var c = store.applyCopiedText("  12345\n");
        assertEquals("12345", c.clientId);
        assertFalse(c.hasApplication());

        c = store.applyCopiedText("AbCdEf0123456789secret");
        assertEquals("AbCdEf0123456789secret", c.clientSecret);
        assertTrue(c.hasApplication());

        c.accessToken = "a";
        c.refreshToken = "r";
        store.save(c);
        assertEquals("r", store.load().refreshToken);

        // the same values again keep the tokens
        c = store.applyCopiedText("12345 AbCdEf0123456789secret");
        assertEquals("r", c.refreshToken);

        // another application drops the tokens
        c = store.applyCopiedText("777:otherSecret");
        assertEquals("777", c.clientId);
        assertEquals("otherSecret", c.clientSecret);
        assertNull(c.accessToken);
        assertNull(store.load().refreshToken);
        assertEquals(OAuthCredentials.DefaultRedirectUri, store.load().getRedirectUri());
    }

    @Test
    void authorizeUrlContainsEverything() {
        var c = new OAuthCredentials();
        c.clientId = "123";
        c.clientSecret = "s";
        var url = DonationAlertsApi.authorizeUrl(c, "st");
        assertEquals("https://www.donationalerts.com/oauth/authorize?client_id=123"
                + "&redirect_uri=http%3A%2F%2Flocalhost%3A17846%2Fdaintegrate%2Fcallback"
                + "&response_type=code&scope=oauth-user-show+oauth-donation-subscribe&state=st", url);
    }

    @Test
    void callbackServerReturnsCodeForMatchingState() throws Exception {
        var redirect = "http://127.0.0.1:17999/daintegrate/callback";
        try (var server = new OAuthCallbackServer(redirect)) {
            var code = CompletableFuture.supplyAsync(() -> {
                try {
                    return server.awaitCode("good", Duration.ofSeconds(10));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            var http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
            var wrongPath = http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:17999/favicon.ico")).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(404, wrongPath.statusCode());
            var wrongState = http.send(HttpRequest.newBuilder(URI.create(redirect + "?code=x&state=bad")).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(400, wrongState.statusCode());
            var ok = http.send(HttpRequest.newBuilder(URI.create(redirect + "?code=the%20code&state=good")).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, ok.statusCode());
            assertEquals("the code", code.get());
        }
    }
}
