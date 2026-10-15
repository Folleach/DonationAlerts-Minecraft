package net.folleach.dontaionalerts;

import com.google.gson.JsonObject;
import net.folleach.daintegrate.listeners.IListener;

import java.io.IOException;
import java.net.URI;
import java.net.http.WebSocket;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Receives donations through the official DonationAlerts API v1:
 * OAuth 2.0 (authorization code) for the player's own application, then the Centrifugo websocket.
 */
public class DonationAlertsClient {
    public static final String CentrifugoUrl = "wss://centrifugo.donationalerts.com/connection/websocket";

    private static final Duration ReplyTimeout = Duration.ofSeconds(20);
    private static final Duration AuthorizationTimeout = Duration.ofMinutes(5);
    private static final long PingIntervalSeconds = 25;
    private static final long[] ReconnectDelaysSeconds = {5, 10, 20, 40, 60};

    private final OAuthCredentialsStore store;
    private final DonationAlertsApi api;
    private final String centrifugoUrl;
    private final IListener<DonationAlertsEvent> eventListener;
    private final IListener<String> statusListener;
    private final IListener<String> browserOpener;

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        var thread = new Thread(r, "DonationAlerts client");
        thread.setDaemon(true);
        return thread;
    });
    private final ConcurrentHashMap<Integer, CompletableFuture<JsonObject>> pendingReplies = new ConcurrentHashMap<>();
    private final AtomicInteger commandId = new AtomicInteger();

    private volatile boolean wanted;
    private volatile boolean subscribed;
    private volatile int generation;
    private volatile WebSocket socket;
    private volatile ScheduledFuture<?> pingTask;
    private CompletableFuture<Void> connecting;
    private int reconnectAttempt;

    /**
     * @param store          where the player's application credentials and tokens live
     * @param eventListener  receives donations (called on a background thread)
     * @param statusListener human readable status for the player (called on a background thread)
     * @param browserOpener  asked to open the authorization page in a browser (called on a background thread)
     */
    public DonationAlertsClient(OAuthCredentialsStore store,
                                IListener<DonationAlertsEvent> eventListener,
                                IListener<String> statusListener,
                                IListener<String> browserOpener) {
        this(store, new DonationAlertsApi(), CentrifugoUrl, eventListener, statusListener, browserOpener);
    }

    /**
     * For tests: another API server and Centrifugo address.
     */
    public DonationAlertsClient(OAuthCredentialsStore store,
                                DonationAlertsApi api,
                                String centrifugoUrl,
                                IListener<DonationAlertsEvent> eventListener,
                                IListener<String> statusListener,
                                IListener<String> browserOpener) {
        this.store = store;
        this.api = api;
        this.centrifugoUrl = centrifugoUrl;
        this.eventListener = eventListener;
        this.statusListener = statusListener;
        this.browserOpener = browserOpener;
    }

    /**
     * Connects in the background. Opens the browser for authorization when there are no valid tokens yet.
     *
     * @return completes when donations are being received, or fails with the reason
     * ({@link MissingApplicationException} when the player has not set the application yet)
     */
    public synchronized CompletableFuture<Void> connect() {
        if (connecting != null && !connecting.isDone())
            return connecting;
        if (getConnected())
            return CompletableFuture.completedFuture(null);
        wanted = true;
        reconnectAttempt = 0;
        var current = ++generation;
        var future = new CompletableFuture<Void>();
        connecting = future;
        executor.execute(() -> {
            try {
                establish(current, true);
                future.complete(null);
            } catch (Throwable e) {
                if (current == generation)
                    wanted = false;
                future.completeExceptionally(e);
            }
        });
        return future;
    }

    public synchronized void disconnect() {
        wanted = false;
        generation++;
        if (connecting != null && !connecting.isDone())
            connecting.completeExceptionally(new IOException("disconnected"));
        closeSocket();
    }

    public boolean getConnected() {
        var ws = socket;
        return subscribed && ws != null && !ws.isInputClosed() && !ws.isOutputClosed();
    }

    private void establish(int current, boolean allowBrowser) throws Exception {
        closeSocket();
        var credentials = store.load();
        if (!credentials.hasApplication())
            throw new MissingApplicationException();

        var user = authorize(credentials, allowBrowser);
        ensureCurrent(current);

        var ws = api.getHttpClient()
                .newWebSocketBuilder()
                .connectTimeout(ReplyTimeout)
                .buildAsync(URI.create(centrifugoUrl), new SocketListener(current))
                .get(ReplyTimeout.toSeconds(), TimeUnit.SECONDS);
        socket = ws;
        ensureCurrent(current);

        var connectReply = request(ws, id -> CentrifugoMessages.connect(id, user.socket_connection_token));
        var result = connectReply.getAsJsonObject("result");
        if (result == null || !result.has("client"))
            throw new IOException("Centrifugo did not return a client id");
        var clientId = result.get("client").getAsString();

        var channel = "$alerts:donation_" + user.id;
        var channelToken = api.subscribe(credentials.accessToken, channel, clientId);
        request(ws, id -> CentrifugoMessages.subscribe(id, channel, channelToken));
        ensureCurrent(current);

        subscribed = true;
        reconnectAttempt = 0;
        pingTask = executor.scheduleAtFixedRate(() -> {
            var s = socket;
            if (s != null && !s.isOutputClosed())
                s.sendText(CentrifugoMessages.ping(commandId.incrementAndGet()), true);
        }, PingIntervalSeconds, PingIntervalSeconds, TimeUnit.SECONDS);
        statusListener.onValue("Connected to DonationAlerts as " + (user.name == null ? String.valueOf(user.id) : user.name));
    }

    /**
     * Makes sure credentials.accessToken is valid, refreshing it or asking the player to authorize.
     */
    private DonationAlertsApi.UserInfo authorize(OAuthCredentials credentials, boolean allowBrowser) throws Exception {
        if (OAuthCredentials.notBlank(credentials.accessToken)) {
            try {
                return api.getUser(credentials.accessToken);
            } catch (DonationAlertsApi.UnauthorizedException ignored) {
                // expired, try to refresh
            }
        }
        if (OAuthCredentials.notBlank(credentials.refreshToken)) {
            try {
                applyToken(credentials, api.refresh(credentials));
                return api.getUser(credentials.accessToken);
            } catch (DonationAlertsApi.UnauthorizedException e) {
                credentials.clearTokens();
                store.save(credentials);
            }
        }
        if (!allowBrowser)
            throw new DonationAlertsApi.UnauthorizedException("authorization expired, run the connect command again");

        var state = randomState();
        String code;
        try (var callback = new OAuthCallbackServer(credentials.getRedirectUri())) {
            var url = api.getAuthorizeUrl(credentials, state);
            statusListener.onValue("Authorize the application in your browser");
            browserOpener.onValue(url);
            code = callback.awaitCode(state, AuthorizationTimeout);
        }
        applyToken(credentials, api.exchangeCode(credentials, code));
        return api.getUser(credentials.accessToken);
    }

    private void applyToken(OAuthCredentials credentials, DonationAlertsApi.TokenResponse token) throws IOException {
        credentials.accessToken = token.access_token;
        if (OAuthCredentials.notBlank(token.refresh_token))
            credentials.refreshToken = token.refresh_token;
        store.save(credentials);
    }

    private JsonObject request(WebSocket ws, java.util.function.IntFunction<String> command) throws Exception {
        var id = commandId.incrementAndGet();
        var reply = new CompletableFuture<JsonObject>();
        pendingReplies.put(id, reply);
        try {
            ws.sendText(command.apply(id), true).get(ReplyTimeout.toSeconds(), TimeUnit.SECONDS);
            var message = reply.get(ReplyTimeout.toSeconds(), TimeUnit.SECONDS);
            var error = message.getAsJsonObject("error");
            if (error != null)
                throw new IOException("Centrifugo error: " + error);
            return message;
        } catch (TimeoutException e) {
            throw new IOException("no answer from Centrifugo");
        } catch (ExecutionException e) {
            throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
        } finally {
            pendingReplies.remove(id);
        }
    }

    private void ensureCurrent(int current) throws IOException {
        if (current != generation || !wanted)
            throw new IOException("disconnected");
    }

    private void closeSocket() {
        subscribed = false;
        var task = pingTask;
        if (task != null)
            task.cancel(false);
        pingTask = null;
        var ws = socket;
        socket = null;
        if (ws != null)
            ws.abort();
        pendingReplies.values().forEach(f -> f.completeExceptionally(new IOException("connection closed")));
        pendingReplies.clear();
    }

    private void onConnectionLost(WebSocket closed, int current, String reason) {
        if (closed != socket)
            return; // an old socket we already replaced
        pendingReplies.values().forEach(f -> f.completeExceptionally(new IOException("connection closed: " + reason)));
        executor.execute(() -> {
            if (closed != socket || current != generation || !wanted || !subscribed)
                return;
            closeSocket();
            scheduleReconnect(current, reason);
        });
    }

    private void scheduleReconnect(int current, String reason) {
        var delay = ReconnectDelaysSeconds[Math.min(reconnectAttempt, ReconnectDelaysSeconds.length - 1)];
        reconnectAttempt++;
        statusListener.onValue("Connection lost (" + reason + "), reconnecting in " + delay + "s");
        executor.schedule(() -> {
            if (current != generation || !wanted)
                return;
            try {
                establish(current, false);
            } catch (DonationAlertsApi.UnauthorizedException | MissingApplicationException e) {
                wanted = false;
                statusListener.onValue("Disconnected: " + e.getMessage());
            } catch (Exception e) {
                if (current == generation && wanted)
                    scheduleReconnect(current, e.getMessage());
            }
        }, delay, TimeUnit.SECONDS);
    }

    private void onMessage(String frame) {
        for (var message : CentrifugoMessages.split(frame)) {
            var id = CentrifugoMessages.replyId(message);
            if (id != 0) {
                var reply = pendingReplies.get(id);
                if (reply != null)
                    reply.complete(message);
                continue;
            }
            var donation = CentrifugoMessages.parseDonation(message);
            if (donation != null) {
                try {
                    eventListener.onValue(donation);
                } catch (RuntimeException e) {
                    statusListener.onValue("Failed to process donation: " + e);
                }
            }
        }
    }

    private static String randomState() {
        var bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        var builder = new StringBuilder();
        for (var b : bytes)
            builder.append(String.format("%02x", b));
        return builder.toString();
    }

    private class SocketListener implements WebSocket.Listener {
        private final int current;
        private final StringBuilder buffer = new StringBuilder();

        SocketListener(int current) {
            this.current = current;
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                var frame = buffer.toString();
                buffer.setLength(0);
                onMessage(frame);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            onConnectionLost(webSocket, current, "closed " + statusCode + (reason == null || reason.isEmpty() ? "" : " " + reason));
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            onConnectionLost(webSocket, current, String.valueOf(error.getMessage()));
        }
    }

    /**
     * The player has not set client_id and client_secret of their DonationAlerts application.
     */
    public static class MissingApplicationException extends IOException {
        public MissingApplicationException() {
            super("DonationAlerts application is not set");
        }
    }
}
