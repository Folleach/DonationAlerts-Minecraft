package net.folleach.daintegrate;

import net.folleach.daintegrate.configurations.TriggerDto;
import net.folleach.dontaionalerts.ReadOnlyDonationAlertsEvent;

public interface IEventExecutor {
    void execute(ReadOnlyDonationAlertsEvent event, TriggerDto trigger);
}
