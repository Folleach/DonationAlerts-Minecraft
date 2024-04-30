package net.folleach.daintegrate.autocompete;

public class CommandAutocomplete implements IAutocomplete<String> {
    @Override
    public String[] complete(String input) {
        var result = new String[1];
        result[0] = "Hello!";
        return result;
    }
}
