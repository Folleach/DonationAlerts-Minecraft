package net.folleach.daintegrate.fabric;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.folleach.daintegrate.Constants;
import net.folleach.daintegrate.DonationAlertsIntegrate;
import net.folleach.daintegrate.DonationAlertsIntegrateFactory;
import net.folleach.daintegrate.EventProcessor;
import net.folleach.daintegrate.configurations.sources.FileConfigurationSource;
import net.folleach.daintegrate.listeners.DonationAlertsEventListener;
import net.folleach.dontaionalerts.DonationAlertsClient;
import net.folleach.dontaionalerts.OAuthCredentials;
import net.folleach.dontaionalerts.OAuthCredentialsStore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

public class ClientEntryPoint implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.ModId);
    private static FileConfigurationSource configurationSource = null;
    private static final String LegacyTokenFileName = ".donation-alerts-token";
    private final OAuthCredentialsStore credentialsStore = new OAuthCredentialsStore(
            Path.of(System.getProperty("user.home"), Constants.CredentialsFileName));
    private DonationAlertsClient client;

    @Override
    public void onInitializeClient() {
        configurationSource = null;
        try {
            configurationSource = DonationAlertsIntegrateFactory.create(
                    "donation-alerts-integrate",
                    "settings.yaml",
                    LOGGER::info);
        } catch (IOException e) {
            LOGGER.error("failed to initialize donation-alerts-integrate", e);
        }

        DonationAlertsIntegrate.configure(Constants.ModId, Constants.ModUrl)
                .registerHandler(new MessageHandler())
                .registerHandler(new CommandHandler());

        configurationSource.addListener(settings -> {
            var player = MinecraftClient.getInstance().player;
            if (player == null)
                return;
            if (settings.disableSettingsUpdateMessage)
                return;
            player.sendMessage(getPrefix().append("settings updated with ")
                    .append(String.valueOf(settings.triggers == null ? 0 : settings.triggers.length))
                    .append(" triggers")
            );
        });

        var eventProcessor = new EventProcessor();
        var listener = new DonationAlertsEventListener(eventProcessor);
        client = new DonationAlertsClient(
                credentialsStore,
                listener,
                status -> {
                    LOGGER.info(status);
                    sendFromAnyThread(getPrefix().append(status));
                },
                ClientEntryPoint::openAuthorizationPage);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> registerCommands(dispatcher));

        ClientTickEvents.END_CLIENT_TICK.register(t -> {
            eventProcessor.evalute();
        });

        ClientPlayConnectionEvents.JOIN.register(new ClientPlayConnectionEvents.Join() {
            @Override
            public void onPlayReady(ClientPlayNetworkHandler handler, PacketSender sender, MinecraftClient client) {
                configurationSource.startListening();
                var player = MinecraftClient.getInstance().player;
                if (player == null)
                    return;
                var current = configurationSource.getCurrent();
                if (current == null || current.disableWelcomeMessage)
                    return;
                sendWelcomeMessage(player);
            }
        });
    }

    private void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommandManager.literal("da")
                .then(ClientCommandManager.literal("set")
                        .executes(this::setCommand)
                )
                .then(ClientCommandManager.literal("connect")
                        .executes(this::connectCommand)
                )
                .then(ClientCommandManager.literal("disconnect")
                        .executes(this::disconnectCommand)
                )
                .then(ClientCommandManager.literal("status")
                        .executes(this::statusCommand)
                )
        );
    }

    private int statusCommand(CommandContext<FabricClientCommandSource> context) {
        context.getSource().getPlayer().sendMessage(getPrefix().append(client.getConnected() ? "Connected" : "Not connected"));
        return 0;
    }

    private int disconnectCommand(CommandContext<FabricClientCommandSource> context) {
        client.disconnect();
        context.getSource().getPlayer().sendMessage(getPrefix().append("Disconnected"));
        return 0;
    }

    private int connectCommand(CommandContext<FabricClientCommandSource> context) {
        var player = context.getSource().getPlayer();
        OAuthCredentials credentials;
        try {
            credentials = credentialsStore.load();
        } catch (IOException e) {
            LOGGER.error("failed to read " + credentialsStore.getFile(), e);
            player.sendMessage(getPrefix().append("Failed to read " + credentialsStore.getFile()).formatted(Formatting.DARK_RED));
            return 1;
        }
        if (!credentials.hasApplication()) {
            sendApplicationNotSetMessage(player, credentials);
            return 1;
        }
        if (client.getConnected()) {
            player.sendMessage(getPrefix().append("Already connected"));
            return 0;
        }
        player.sendMessage(getPrefix().append("Connecting..."));
        client.connect().whenComplete((ignored, error) -> {
            if (error == null)
                return; // the status listener reports success
            var cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
            if (cause instanceof DonationAlertsClient.MissingApplicationException) {
                runOnClient(p -> sendApplicationNotSetMessage(p, new OAuthCredentials()));
                return;
            }
            LOGGER.warn("failed to connect to DonationAlerts", cause);
            sendFromAnyThread(getPrefix().append("Failed to connect: " + cause.getMessage()).formatted(Formatting.DARK_RED));
        });
        return 0;
    }

    private int setCommand(CommandContext<FabricClientCommandSource> context) {
        var player = context.getSource().getPlayer();
        var text = new net.minecraft.client.util.Clipboard().getClipboard(0, (e, d) -> {
            player.sendMessage(getPrefix().append("Unable to read the clipboard... Put client_id and client_secret to the file: " + credentialsStore.getFile()));
        });
        if (text == null || text.trim().length() < 3) {
            player.sendMessage(getPrefix().append("The copied text does not look like a Client ID or a Client secret"));
            return 1;
        }
        OAuthCredentials credentials;
        try {
            credentials = credentialsStore.applyCopiedText(text);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.error("failed to save " + credentialsStore.getFile(), e);
            player.sendMessage(getPrefix().append("Failed to save " + credentialsStore.getFile()).formatted(Formatting.DARK_RED));
            return 1;
        }
        player.sendMessage(getPrefix()
                .append("Client ID: ")
                .append(state(OAuthCredentials.isSet(credentials.clientId)))
                .append(", Client secret: ")
                .append(state(OAuthCredentials.isSet(credentials.clientSecret))));
        if (credentials.hasApplication()) {
            if (!credentials.hasTokens())
                client.disconnect(); // another application: the old connection is no longer valid
            player.sendMessage(getPrefix().append("The application is set, now run /da connect"));
        } else {
            player.sendMessage(getPrefix().append("Copy the missing value and run /da set again"));
        }
        return 0;
    }

    private static MutableText state(boolean isSet) {
        return isSet
                ? Text.literal("set").formatted(Formatting.GREEN)
                : Text.literal("missing").formatted(Formatting.RED);
    }

    private void sendApplicationNotSetMessage(ClientPlayerEntity player, OAuthCredentials credentials) {
        var redirectUri = credentials.getRedirectUri();
        if (Files.exists(Path.of(System.getProperty("user.home"), LegacyTokenFileName)))
            player.sendMessage(getPrefix().append("The old widget token is no longer supported by DonationAlerts, the mod now uses the official API.").formatted(Formatting.YELLOW));
        player.sendMessage(getPrefix()
                .append("1. Create an application on ")
                .append(Text.literal("DonationAlerts")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, Constants.ApplicationsUrl)))
                        .formatted(Formatting.AQUA))
                .append(" with redirect URL ")
                .append(Text.literal(redirectUri)
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, redirectUri)))
                        .formatted(Formatting.GRAY))
                .append(" (click to copy)"));
        player.sendMessage(getPrefix().append("2. Copy its Client ID and run /da set, then copy its Client secret and run /da set"));
        player.sendMessage(getPrefix()
                .append("3. Run /da connect and allow access in the browser. ")
                .append(Text.literal("Learn more")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, Constants.GuideToSetToken)))
                        .formatted(Formatting.AQUA)));
    }

    private static void openAuthorizationPage(String url) {
        sendFromAnyThread(getPrefix()
                .append("Allow access in the browser. If it did not open, ")
                .append(Text.literal("click here")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)))
                        .formatted(Formatting.AQUA)));
        MinecraftClient.getInstance().execute(() -> Util.getOperatingSystem().open(url));
    }

    private static void sendFromAnyThread(Text text) {
        runOnClient(player -> player.sendMessage(text));
    }

    private static void runOnClient(Consumer<ClientPlayerEntity> action) {
        var minecraft = MinecraftClient.getInstance();
        minecraft.execute(() -> {
            var player = minecraft.player;
            if (player != null)
                action.accept(player);
        });
    }

    private static void sendWelcomeMessage(ClientPlayerEntity player) {
        player.sendMessage(getPrefix()
                .append("Settings stored in ")
                .append(Text
                        .literal("donation-alerts-integrate/settings.yaml")
                        .formatted(Formatting.GRAY)
                )
                .append(Text.literal(". "))
                .append(Text.literal("Click to open")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, "donation-alerts-integrate/settings.yaml")))
                        .formatted(Formatting.AQUA)
                )
        );
        player.sendMessage(getPrefix()
                .append("Click ")
                .append(Text.literal("here")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, Constants.GuideToConfiguration)))
                        .formatted(Formatting.AQUA)
                )
                .append(" to open manual")
        );
    }

    private static MutableText getPrefix() {
        return Text.literal("[")
                .append(Text
                        .literal("DA Integrate")
                        .formatted(Formatting.GOLD)
                )
                .append("] ");
    }
}
