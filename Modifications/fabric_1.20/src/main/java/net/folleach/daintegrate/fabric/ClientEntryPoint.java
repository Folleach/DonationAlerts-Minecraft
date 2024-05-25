package net.folleach.daintegrate.fabric;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.impl.command.client.ClientCommandInternals;
import net.folleach.daintegrate.*;
import net.folleach.daintegrate.autocompete.CommandAutocomplete;
import net.folleach.daintegrate.handlers.CommandHandlerProperties;
import net.folleach.daintegrate.listeners.DonationAlertsEventListener;
import net.folleach.daintegrate.web.WebClient;
import net.folleach.daintegrate.web.models.CreateSessionResponse;
import net.folleach.dontaionalerts.DonationAlertsClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientCommandSource;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.command.CommandSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;

public class ClientEntryPoint implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.ModId);
    private static ConfigurationSourceCollection configurationSource = null;
    private DonationAlertsClient client;

    @Override
    public void onInitializeClient() {
        configurationSource = null;
        try {
            configurationSource = DonationAlertsIntegrateFactory.create(
                    "donation-alerts-integrate",
                    "settings.yaml",
                    LOGGER::info);
        } catch (IOException | URISyntaxException e) {
            LOGGER.error("failed to initialize donation-alerts-integrate", e);
        }

        DonationAlertsIntegrate.configure(Constants.ModId, Constants.ModUrl)
                .registerHandler(new MessageHandler(), null)
                .registerHandler(new CommandHandler(), c -> c.addAutocomplete(new FabricCommandAutocomplete(), "command"));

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

        var eventProcessor = new EventProcessor(LOGGER::info);
        DonationAlertsIntegrate.Instance.setExecutor(eventProcessor);
        var listener = new DonationAlertsEventListener(eventProcessor);
        try {
            client = new DonationAlertsClient(Constants.DonationAlertsEventServer, listener);
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        }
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
        dispatcher.register(ClientCommandManager
                .literal("da")
                .then(ClientCommandManager
                        .literal("set")
                        .executes(this::setCommand)
                )
                .then(ClientCommandManager
                        .literal("connect")
                        .executes(this::connectCommand)
                )
                .then(ClientCommandManager
                        .literal("confirm")
                        .then(ClientCommandManager
                                .argument("code", StringArgumentType.greedyString())
                                .executes(this::confirmCommand)
                        )
                )
                .then(ClientCommandManager
                        .literal("disconnect")
                        .executes(this::disconnectCommand)
                )
                .then(ClientCommandManager
                        .literal("status")
                        .executes(this::statusCommand)
                )
                .then(ClientCommandManager
                        .literal("edit")
                        .executes(this::editCommand)
                )
        );
    }

    private int statusCommand(CommandContext<FabricClientCommandSource> context) {
        var player = context.getSource().getPlayer();
        player.sendMessage(getPrefix().append("================================"));
        player.sendMessage(getPrefix().append("DonationAlerts: ").append(client.getConnected() ? "connected" : "not connected"));
        player.sendMessage(getPrefix().append("Web config: ").append(configurationSource.webConfigurationSource.isConnected() ? "connected" : "not connected"));
        player.sendMessage(getPrefix().append("Triggers count: ").append("" + configurationSource.fileConfigurationSource.getCurrent().triggers.length));
        player.sendMessage(getPrefix().append("================================"));
        return 0;
    }

    private int disconnectCommand(CommandContext<FabricClientCommandSource> context) {
        client.disconnect();
        return 0;
    }

    private int connectCommand(CommandContext<FabricClientCommandSource> context) {
        var home = System.getProperty("user.home");
        var token = "";
        try (BufferedReader br = new BufferedReader(new FileReader(new File(home, Constants.TokenFileName)))) {
            String line;
            while ((line = br.readLine()) != null && line.length() > 3) {
                token = line.trim();
            }
        } catch (FileNotFoundException e) {
            sendTokenNotFoundMessage(context.getSource().getPlayer());
            return 1;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        if (token.isEmpty())
        {
            sendTokenNotFoundMessage(context.getSource().getPlayer());
            return 1;
        }
        var connected = client.connect(token);
        if (connected)
            context.getSource().getPlayer().sendMessage(getPrefix().append("Successfully connected"));
        else
            context.getSource().getPlayer().sendMessage(getPrefix().append("Failed to connect :(").formatted(Formatting.DARK_RED));
        return 0;
    }

    private int confirmCommand(CommandContext<FabricClientCommandSource> context) {
        var code = StringArgumentType.getString(context, "code");
        configurationSource.webConfigurationSource.confirm(code)
                .thenApply(e -> {
                    if (e)
                        context.getSource().getPlayer().sendMessage(getPrefix().append("Successfully connected"));
                    else
                        context.getSource().getPlayer().sendMessage(getPrefix().append("Failed to connect :(").formatted(Formatting.DARK_RED));
                    return e;
                });
        return 0;
    }

    public int editCommand(CommandContext<FabricClientCommandSource> context) {
        configurationSource.webConfigurationSource.startListening()
                .thenApply(e -> {
                    if (e == null || !e) {
                        context.getSource().getPlayer().sendMessage(getPrefix().append("failed to make session, check logs for more info").formatted(Formatting.DARK_RED));
                        return e;
                    }
                    var sessionId = configurationSource.webConfigurationSource.getSessionId();
                    context.getSource().getPlayer().sendMessage(getPrefix()
                            .append(Text.literal("open "))
                            .append(Text.literal("this page")
                                    .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, DonationAlertsIntegrate.WebConfigUrl + "/confirm?id=" + sessionId)))
                                    .formatted(Formatting.DARK_AQUA)
                            ).append(Text.literal(" to set up modification")));
                    return true;
                });
        return 0;
    }

    private int setCommand(CommandContext<FabricClientCommandSource> context) {
        try {
            var text = new net.minecraft.client.util.Clipboard().getClipboard(0, (e, d) -> {
                context.getSource().getPlayer().sendMessage(getPrefix().append("Unsupported token assignment method... Paste token to the file: ~/" + Constants.TokenFileName));
            });
            if (text == null || text.trim().length() < 3)
            {
                context.getSource().getPlayer().sendMessage(getPrefix().append("The copied text does not look like a token"));
                return 1;
            }
            text = text.trim();
            var home = System.getProperty("user.home");
            PrintWriter writer = new PrintWriter(new File(home, Constants.TokenFileName), StandardCharsets.UTF_8);
            writer.println(text);
            writer.close();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        context.getSource().getPlayer().sendMessage(getPrefix().append("The token is set"));
        return 0;
    }

    private static void sendTokenNotFoundMessage(ClientPlayerEntity player) {
        player.sendMessage(getPrefix()
                .append("Token not found. ")
                .append(Text
                        .literal("Learn more")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, Constants.GuideToSetToken)))
                        .formatted(Formatting.AQUA)
                )
        );
    }

    private static void sendWelcomeMessage(ClientPlayerEntity player) {
        player.sendMessage(getPrefix()
                .append("Set up mod with ")
                .append(Text
                        .literal("file")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, "donation-alerts-integrate/settings.yaml")))
                        .formatted(Formatting.DARK_AQUA)
                )
                .append(Text.literal(" or "))
                .append(Text.literal("web")
                        .setStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/da edit")))
                        .formatted(Formatting.DARK_AQUA)
                )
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
