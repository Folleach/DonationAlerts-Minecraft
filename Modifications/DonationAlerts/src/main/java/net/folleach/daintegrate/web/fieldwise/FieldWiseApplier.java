package net.folleach.daintegrate.web.fieldwise;

import net.folleach.daintegrate.configurations.*;
import net.folleach.daintegrate.transformers.ITransformer;
import net.folleach.daintegrate.transformers.PropertiesDtoTransformer;
import net.folleach.daintegrate.transformers.TriggerDtoTransformer;
import net.folleach.daintegrate.transformers.UniversalTransformer;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.stream.Stream;

public class FieldWiseApplier {
    private static final HashMap<Class, IFormat> formats = new HashMap<>();
    private static final HashMap<Class, ITransformer> transformers = new HashMap<>();

    static {
        formats.put(boolean.class, Boolean::parseBoolean);
        formats.put(int.class, Integer::parseInt);
        formats.put(String.class, value -> value);

        transformers.put(PropertiesDto.class, new PropertiesDtoTransformer());
        transformers.put(TriggerDto.class, new TriggerDtoTransformer());
        transformers.put(HandlerPropertiesDto.class, new UniversalTransformer<>(HandlerPropertiesDto.class));
        transformers.put(SensitivePropertiesDto.class, new UniversalTransformer<>(SensitivePropertiesDto.class));
    }

    public static boolean apply(SettingsDto settings, FieldWiseSet fieldWise) {
        var context = new ContextSlice(fieldWise.context.split("/"));

        if (context.size() <= 1) // 1 for root: '/'
            return false;

        return recursiveApply(context.trimFirst(), fieldWise.value, settings, SettingsDto.class);
    }

    private static boolean recursiveApply(ContextSlice context, String value, Object instance, Class c) {
        var current = context.get(0);
        context.trimFirst();
        if (current.isEmpty())
            return false;
        try {
            var field = c.getField(current.get());
            var type = field.getType();
            if (type.isArray()) {
                var indexStr = context.get(0);
                context.trimFirst();
                var cType = type.getComponentType();
                if (indexStr.isEmpty())
                    return false;
                if (indexStr.get().startsWith("delete-")) {
                    var operands = indexStr.get().split("-");
                    if (operands.length != 2)
                        return false;
                    var index = Integer.parseInt(operands[1]);
                    var array = field.get(instance);
                    if (array == null)
                        return false;
                    if (index >= Array.getLength(array))
                        return false;
                    var newArray = Array.newInstance(cType, Array.getLength(array) - 1);
                    System.arraycopy(array, 0, newArray, 0, index);
                    System.arraycopy(array, index + 1, newArray, index, Array.getLength(array) - index - 1);
                    field.set(instance, newArray);
                    return true;
                }
                var index = Integer.parseInt(indexStr.get());
                var array = field.get(instance);
                if (array == null) {
                    array = Array.newInstance(cType, index + 1);
                    field.set(instance, array);
                }
                if (index >= Array.getLength(array)) {
                    var newArray = Array.newInstance(cType, index + 1);
                    System.arraycopy(array, 0, newArray, 0, Array.getLength(array));
                    array = newArray;
                    field.set(instance, array);
                }
                var element = Array.get(array, index);
                if (element == null) {
                    element = cType.getDeclaredConstructor().newInstance();
                    Array.set(array, index, element);
                }
                if (context.get(0).isEmpty()) {
                    var transform = transformers.get(cType);
                    if (transform != null) {
                        Array.set(array, index, transform.transform(value));
                        return true;
                    }
                    return false;
                }
                return recursiveApply(context, value, element, element.getClass());
            }
            if (type.isPrimitive() || type == String.class) {
                var format = formats.get(type);
                if (format == null)
                    return false;
                var v = format.format(value);
                field.set(instance, v);
                return true;
            }
            var nestedInstance = field.get(instance);
            if (nestedInstance == null) {
                nestedInstance = type.getDeclaredConstructor().newInstance();
                field.set(instance, nestedInstance);
            }
            if (context.get(0).isEmpty()) {
                var transform = transformers.get(type);
                if (transform != null) {
                    field.set(instance, transform.transform(value));
                    return true;
                }
                return false;
            }
            return recursiveApply(context, value, nestedInstance, type);
        } catch (NoSuchFieldException
                 | IllegalAccessException
                 | NoSuchMethodException
                 | InvocationTargetException
                 | InstantiationException e) {
            return false;
        }
    }

    private interface IFormat<T> {
        T format(String value);
    }
}
