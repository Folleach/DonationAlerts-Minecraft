package net.folleach.daintegrate.fabric;

import com.mojang.brigadier.suggestion.Suggestion;
import net.folleach.daintegrate.autocompete.IAutocomplete;
import net.minecraft.client.MinecraftClient;

public class FabricCommandAutocomplete implements IAutocomplete<String> {
    @Override
    public String[] complete(String input) {
        try {
            var server = MinecraftClient.getInstance().getServer();
            var player = MinecraftClient.getInstance().player;
            if (server == null || player == null)
                return new String[0];
            var dispatcher = server.getCommandManager().getDispatcher();
            var source = player.getCommandSource();
            var result = dispatcher.parse(input, source);
            return dispatcher.getCompletionSuggestions(result).join().getList().stream().map(Suggestion::getText).toArray(String[]::new);
        }
        catch (Exception e) {
            return new String[0];
        }
    }
}
