package net.folleach.daintegrate.configurations;

import java.util.UUID;

public class TriggerIdGenerator {
    public static String generate() {
        return UUID.randomUUID().toString();
    }
}
