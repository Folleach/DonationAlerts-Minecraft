package net.folleach.daintegrate.web;

import net.folleach.daintegrate.DonationAlertsIntegrate;
import net.folleach.daintegrate.IConfigurationSource;
import net.folleach.daintegrate.None;
import net.folleach.daintegrate.configurations.SettingsDto;
import net.folleach.daintegrate.configurations.WebDto;
import net.folleach.daintegrate.configurations.sources.FileConfigurationSource;
import net.folleach.daintegrate.listeners.IListener;
import net.folleach.daintegrate.web.fieldwise.FieldWiseApplier;
import net.folleach.daintegrate.web.fieldwise.FieldWiseSet;
import net.folleach.daintegrate.web.models.ConfirmSessionRequest;
import net.folleach.daintegrate.web.models.ConfirmSessionResponse;
import net.folleach.daintegrate.web.models.CreateSessionResponse;
import net.folleach.daintegrate.web.rpcmodels.*;
import net.folleach.dontaionalerts.ReadOnlyDonationAlertsEvent;

import java.net.URISyntaxException;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class WebConfigurationSource implements IConfigurationSource {
    private final FileConfigurationSource original;
    private final IListener<String> log;
    private final WebClient web = new WebClient(DonationAlertsIntegrate.WebConfigUrl);
    private final RpcClient rpc;
    private StateEnum state = StateEnum.Undefined;
    private String sessionId = null;
    private String token = null;
    private boolean initialized = false;
    private boolean connected = false;

    public WebConfigurationSource(FileConfigurationSource source, IListener<String> log) throws URISyntaxException {
        original = source;
        this.log = log;
        rpc = new RpcClient(DonationAlertsIntegrate.WebConfigWs, value -> {
            connected = value == RpcClientStatus.Connected;
            if (value == RpcClientStatus.NotConnected)
                initialized = false;
            log.onValue("change web config status to: " + value.toString());
        }, log);
        rpc.setHandler(RpcMethodName.State, this::setRpcState, RpcState.class);
        rpc.setHandler(RpcMethodName.SettingsRequest, this::settingsRequest, None.class);
        rpc.setHandler(RpcMethodName.ModInfoRequest, this::modInfoRequest, None.class);
        rpc.setHandler(RpcMethodName.SettingsFieldwiseSet, this::fieldwiseSet, FieldWiseSet.class);
        rpc.setHandler(RpcMethodName.AutocompleteRequest, this::autocomplete, AutocompleteRequest.class);
        rpc.setHandler(RpcMethodName.TriggerExecuteRequest, this::executeTrigger, TriggerExecuteRequest.class);
        rpc.setHandler("hello", value -> log.onValue("recv message: " + value.message), HelloResponse.class);
        original.addListener(value -> CompletableFuture.runAsync(() -> {
            if (!connected)
                return;
            // note: level 1
            // this object requires for remove web field from settings,
            // because this field has minecraft token that should identify only one minecraft client (secret)
            var dto = new SettingsDto();
            dto.disableWelcomeMessage = value.disableWelcomeMessage;
            dto.disableSettingsUpdateMessage = value.disableSettingsUpdateMessage;
            dto.triggers = value.triggers;
            rpc.send(RpcMethodName.SettingsUpdate, dto);
        }));
    }

    @Override
    public CompletableFuture<Boolean> startListening() {
        if (initialized)
            return CompletableFuture.completedFuture(true);
        initialized = true;
        var webConfig = original.getCurrent();
        if (webConfig.web == null || !webConfig.web.hasWeb())
        {
            log.onValue("trying to generate new session");
            return CompletableFuture.supplyAsync(() -> {
                var response = web.Post("/api/sessions/create", None.Instance, CreateSessionResponse.class);
                if (response.isEmpty() || response.get().HasError)
                {
                    log.onValue("failed to generate new session");
                    initialized = false;
                    return false;
                }
                sessionId = response.get().Value.Id;
                log.onValue("a new session has been created: " + sessionId);
                return true;
            });
        }
        log.onValue("take current session with id: " + webConfig.web.sessionId);
        sessionId = webConfig.web.sessionId;
        token = webConfig.web.minecraftToken;
        return connect().thenApply(e -> e.filter(rpcClientStatus -> rpcClientStatus == RpcClientStatus.Connected).isPresent());
    }

    @Override
    public void stopListening() {

    }

    @Override
    public void addListener(IListener<SettingsDto> listener) {

    }

    public String getSessionId() {
        return sessionId;
    }

    public CompletableFuture<Boolean> confirm(String code) {
        var response = web.Post("/api/sessions/confirm", new ConfirmSessionRequest(sessionId, code), ConfirmSessionResponse.class);
        if (response.isEmpty() || response.get().HasError)
            return CompletableFuture.completedFuture(false);
        token = response.get().Value.minecraftToken;
        var current = original.getCurrent();
        var webConfig = new WebDto();
        webConfig.minecraftToken = token;
        webConfig.sessionId = sessionId;
        current.web = webConfig;
        original.save(current);
        return connect().thenApply(e -> e.filter(rpcClientStatus -> rpcClientStatus == RpcClientStatus.Connected).isPresent());
    }

    @Override
    public SettingsDto getCurrent() {
        return null;
    }

    public boolean isConnected() {
        return connected;
    }

    private CompletableFuture<Optional<RpcClientStatus>> connect() {
        return rpc.connect();
    }

    // rpc handlers
    private void executeTrigger(TriggerExecuteRequest request) {
        if (request.event == null)
            return;
        var mod = DonationAlertsIntegrate.Instance;
        DonationAlertsIntegrate
                .getTriggers()
                .filter(trigger -> trigger.id.equals(request.id))
                .forEach(trigger -> mod.execute(new ReadOnlyDonationAlertsEvent(request.event), trigger));
    }

    private void autocomplete(AutocompleteRequest value) {
        var autocomplete = DonationAlertsIntegrate.getAutocomplete(value.autocompleteId);
        if (autocomplete == null)
            return;
        // be aware: only string currently supported
        var result = autocomplete.complete(value.input);
        var response = new AutocompleteResponse();
        response.requestId = value.requestId;
        response.completions = (String[]) result;
        rpc.send(RpcMethodName.AutocompleteResponse, response);
    }

    private void modInfoRequest(None value) {
        CompletableFuture.runAsync(() -> {
            if (!connected)
                return;
            rpc.send(RpcMethodName.ModInfoUpdate, DonationAlertsIntegrate.generateModInfo());
        });
    }

    private void settingsRequest(None value) {
        CompletableFuture.runAsync(() -> {
            if (!connected || state != StateEnum.Established)
                return;
            rpc.send(RpcMethodName.SettingsUpdate, original.getCurrent());
        });
    }

    private void fieldwiseSet(FieldWiseSet value) {
        var settings = original.getCurrent();
        var result = FieldWiseApplier.apply(settings, value);
        if (!result)
        {
            log.onValue("[fieldwise] fail to edit field: " + value.context);
            return;
        }
        log.onValue("[fieldwise] successfully edited field: " + value.context);
        original.save(settings);
    }

    private void setRpcState(RpcState value) {
        log.onValue("change state to: " + value.state);
        state = value.getStateEnum();
        if (value.getStateEnum() == StateEnum.ReadyToInit) {
            rpc.send(RpcMethodName.Join, new JoinRequest("minecraft", sessionId, token));
        }
        if (value.getStateEnum() == StateEnum.Established) {
            rpc.send(RpcMethodName.SettingsUpdate, original.getCurrent());
            rpc.send(RpcMethodName.ModInfoUpdate, DonationAlertsIntegrate.generateModInfo());
        }
    }
}
