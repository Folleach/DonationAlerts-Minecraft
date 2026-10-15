package net.folleach.dontaionalerts;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

/**
 * Encoding and decoding of the Centrifugo (v2, JSON protocol) messages used by DonationAlerts.
 */
public final class CentrifugoMessages {
    public static final int MethodConnect = 0;
    public static final int MethodSubscribe = 1;
    public static final int MethodPing = 7;

    private CentrifugoMessages() {
    }

    public static String connect(int id, String token) {
        var params = new JsonObject();
        params.addProperty("token", token);
        var command = new JsonObject();
        command.addProperty("id", id);
        command.add("params", params);
        return command.toString();
    }

    public static String subscribe(int id, String channel, String token) {
        var params = new JsonObject();
        params.addProperty("channel", channel);
        params.addProperty("token", token);
        var command = new JsonObject();
        command.addProperty("id", id);
        command.addProperty("method", MethodSubscribe);
        command.add("params", params);
        return command.toString();
    }

    public static String ping(int id) {
        var command = new JsonObject();
        command.addProperty("id", id);
        command.addProperty("method", MethodPing);
        return command.toString();
    }

    /**
     * A single websocket frame may carry several JSON messages separated by new lines.
     */
    public static List<JsonObject> split(String frame) {
        var result = new ArrayList<JsonObject>();
        for (var line : frame.split("\n")) {
            line = line.trim();
            if (line.isEmpty())
                continue;
            try {
                var element = new JsonParser().parse(line);
                if (element.isJsonObject())
                    result.add(element.getAsJsonObject());
            } catch (RuntimeException ignored) {
                // not JSON, skip it
            }
        }
        return result;
    }

    /**
     * @return the id of a reply, or 0 for a server push
     */
    public static int replyId(JsonObject message) {
        var id = message.get("id");
        return id == null || id.isJsonNull() ? 0 : id.getAsInt();
    }

    /**
     * Extracts a donation from a publication pushed to a $alerts:donation_ channel.
     *
     * @return the donation, or null when the message is something else
     */
    public static DonationAlertsEvent parseDonation(JsonObject message) {
        if (replyId(message) != 0)
            return null;
        var result = object(message, "result");
        if (result == null)
            return null;
        var type = result.get("type");
        if (type != null && !type.isJsonNull() && type.getAsInt() != 0)
            return null; // join, leave, unsubscribe and other non-publication pushes
        var channel = result.get("channel");
        if (channel == null || channel.isJsonNull() || !channel.getAsString().startsWith("$alerts:donation_"))
            return null;
        var publication = object(result, "data");
        if (publication == null)
            return null;
        var donation = object(publication, "data");
        if (donation == null)
            return null;

        var event = new DonationAlertsEvent();
        event.Type = AlertType.Donate;
        event.ID = longOf(donation.get("id"));
        event.UserName = stringOf(donation.get("username"));
        event.Message = stringOf(donation.get("message"));
        event.MessageType = stringOf(donation.get("message_type"));
        event.Amount = (float) doubleOf(donation.get("amount"));
        event.AmountMain = event.Amount;
        event.Currency = stringOf(donation.get("currency"));
        event.CreatedAt = stringOf(donation.get("created_at"));
        event.IsShown = stringOf(donation.get("is_shown"));
        return event;
    }

    private static JsonObject object(JsonObject parent, String name) {
        var element = parent.get(name);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static String stringOf(JsonElement element) {
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }

    private static long longOf(JsonElement element) {
        try {
            return element == null || element.isJsonNull() ? 0 : element.getAsLong();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static double doubleOf(JsonElement element) {
        try {
            return element == null || element.isJsonNull() ? 0 : element.getAsDouble();
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
