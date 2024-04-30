package net.folleach.daintegrate.web.rpcmodels;

import com.google.gson.annotations.SerializedName;

public class JoinRequest {
    @SerializedName("Type")
    public String type;
    @SerializedName("SessionId")
    public String sessionId;
    @SerializedName("MinecraftToken")
    public String minecraftToken;

    public JoinRequest(String type, String sessionId, String minecraftToken) {

        this.type = type;
        this.sessionId = sessionId;
        this.minecraftToken = minecraftToken;
    }
}
