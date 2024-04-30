package net.folleach.daintegrate.web.fieldwise;

public class FieldWiseSet {
    public String context;
    public String value;

    public static FieldWiseSet make(String context, String value) {
        var fieldwise = new FieldWiseSet();
        fieldwise.context = context;
        fieldwise.value = value;
        return fieldwise;
    }
}
