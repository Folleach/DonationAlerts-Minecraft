package net.folleach.daintegrate;

import net.folleach.daintegrate.autocompete.IAutocomplete;
import net.folleach.daintegrate.listeners.IListener;
import net.folleach.daintegrate.sensitives.ISensitive;
import net.folleach.dontaionalerts.ReadOnlyDonationAlertsEvent;

public interface IModuleConfiguration {
    <T> IModuleConfiguration registerHandler(IHandler<T> handler, IPropertiesConfiguration configure);
    <T> IModuleConfiguration registerSensitive(ISensitive<T> sensitive, IPropertiesConfiguration configure);
    <T> IModuleConfiguration registerAutocomplete(String key, IAutocomplete<T> autocomplete);
    IModuleConfiguration registerEventListener(IListener<ReadOnlyDonationAlertsEvent> event);
}
