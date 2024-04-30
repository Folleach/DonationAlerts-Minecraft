package net.folleach.daintegrate.autocompete;

public class NameAutocomplete implements IAutocomplete<String> {
    @Override
    public String[] complete(String input) {
        var result = new String[3];
        result[0] = "Default";
        result[1] = "Simple";
        result[2] = input;
        return result;
    }
}
