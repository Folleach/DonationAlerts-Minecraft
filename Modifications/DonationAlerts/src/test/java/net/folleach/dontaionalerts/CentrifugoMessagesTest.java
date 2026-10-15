package net.folleach.dontaionalerts;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CentrifugoMessagesTest {
    // shape taken from https://www.donationalerts.com/apidoc (Centrifugo publication of a donation)
    private static final String Publication = "{\"result\":{\"channel\":\"$alerts:donation_12345\",\"data\":{\"seq\":7,\"data\":"
            + "{\"id\":30067,\"name\":\"Donations\",\"username\":\"Ivan\",\"message_type\":\"text\",\"message\":\"Hello!\","
            + "\"amount\":500,\"currency\":\"RUB\",\"is_shown\":0,\"created_at\":\"2019-09-29 09:00:00\",\"shown_at\":null}}}}";

    @Test
    void parsesDonationPublication() {
        var messages = CentrifugoMessages.split(Publication);
        assertEquals(1, messages.size());
        var event = CentrifugoMessages.parseDonation(messages.get(0));
        assertNotNull(event);
        assertEquals(AlertType.Donate, event.Type);
        assertEquals(30067, event.ID);
        assertEquals("Ivan", event.UserName);
        assertEquals("Hello!", event.Message);
        assertEquals(500f, event.Amount);
        assertEquals("RUB", event.Currency);
        assertEquals("2019-09-29 09:00:00", event.CreatedAt);

        var readOnly = new ReadOnlyDonationAlertsEvent(event);
        assertEquals("Ivan", readOnly.getUserName());
        assertEquals(500f, readOnly.getAmount());
    }

    @Test
    void ignoresRepliesAndOtherPushes() {
        var frame = "{\"id\":1,\"result\":{\"client\":\"c0a1\",\"version\":\"2.8.6\"}}\n"
                + "{\"result\":{\"type\":1,\"channel\":\"$alerts:donation_1\",\"data\":{\"info\":{}}}}\n"
                + "{\"result\":{\"channel\":\"$goals:goal_1\",\"data\":{\"data\":{\"id\":1}}}}\n"
                + "not json";
        var messages = CentrifugoMessages.split(frame);
        assertEquals(3, messages.size());
        assertEquals(1, CentrifugoMessages.replyId(messages.get(0)));
        for (var message : messages)
            assertNull(CentrifugoMessages.parseDonation(message));
    }

    @Test
    void anonymousDonationWithAudioMessage() {
        var json = Publication.replace("\"username\":\"Ivan\"", "\"username\":null")
                .replace("\"message\":\"Hello!\"", "\"message\":null")
                .replace("\"amount\":500", "\"amount\":12.5");
        var event = CentrifugoMessages.parseDonation(CentrifugoMessages.split(json).get(0));
        assertNotNull(event);
        assertNull(event.UserName);
        assertNull(event.Message);
        assertEquals(12.5f, event.Amount);
    }

    @Test
    void buildsCommands() {
        assertEquals("{\"id\":1,\"params\":{\"token\":\"t\"}}", CentrifugoMessages.connect(1, "t"));
        assertEquals("{\"id\":2,\"method\":1,\"params\":{\"channel\":\"$alerts:donation_5\",\"token\":\"ct\"}}",
                CentrifugoMessages.subscribe(2, "$alerts:donation_5", "ct"));
        assertEquals("{\"id\":3,\"method\":7}", CentrifugoMessages.ping(3));
    }
}
