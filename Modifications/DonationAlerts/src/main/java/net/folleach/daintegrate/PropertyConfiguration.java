package net.folleach.daintegrate;

import net.folleach.daintegrate.autocompete.IAutocomplete;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.HashMap;
import java.util.UUID;

public class PropertyConfiguration implements IPropertyConfiguration {
    private final Class<?> propertiesClass;
    private final HashMap<String, String> completions = new HashMap<>();

    public PropertyConfiguration(Class<?> propertiesClass) {

        this.propertiesClass = propertiesClass;
    }

    @Override
    public <T> IPropertyConfiguration addAutocomplete(IAutocomplete<T> autocomplete, String fieldName) {
        Field field;
        try {
            field = propertiesClass.getField(fieldName);
        } catch (NoSuchFieldException e) {
            throw new RuntimeException("failed to register autocomplete", e);
        }
        Class<?> genericType = (Class<?>) ((ParameterizedType) autocomplete.getClass().getGenericInterfaces()[0]).getActualTypeArguments()[0];
        if (!field.getType().equals(genericType))
            throw new RuntimeException("failed to register autocomplete: types didn't match (" + genericType + " <-> " + field.getType() + ")");
        var id = UUID.randomUUID().toString();
        completions.put(fieldName, id);
        DonationAlertsIntegrate.registerAutocomplete(id, autocomplete);
        return this;
    }

    public HashMap<String, String> get() {
        return completions;
    }
}
