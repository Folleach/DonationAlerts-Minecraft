package net.folleach.daintegrate.transformers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.folleach.daintegrate.PropertyDeserializer;
import net.folleach.daintegrate.configurations.IProperties;
import net.folleach.daintegrate.configurations.PropertiesDto;

public class PropertiesDtoTransformer implements ITransformer<String, PropertiesDto> {
    private final Gson gson = new GsonBuilder()
            .registerTypeHierarchyAdapter(IProperties.class, new PropertyDeserializer())
            .create();

    @Override
    public PropertiesDto transform(String input) {
        return gson.fromJson(input, PropertiesDto.class);
    }
}
