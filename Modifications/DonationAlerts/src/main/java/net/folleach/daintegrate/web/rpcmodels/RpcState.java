package net.folleach.daintegrate.web.rpcmodels;

import com.google.gson.annotations.SerializedName;

public class RpcState {
    @SerializedName("State")
    public int state;

    public StateEnum getStateEnum() {
        return StateEnum.fromValue(state);
    }
}
