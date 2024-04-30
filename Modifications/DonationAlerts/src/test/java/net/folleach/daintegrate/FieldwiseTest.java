package net.folleach.daintegrate;

import net.folleach.daintegrate.configurations.SettingsDto;
import net.folleach.daintegrate.configurations.TriggerDto;
import net.folleach.daintegrate.handlers.MessageHandler;
import net.folleach.daintegrate.handlers.MessageHandlerProperties;
import net.folleach.daintegrate.web.fieldwise.FieldWiseApplier;
import net.folleach.daintegrate.web.fieldwise.FieldWiseSet;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

public class FieldwiseTest {
    @Test
    void rootItemSet() {
        var settings = new SettingsDto();
        settings.disableWelcomeMessage = false;
        FieldWiseApplier.apply(settings, FieldWiseSet.make("/disableWelcomeMessage", "true"));
        Assertions.assertTrue(settings.disableWelcomeMessage);
    }

    @Test
    void arraySet() {
        var settings = new SettingsDto();
        settings.triggers = new TriggerDto[1];
        settings.triggers[0] = new TriggerDto();
        FieldWiseApplier.apply(settings, FieldWiseSet.make("/triggers/0/name", "hello"));
        Assertions.assertEquals(settings.triggers[0].name, "hello");
    }

    @Test
    void arraySetWithoutInitialized() {
        var settings = new SettingsDto();
        FieldWiseApplier.apply(settings, FieldWiseSet.make("/triggers/1/name", "hello"));
        Assertions.assertEquals(settings.triggers[1].name, "hello");
    }

    @Test
    void deeplySet() {
        var settings = new SettingsDto();
        FieldWiseApplier.apply(settings,
                FieldWiseSet.make("/triggers/0/handlers/1/properties/type", "message"));
        Assertions.assertEquals(settings.triggers[0].handlers[1].properties.type, "message");
    }

    @Test
    void undefinedObjectSet() {
        DonationAlertsIntegrate.registerHandler(new MessageHandler(), new SubModule("test", ""), new HashMap<>());
        var settings = new SettingsDto();
        FieldWiseApplier.apply(settings,
                FieldWiseSet.make(
                        "/triggers/0/handlers/1/properties/",
                        "{\"type\":\"test/handler/message\",\"value\":{\"message\":\"well...\"}}"));
        Assertions.assertEquals(((MessageHandlerProperties)settings.triggers[0].handlers[1].properties.value).message, "well...");
    }
}
