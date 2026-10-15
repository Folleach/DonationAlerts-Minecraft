package net.folleach.dontaionalerts;

/**
 * An alert received from DonationAlerts.
 * The official API v1 only delivers donations, so {@link #Type} is always {@link AlertType#Donate} for now.
 */
public class DonationAlertsEvent {
    public long ID;
    public AlertType Type;
    public String IsShown;
    public String UserName;
    public float Amount;
    public float AmountMain;
    public String Currency;
    public String Message;
    /** "text" or "audio" */
    public String MessageType;
    /** as sent by DonationAlerts, "YYYY-MM-DD HH:MM:SS" */
    public String CreatedAt;
}
