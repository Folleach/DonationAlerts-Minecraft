package net.folleach.daintegrate;

import net.folleach.daintegrate.web.models.info.PropertyInfo;

public class Property {
    public String name;
    public String type;
    public boolean required;
    public String autocompleteId;

    public PropertyInfo toPropertyInfo() {
        var info = new PropertyInfo();
        info.name = name;
        info.type = type;
        info.required = required;
        info.autocompleteId = autocompleteId;
        return info;
    }
}
