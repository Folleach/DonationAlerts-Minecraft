package net.folleach.daintegrate.web.models;

import com.google.gson.annotations.SerializedName;

public class ConfirmSessionRequest {
    @SerializedName("id")
    public String id;
    @SerializedName("code")
    public String code;

    public ConfirmSessionRequest(String id, String code) {

        this.id = id;
        this.code = code;
    }
}
