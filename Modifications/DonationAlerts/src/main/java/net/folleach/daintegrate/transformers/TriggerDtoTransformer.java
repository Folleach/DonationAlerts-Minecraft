package net.folleach.daintegrate.transformers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.folleach.daintegrate.PropertyDeserializer;
import net.folleach.daintegrate.configurations.IProperties;
import net.folleach.daintegrate.configurations.TriggerDto;

public class TriggerDtoTransformer implements ITransformer<String, TriggerDto> {
    private final Gson gson = new GsonBuilder()
            .registerTypeHierarchyAdapter(IProperties.class, new PropertyDeserializer())
            .create();

    @Override
    public TriggerDto transform(String input) {
        return gson.fromJson(input, TriggerDto.class);
    }
}
