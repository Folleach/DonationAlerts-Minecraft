package net.folleach.daintegrate;

import net.folleach.daintegrate.configurations.SettingsDto;
import net.folleach.daintegrate.listeners.IListener;

import java.util.concurrent.CompletableFuture;

public interface IConfigurationSource {
    CompletableFuture<Boolean> startListening();
    void stopListening();
    void addListener(IListener<SettingsDto> listener);
    SettingsDto getCurrent();
}
