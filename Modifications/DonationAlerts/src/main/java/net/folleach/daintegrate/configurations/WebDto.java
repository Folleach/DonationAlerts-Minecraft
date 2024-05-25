package net.folleach.daintegrate.configurations;

public class WebDto {
    public String sessionId;
    public String minecraftToken;

    public boolean hasWeb() {
        return sessionId != null
                && !sessionId.isEmpty()
                && minecraftToken != null
                && !minecraftToken.isEmpty();
    }
}
