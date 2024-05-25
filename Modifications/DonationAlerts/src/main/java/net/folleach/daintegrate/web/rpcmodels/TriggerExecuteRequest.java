package net.folleach.daintegrate.web.rpcmodels;

import com.google.gson.annotations.SerializedName;
import net.folleach.dontaionalerts.DonationAlertsEvent;

public class TriggerExecuteRequest {
    @SerializedName("event")
    public DonationAlertsEvent event;

    @SerializedName("id")
    public String id;
}
