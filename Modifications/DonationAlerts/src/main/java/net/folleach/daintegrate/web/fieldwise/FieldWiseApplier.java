package net.folleach.daintegrate.web.fieldwise;

import net.folleach.daintegrate.configurations.SettingsDto;
import net.folleach.daintegrate.transformers.PropertiesDtoTransformer;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;

public class FieldWiseApplier {
    private static final HashMap<Class, IFormat> formats = new HashMap<>();
    private static final PropertiesDtoTransformer transformer = new PropertiesDtoTransformer();

    static {
        formats.put(boolean.class, Boolean::parseBoolean);
        formats.put(String.class, value -> value);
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
                if (indexStr.isEmpty())
                    return false;
                var index = Integer.parseInt(indexStr.get());
                var array = field.get(instance);
                if (array == null) {
                    array = Array.newInstance(type.getComponentType(), index + 1);
                    field.set(instance, array);
                }
                if (index >= Array.getLength(array)) {
                    var newArray = Array.newInstance(type.getComponentType(), index + 1);
                    System.arraycopy(array, 0, newArray, 0, Array.getLength(array));
                    array = newArray;
                    field.set(instance, array);
                }
                var element = Array.get(array, index);
                if (element == null) {
                    element = type.getComponentType().getDeclaredConstructor().newInstance();
                    Array.set(array, index, element);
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
                if (context.get(0).isEmpty()) {
                    field.set(instance, transformer.transform(value));
                }
                else {
                    nestedInstance = type.getDeclaredConstructor().newInstance();
                    field.set(instance, nestedInstance);
                }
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
