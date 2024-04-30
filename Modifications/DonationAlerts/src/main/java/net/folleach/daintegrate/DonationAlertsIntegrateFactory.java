package net.folleach.daintegrate;

import net.folleach.daintegrate.autocompete.NameAutocomplete;
import net.folleach.daintegrate.configurations.SettingsDto;
import net.folleach.daintegrate.configurations.YamlSettingsTransformer;
import net.folleach.daintegrate.configurations.sources.FileConfigurationSource;
import net.folleach.daintegrate.listeners.IListener;
import net.folleach.daintegrate.sensitives.*;
import net.folleach.daintegrate.web.WebConfigurationSource;

import java.io.IOException;
import java.net.URISyntaxException;
import java.util.ArrayList;

public class DonationAlertsIntegrateFactory {
    public static ConfigurationSourceCollection create(String settingsPath, String settingsFile, IListener<String> log) throws IOException, URISyntaxException {
        log.onValue("Initialize");
        var instance = DonationAlertsIntegrate.Instance;

        DonationAlertsIntegrate
                .configure(Constants.ModId, Constants.ModUrl)
//                .registerHandler(new MessageHandler())
//                .registerHandler(new CommandHandler())
                .registerSensitive(new DonateSensitive(), null)
                .registerSensitive(new AlwaysSensitive(), null)
                .registerSensitive(new SubscribeSensitive(), null)
                .registerSensitive(new TwitchBitsSensitive(), null)
                .registerSensitive(new TwitchPointsSensitive(), null)
                .registerAutocomplete("name", new NameAutocomplete())
                .registerEventListener(event -> log.onValue("received new event"));

        var configurationListeners = new ArrayList<IListener<SettingsDto>>();
        configurationListeners.add(configuration -> instance.updateTriggers(configuration.triggers));
        configurationListeners.add(configuration -> log.onValue("update config with " + (configuration.triggers == null ? 0 : configuration.triggers.length) + " triggers"));
        var fileSource = new FileConfigurationSource(
                settingsPath,
                settingsFile,
                configurationListeners,
                new YamlSettingsTransformer(),
                log
        );
        var webSource = new WebConfigurationSource(fileSource, log);
        return new ConfigurationSourceCollection(fileSource, webSource);
    }
}
