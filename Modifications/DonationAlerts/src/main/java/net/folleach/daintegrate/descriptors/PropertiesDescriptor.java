package net.folleach.daintegrate.descriptors;

import net.folleach.daintegrate.EntityId;
import net.folleach.daintegrate.IHandler;
import net.folleach.daintegrate.Property;
import net.folleach.daintegrate.SubModule;
import net.folleach.daintegrate.sensitives.ISensitive;
import net.folleach.daintegrate.web.models.info.PropertyInfo;

import java.lang.reflect.ParameterizedType;
import java.util.Arrays;
import java.util.HashMap;

public class PropertiesDescriptor<T> {
    private final Class<T> type;
    private final EntityId id;
    private final Property[] properties;

    public PropertiesDescriptor(IHandler<T> handler, EntityId id, HashMap<String, String> autocomplete) {
        this((Object)handler, id, autocomplete);
    }

    public PropertiesDescriptor(ISensitive<T> sensitive, EntityId id, HashMap<String, String> autocomplete) {
        this((Object)sensitive, id, autocomplete);
    }

    private PropertiesDescriptor(Object object, EntityId id, HashMap<String, String> autocomplete) {
        this.type = getType(object);
        this.id = id;
        var fields = type.getDeclaredFields();
        properties = new Property[fields.length];
        for (var i = 0; i < fields.length; i++) {
            var field = fields[i];
            var property = new Property();
            property.name = field.getName();
            property.type = field.getType().getName();
            if (autocomplete.containsKey(property.name))
                property.autocompleteId = autocomplete.get(property.name);
            properties[i] = property;
        }
    }

    @SuppressWarnings("unchecked")
    private Class<T> getType(Object object) {
        return (Class<T>)((ParameterizedType)object
                .getClass()
                .getGenericInterfaces()[0])
                .getActualTypeArguments()[0];
    }

    public String getUniqueId() {
        return id.getUniqueId();
    }

    public Class<T> getType() {
        return type;
    }

    public SubModule getModule() {
        return id.getModule();
    }

    public PropertyInfo[] getPropertiesInfo() {
        return Arrays
                .stream(properties)
                .map(Property::toPropertyInfo)
                .toArray(PropertyInfo[]::new);
    }
}
