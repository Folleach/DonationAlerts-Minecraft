package net.folleach.testconsole;

import net.folleach.daintegrate.Constants;
import net.folleach.daintegrate.DonationAlertsIntegrateFactory;
import net.folleach.daintegrate.DonationAlertsIntegrate;
import net.folleach.daintegrate.EventProcessor;
import net.folleach.daintegrate.listeners.DonationAlertsEventListener;
import net.folleach.dontaionalerts.DonationAlertsClient;
import net.folleach.dontaionalerts.OAuthCredentialsStore;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;

/**
 * Usage: put client_id and client_secret of your DonationAlerts application into
 * ~/.donation-alerts-oauth (or pass them as arguments once), then run.
 */
public class Main {
    public static void main(String[] args) throws IOException, InterruptedException {
        System.out.println("Working Directory = " + System.getProperty("user.dir"));
        var store = new OAuthCredentialsStore(Path.of(System.getProperty("user.home"), Constants.CredentialsFileName));
        if (args.length >= 2)
            store.applyCopiedText(args[0] + " " + args[1]);

        var source = DonationAlertsIntegrateFactory.create(
                "DonationAlerts/src/main/resources/",
                "settings.yaml",
                System.out::println);

        DonationAlertsIntegrate.configure(Constants.ModId, Constants.ModUrl)
                .registerHandler(new MessageHandlerTest())
                .registerHandler(new CommandHandlerTest());

        source.startListening();
        var listener = new DonationAlertsEventListener(new EventProcessor());
        var client = new DonationAlertsClient(store, listener, System.out::println, url -> {
            System.out.println("Open in browser: " + url);
            try {
                if (Desktop.isDesktopSupported())
                    Desktop.getDesktop().browse(URI.create(url));
            } catch (Exception ignored) {
            }
        });
        try {
            client.connect().join();
        } catch (Exception e) {
            System.out.println("Failed to connect: " + e.getCause());
            return;
        }

        while (true)
            Thread.sleep(1000);
    }
}
