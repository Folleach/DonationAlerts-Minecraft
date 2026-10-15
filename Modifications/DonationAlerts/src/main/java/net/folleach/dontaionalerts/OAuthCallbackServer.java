package net.folleach.dontaionalerts;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Minimal one-shot HTTP server on the loopback interface that receives the OAuth redirect.
 * Uses only java.base, so it works in any Java runtime Minecraft is launched with.
 */
public class OAuthCallbackServer implements AutoCloseable {
    private final ServerSocket server;
    private final String path;

    public OAuthCallbackServer(String redirectUri) throws IOException {
        var uri = URI.create(redirectUri);
        var host = uri.getHost();
        if (!"localhost".equalsIgnoreCase(host) && !"127.0.0.1".equals(host))
            throw new IOException("redirect_uri must point to localhost or 127.0.0.1, got " + redirectUri);
        var port = uri.getPort() == -1 ? 80 : uri.getPort();
        path = uri.getPath() == null || uri.getPath().isEmpty() ? "/" : uri.getPath();
        server = new ServerSocket(port, 10, InetAddress.getByName("127.0.0.1"));
    }

    /**
     * Waits for the browser to come back with ?code=...&amp;state=...
     *
     * @return the authorization code
     */
    public String awaitCode(String expectedState, Duration timeout) throws IOException {
        var deadline = System.nanoTime() + timeout.toNanos();
        while (true) {
            var left = deadline - System.nanoTime();
            if (left <= 0)
                throw new IOException("timed out waiting for authorization in the browser");
            server.setSoTimeout((int) Math.max(1, Math.min(Integer.MAX_VALUE, left / 1_000_000)));
            Socket socket;
            try {
                socket = server.accept();
            } catch (SocketTimeoutException e) {
                throw new IOException("timed out waiting for authorization in the browser");
            }
            try (socket) {
                socket.setSoTimeout(10_000);
                var reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1));
                var requestLine = reader.readLine();
                String line;
                while ((line = reader.readLine()) != null && !line.isEmpty()) {
                    // skip headers
                }
                if (requestLine == null)
                    continue;
                var parts = requestLine.split(" ");
                if (parts.length < 2 || !"GET".equals(parts[0])) {
                    respond(socket.getOutputStream(), 405, "Method not allowed");
                    continue;
                }
                var target = URI.create("http://localhost" + parts[1]);
                if (!path.equals(target.getPath())) {
                    respond(socket.getOutputStream(), 404, "Not found");
                    continue;
                }
                var query = parseQuery(target.getRawQuery());
                if (query.containsKey("error")) {
                    respond(socket.getOutputStream(), 200, "Authorization was not granted. You can close this tab.");
                    throw new IOException("authorization was not granted: " + query.get("error"));
                }
                if (!expectedState.equals(query.get("state"))) {
                    respond(socket.getOutputStream(), 400, "Unexpected state. Run /da connect again.");
                    continue;
                }
                var code = query.get("code");
                if (code == null || code.isEmpty()) {
                    respond(socket.getOutputStream(), 400, "No authorization code in the request.");
                    continue;
                }
                respond(socket.getOutputStream(), 200, "DonationAlerts is connected. You can close this tab and return to Minecraft.");
                return code;
            }
        }
    }

    private static void respond(OutputStream out, int status, String message) throws IOException {
        var body = "<!doctype html><html><head><meta charset=\"utf-8\"><title>DA Integrate</title></head>"
                + "<body style=\"font-family:sans-serif;padding:2em\"><p>" + message + "</p></body></html>";
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        var reason = status == 200 ? "OK" : status == 404 ? "Not Found" : status == 405 ? "Method Not Allowed" : "Bad Request";
        var head = "HTTP/1.1 " + status + " " + reason + "\r\n"
                + "Content-Type: text/html; charset=utf-8\r\n"
                + "Content-Length: " + bytes.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        out.write(bytes);
        out.flush();
    }

    static Map<String, String> parseQuery(String rawQuery) {
        var result = new HashMap<String, String>();
        if (rawQuery == null || rawQuery.isEmpty())
            return result;
        for (var pair : rawQuery.split("&")) {
            var index = pair.indexOf('=');
            var key = index < 0 ? pair : pair.substring(0, index);
            var value = index < 0 ? "" : pair.substring(index + 1);
            result.put(URLDecoder.decode(key, StandardCharsets.UTF_8), URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return result;
    }

    @Override
    public void close() throws IOException {
        server.close();
    }
}
