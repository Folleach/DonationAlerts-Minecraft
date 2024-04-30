package net.folleach.daintegrate;

import net.folleach.daintegrate.configurations.SettingsDto;
import net.folleach.daintegrate.configurations.sources.FileConfigurationSource;
import net.folleach.daintegrate.listeners.IListener;
import net.folleach.daintegrate.web.WebConfigurationSource;

import java.util.concurrent.CompletableFuture;

public class ConfigurationSourceCollection implements IConfigurationSource {
    public final FileConfigurationSource fileConfigurationSource;
    public final WebConfigurationSource webConfigurationSource;

    public ConfigurationSourceCollection(FileConfigurationSource s1, WebConfigurationSource s2) {
        fileConfigurationSource = s1;
        webConfigurationSource = s2;
    }

    @Override
    public CompletableFuture<Boolean> startListening() {
        return fileConfigurationSource.startListening();
    }

    @Override
    public void stopListening() {
        fileConfigurationSource.stopListening();
        webConfigurationSource.stopListening();
    }

    @Override
    public void addListener(IListener<SettingsDto> listener) {
        fileConfigurationSource.addListener(listener);
    }

    @Override
    public SettingsDto getCurrent() {
        return fileConfigurationSource.getCurrent();
    }
}
