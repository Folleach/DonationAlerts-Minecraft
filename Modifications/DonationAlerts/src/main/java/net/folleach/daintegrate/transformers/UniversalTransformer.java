package net.folleach.daintegrate.transformers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.folleach.daintegrate.PropertyDeserializer;
import net.folleach.daintegrate.configurations.IProperties;

public class UniversalTransformer<T> implements ITransformer<String, T> {
    private final Gson gson = new GsonBuilder()
            .registerTypeHierarchyAdapter(IProperties.class, new PropertyDeserializer())
            .create();
    private final Class<T> type;

    public UniversalTransformer(Class<T> type) {
        this.type = type;
    }

    @Override
    public T transform(String input) {
        return gson.fromJson(input, type);
    }
}
