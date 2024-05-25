package net.folleach.daintegrate;

import net.folleach.daintegrate.autocompete.IAutocomplete;
import net.folleach.daintegrate.listeners.IListener;
import net.folleach.daintegrate.sensitives.ISensitive;
import net.folleach.dontaionalerts.ReadOnlyDonationAlertsEvent;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.HashMap;

public class ModuleConfiguration implements IModuleConfiguration {
    private final SubModule module;

    public ModuleConfiguration(String modId, String modUrl) {
        module = new SubModule(modId, modUrl);
    }

    @Override
    public <T> IModuleConfiguration registerHandler(IHandler<T> handler, IPropertiesConfiguration configure) {
        var autocomplete = getAutocomplete((Class<?>) ((ParameterizedType) handler.getClass().getGenericInterfaces()[0]).getActualTypeArguments()[0], configure);
        DonationAlertsIntegrate.registerHandler(handler, module, autocomplete);
        return this;
    }

    @Override
    public <T> IModuleConfiguration registerSensitive(ISensitive<T> sensitive, IPropertiesConfiguration configure) {
        var autocomplete = getAutocomplete((Class<?>) ((ParameterizedType) sensitive.getClass().getGenericInterfaces()[0]).getActualTypeArguments()[0], configure);
        DonationAlertsIntegrate.registerSensitive(sensitive, module, autocomplete);
        return this;
    }

    @Override
    public <T> IModuleConfiguration registerAutocomplete(String key, IAutocomplete<T> autocomplete) {
        DonationAlertsIntegrate.registerAutocomplete(new EntityId(module, key, "autocomplete").getUniqueId(), autocomplete);
        return this;
    }

    @Override
    public IModuleConfiguration registerEventListener(IListener<ReadOnlyDonationAlertsEvent> event) {
        DonationAlertsIntegrate.registerEventListener(event);
        return this;
    }

    private HashMap<String, String> getAutocomplete(Class<?> properties, IPropertiesConfiguration configure) {
        if (configure == null)
            return new HashMap<>();
        var cfg = new PropertyConfiguration(properties);
        configure.configure(cfg);
        return cfg.get();
    }
}
