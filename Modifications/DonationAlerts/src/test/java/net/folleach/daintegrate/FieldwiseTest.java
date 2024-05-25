package net.folleach.daintegrate;

import net.folleach.daintegrate.configurations.HandlerPropertiesDto;
import net.folleach.daintegrate.configurations.PropertiesDto;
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
    void undefinedObjectSetOnEmpty() {
        DonationAlertsIntegrate.registerHandler(new MessageHandler(), new SubModule("test", ""), new HashMap<>());
        var settings = new SettingsDto();
        FieldWiseApplier.apply(settings,
                FieldWiseSet.make(
                        "/triggers/0/handlers/1/properties/",
                        "{\"type\":\"test/handler/message\",\"value\":{\"message\":\"well...\"}}"));
        Assertions.assertEquals(((MessageHandlerProperties)settings.triggers[0].handlers[1].properties.value).message, "well...");
    }

    @Test
    void undefinedObjectSetOnValue() {
        DonationAlertsIntegrate.registerHandler(new MessageHandler(), new SubModule("test", ""), new HashMap<>());
        var settings = new SettingsDto();
        settings.triggers = new TriggerDto[1];
        settings.triggers[0] = new TriggerDto();
        settings.triggers[0].handlers = new HandlerPropertiesDto[1];
        settings.triggers[0].handlers[0] = new HandlerPropertiesDto();
        settings.triggers[0].handlers[0].properties = new PropertiesDto<MessageHandlerProperties>();
        FieldWiseApplier.apply(settings,
                FieldWiseSet.make(
                        "/triggers/0/handlers/0/properties/",
                        "{\"type\":\"test/handler/message\",\"value\":{\"message\":\"well...\"}}"));
        Assertions.assertEquals(((MessageHandlerProperties)settings.triggers[0].handlers[0].properties.value).message, "well...");
    }

    @Test
    void setObjectInArrayIndex() {
        MessageHandler messageHandler = new MessageHandler();
        DonationAlertsIntegrate.registerHandler(messageHandler, new SubModule("test", ""), new HashMap<>());

        var settings = new SettingsDto();

        FieldWiseApplier.apply(settings,
                FieldWiseSet.make(
                        "/triggers/0/handlers/1/",
                        "{\"delay\":0,\"properties\":{\"type\":\"test/handler/message\",\"value\":{\"message\":\"hello\"}}}"));

        Assertions.assertEquals("test/handler/message", settings.triggers[0].handlers[1].properties.type);
        Assertions.assertEquals("hello", ((MessageHandlerProperties)settings.triggers[0].handlers[1].properties.value).message);
    }

    @Test
    void triggerElementShouldSupportObjectSet() {
        var settings = new SettingsDto();
        var result = FieldWiseApplier.apply(settings,
                FieldWiseSet.make(
                        "/triggers/0/",
                        "{" +
                                "\"name\":\"some\"," +
                                "\"id\": \"not set\"," +
                                "\"description\":\"it's desc\"," +
                                "\"isActive\":true" +
                                "}")
        );
        Assertions.assertTrue(result);
        Assertions.assertEquals(settings.triggers[0].name, "some");
    }

    @Test
    void deleteOperation() {
        var settings = new SettingsDto();
        settings.triggers = new TriggerDto[2];
        settings.triggers[0] = new TriggerDto();
        settings.triggers[0].name = "first";
        settings.triggers[1] = new TriggerDto();
        settings.triggers[1].name = "second";
        FieldWiseApplier.apply(settings, FieldWiseSet.make("/triggers/delete-0", ""));

        Assertions.assertEquals(settings.triggers.length, 1);
        Assertions.assertEquals(settings.triggers[0].name, "second");
    }
}
