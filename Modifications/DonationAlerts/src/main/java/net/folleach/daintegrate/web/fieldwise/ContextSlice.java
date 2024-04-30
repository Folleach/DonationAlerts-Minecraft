package net.folleach.daintegrate.web.fieldwise;

import java.util.Optional;

public class ContextSlice {
    private final String[] context;
    private int current = 0;

    public ContextSlice(String[] context) {

        this.context = context;
    }

    public Optional<String> get(int i) {
        if (current + i >= context.length)
            return Optional.empty();
        return Optional.of(context[current + i]);
    }

    public ContextSlice trimFirst() {
        current++;
        return this;
    }

    public int size() {
        return context.length - current;
    }
}
