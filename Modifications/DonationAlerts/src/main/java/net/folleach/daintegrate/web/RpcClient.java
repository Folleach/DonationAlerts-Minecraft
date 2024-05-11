package net.folleach.daintegrate.web;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.reflect.TypeToken;
import net.folleach.daintegrate.Pair;
import net.folleach.daintegrate.listeners.IListener;
import org.kurento.jsonrpc.DefaultJsonRpcHandler;
import org.kurento.jsonrpc.Transaction;
import org.kurento.jsonrpc.client.JsonRpcClient;
import org.kurento.jsonrpc.client.JsonRpcClientNettyWebSocket;
import org.kurento.jsonrpc.client.JsonRpcWSConnectionListener;
import org.kurento.jsonrpc.message.Request;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class RpcClient {
    private final Gson gson = new Gson();
    private final JsonRpcClient client;
    private final HashMap<String, Pair<IListener<Object>, Type>> handlers = new HashMap<>();
    private final IListener<String> log;
    private RpcClientStatus status = RpcClientStatus.NotConnected;

    public RpcClient(String url, IListener<RpcClientStatus> statusListener, IListener<String> log) throws URISyntaxException {
        this.log = log;
        client = new JsonRpcClientNettyWebSocket(url, new JsonRpcWSConnectionListener() {
            @Override
            public void connected() {
                status = RpcClientStatus.Connected;
                statusListener.onValue(status);
            }

            @Override
            public void connectionFailed() {
                status = RpcClientStatus.NotConnected;
                statusListener.onValue(status);
            }

            @Override
            public void disconnected() {
                status = RpcClientStatus.NotConnected;
                statusListener.onValue(status);
            }

            @Override
            public void reconnected(boolean sameServer) {
                status = RpcClientStatus.Connected;
                statusListener.onValue(status);
            }

            @Override
            public void reconnecting() {
            }
        });

        client.setServerRequestHandler(new DefaultJsonRpcHandler<Object>() {
            @Override
            public void handleRequest(Transaction transaction, Request<Object> request) throws Exception {
                log.onValue("rpc receive event: " + request.getMethod());
                var handler = handlers.get(request.getMethod());
                List<Object> list = gson.fromJson((JsonArray)request.getParams(), handler.getSecond());
                handler.getFirst().onValue(list.get(0));
            }
        });
    }

    @SuppressWarnings("unchecked")
    public <T> void setHandler(String method, IListener<T> handler, Class<T> type) {
        var t = TypeToken.getParameterized(List.class, type).getType();
        handlers.put(method, new Pair<>((IListener<Object>)handler, t));
    }

    public <TReq, TRes> void send(String method, TReq request) {
        var items = new ArrayList<TReq>();
        items.add(request);
        try {
            var json = client.sendRequest(method, items);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public CompletableFuture<Optional<RpcClientStatus>> connect() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                client.connect();
                return Optional.of(RpcClientStatus.Connected);
            } catch (IOException | RuntimeException e) {
                log.onValue("failed to connect to the web config: " + e.getMessage());
                return Optional.of(status);
            }
        });
    }
}
