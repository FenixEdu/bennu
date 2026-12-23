package org.fenixedu.bennu.core.domainbrowser;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.BaseStream;

import org.fenixedu.bennu.core.json.ImmutableJsonElement;
import org.joda.time.DateTime;
import org.joda.time.LocalDate;
import org.joda.time.LocalTime;

import com.google.common.collect.ImmutableMap;
import com.google.common.primitives.Primitives;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import pt.ist.fenixframework.DomainObject;
import pt.ist.fenixframework.FenixFramework;
import pt.ist.fenixframework.ValueTypeSerializer;
import pt.ist.fenixframework.dml.ValueType;

/**
 * Converts between the JSON exchanged with the domain browser interface and the Java types used by slots and by the parameters of
 * methods. Value types are exchanged in the form in which the framework stores them.
 */
final class ValueConverter {

    static final int MAX_LISTED_ELEMENTS = 200;

    private static final Map<Class<?>, String> KINDS = ImmutableMap.<Class<?>, String> builder().put(String.class, "string")
            .put(Character.class, "string").put(Boolean.class, "boolean").put(Byte.class, "integer").put(Short.class, "integer")
            .put(Integer.class, "integer").put(Long.class, "integer").put(BigInteger.class, "integer")
            .put(Float.class, "decimal").put(Double.class, "decimal").put(BigDecimal.class, "decimal")
            .put(DateTime.class, "datetime").put(LocalDate.class, "date").put(LocalTime.class, "time")
            .put(byte[].class, "binary").build();

    private static final List<String> FACTORY_NAMES = Arrays.asList("valueOf", "parse", "fromString", "forName");

    private ValueConverter() {
    }

    // Description of types

    /**
     * Describes how a value of the given type can be edited: its kind, and whatever else the editor needs. The kind is
     * {@code null} if there is no way to obtain a value of that type.
     */
    static JsonObject describe(Type type) {
        JsonObject json = new JsonObject();
        Class<?> raw = rawType(type);
        json.addProperty("kind", kindOf(type));
        json.addProperty("nullable", !raw.isPrimitive());
        if (raw.isEnum()) {
            JsonArray options = new JsonArray();
            for (Object constant : raw.getEnumConstants()) {
                options.add(new JsonPrimitive(((Enum<?>) constant).name()));
            }
            json.add("options", options);
        }
        return json;
    }

    static boolean isSupported(Type type) {
        return kindOf(type) != null;
    }

    private static String kindOf(Type type) {
        Class<?> raw = Primitives.wrap(rawType(type));
        if (KINDS.containsKey(raw)) {
            return KINDS.get(raw);
        }
        if (raw.isEnum()) {
            return "enum";
        }
        if (DomainObject.class.isAssignableFrom(raw)) {
            return "object";
        }
        if (JsonElement.class.isAssignableFrom(raw) || raw == ImmutableJsonElement.class) {
            return "json";
        }
        if (raw.getName().equals("org.fenixedu.commons.i18n.LocalizedString")) {
            return "localized";
        }
        Optional<Method> deserializer = deserializer(raw);
        if (deserializer.isPresent()) {
            return kindOf(deserializer.get().getParameterTypes()[0]);
        }
        if (elementType(type) != null) {
            return isSupported(elementType(type)) ? "list" : null;
        }
        return textFactory(raw).isPresent() || textConstructor(raw).isPresent() ? "string" : null;
    }

    static Class<?> rawType(Type type) {
        if (type instanceof Class) {
            return (Class<?>) type;
        }
        if (type instanceof ParameterizedType) {
            return (Class<?>) ((ParameterizedType) type).getRawType();
        }
        // type variables, wildcards and generic arrays
        return Object.class;
    }

    /** The type of the elements, for the collections and arrays that can be created. */
    private static Type elementType(Type type) {
        Class<?> raw = rawType(type);
        if (raw.isArray()) {
            return raw.getComponentType();
        }
        if ((raw == Collection.class || raw == List.class || raw == Set.class || raw == Iterable.class)
                && type instanceof ParameterizedType) {
            return ((ParameterizedType) type).getActualTypeArguments()[0];
        }
        return null;
    }

    // From Java to JSON

    /** The JSON of a value. Domain objects become references. */
    static JsonElement toJson(Object value) {
        if (value == null) {
            return JsonNull.INSTANCE;
        }
        if (value instanceof Boolean) {
            return new JsonPrimitive((Boolean) value);
        }
        if (value instanceof Integer || value instanceof Short || value instanceof Byte) {
            return new JsonPrimitive((Number) value);
        }
        if (value instanceof BigDecimal) {
            return new JsonPrimitive(((BigDecimal) value).toPlainString());
        }
        if (value instanceof String || value instanceof Number || value instanceof Character) {
            // the other numbers go as text, since JavaScript would lose precision
            return new JsonPrimitive(value.toString());
        }
        if (value instanceof Enum) {
            return new JsonPrimitive(((Enum<?>) value).name());
        }
        if (value instanceof DomainObject) {
            return ObjectInspector.reference((DomainObject) value);
        }
        if (value instanceof JsonElement) {
            return (JsonElement) value;
        }
        if (value instanceof byte[]) {
            return new JsonPrimitive(Base64.getEncoder().encodeToString((byte[]) value));
        }
        if (value instanceof Class) {
            return new JsonPrimitive(((Class<?>) value).getName());
        }
        Optional<Method> serializer = serializer(value.getClass());
        if (serializer.isPresent()) {
            try {
                return toJson(serializer.get().invoke(null, value));
            } catch (ReflectiveOperationException e) {
                return new JsonPrimitive(value.toString());
            }
        }
        if (value instanceof Optional) {
            return toJson(((Optional<?>) value).orElse(null));
        }
        if (value instanceof BaseStream) {
            return toJson(((BaseStream<?, ?>) value).iterator());
        }
        if (value instanceof Iterable) {
            return toJson(((Iterable<?>) value).iterator());
        }
        if (value instanceof Iterator) {
            return listToJson((Iterator<?>) value);
        }
        if (value instanceof Object[]) {
            return toJson(Arrays.asList((Object[]) value));
        }
        return new JsonPrimitive(value.toString());
    }

    private static JsonArray listToJson(Iterator<?> elements) {
        JsonArray array = new JsonArray();
        while (elements.hasNext()) {
            if (array.size() == MAX_LISTED_ELEMENTS) {
                array.add(new JsonPrimitive("…"));
                break;
            }
            array.add(toJson(elements.next()));
        }
        return array;
    }

    /** The text of a value, as recorded in the audit log. */
    static String toText(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof DomainObject) {
            return ((DomainObject) value).getExternalId();
        }
        return toText(toJson(value));
    }

    static String toText(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return null;
        }
        return json.isJsonPrimitive() ? json.getAsString() : json.toString();
    }

    // From JSON to Java

    /**
     * Converts a JSON value to the given type.
     *
     * @throws IllegalArgumentException
     *             if the value is not valid for the type
     */
    static Object fromJson(JsonElement json, Type type) {
        Class<?> raw = rawType(type);
        if (json == null || json.isJsonNull()) {
            if (raw.isPrimitive()) {
                throw new IllegalArgumentException("A value of type " + raw.getName() + " can not be null");
            }
            return null;
        }
        try {
            return convert(json, type, Primitives.wrap(raw));
        } catch (InvocationTargetException e) {
            throw invalid(json, raw, e.getCause());
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw invalid(json, raw, e);
        }
    }

    private static IllegalArgumentException invalid(JsonElement json, Class<?> type, Throwable cause) {
        String text = json.toString();
        return new IllegalArgumentException("Invalid value for " + type.getSimpleName() + ": "
                + (text.length() > 100 ? text.substring(0, 100) + "…" : text)
                + (cause.getMessage() == null ? "" : " (" + cause.getMessage() + ")"), cause);
    }

    private static Object convert(JsonElement json, Type type, Class<?> raw) throws ReflectiveOperationException {
        if (raw == Boolean.class) {
            String text = json.getAsString();
            if (!text.equals("true") && !text.equals("false")) {
                throw new IllegalArgumentException("expected true or false");
            }
            return Boolean.valueOf(text);
        }
        if (raw == Character.class) {
            if (json.getAsString().length() != 1) {
                throw new IllegalArgumentException("expected a single character");
            }
            return json.getAsString().charAt(0);
        }
        if (Number.class.isAssignableFrom(raw) && KINDS.containsKey(raw)) {
            return convertNumber(new BigDecimal(json.getAsString().trim()), raw);
        }
        if (raw == String.class) {
            return json.getAsString();
        }
        if (raw.isEnum()) {
            return convertEnum(json.getAsString(), raw);
        }
        if (raw == byte[].class) {
            return Base64.getDecoder().decode(json.getAsString());
        }
        if (raw == DateTime.class) {
            return new DateTime(json.getAsString());
        }
        if (raw == LocalDate.class) {
            return LocalDate.parse(json.getAsString());
        }
        if (raw == LocalTime.class) {
            return LocalTime.parse(json.getAsString());
        }
        if (DomainObject.class.isAssignableFrom(raw)) {
            return raw.cast(ObjectInspector.find(json.getAsString()).orElseThrow(
                    () -> new IllegalArgumentException("there is no such object")));
        }
        if (JsonElement.class.isAssignableFrom(raw)) {
            return raw.cast(json);
        }
        if (raw == ImmutableJsonElement.class) {
            return ImmutableJsonElement.of(json);
        }
        Optional<Method> deserializer = deserializer(raw);
        if (deserializer.isPresent()) {
            return deserializer.get().invoke(null, fromJson(json, deserializer.get().getParameterTypes()[0]));
        }
        Type elementType = elementType(type);
        if (elementType != null) {
            return convertList(json.getAsJsonArray(), elementType, raw);
        }
        Optional<Method> factory = textFactory(raw);
        if (factory.isPresent()) {
            return factory.get().invoke(null, json.getAsString());
        }
        Optional<Constructor<?>> constructor = textConstructor(raw);
        if (constructor.isPresent()) {
            return constructor.get().newInstance(json.getAsString());
        }
        throw new IllegalArgumentException("values of this type are not supported");
    }

    private static Object convertNumber(BigDecimal number, Class<?> raw) {
        if (raw == Integer.class) {
            return number.intValueExact();
        } else if (raw == Long.class) {
            return number.longValueExact();
        } else if (raw == Short.class) {
            return number.shortValueExact();
        } else if (raw == Byte.class) {
            return number.byteValueExact();
        } else if (raw == BigInteger.class) {
            return number.toBigIntegerExact();
        } else if (raw == Float.class) {
            return number.floatValue();
        } else if (raw == Double.class) {
            return number.doubleValue();
        }
        return number;
    }

    private static Object convertEnum(String name, Class<?> raw) {
        return Arrays.stream(raw.getEnumConstants()).filter(constant -> ((Enum<?>) constant).name().equals(name)).findAny()
                .orElseThrow(() -> new IllegalArgumentException("unknown constant"));
    }

    private static Object convertList(JsonArray json, Type elementType, Class<?> raw) {
        List<Object> elements = new ArrayList<>();
        json.forEach(element -> elements.add(fromJson(element, elementType)));
        if (raw.isArray()) {
            Object array = Array.newInstance(raw.getComponentType(), elements.size());
            for (int i = 0; i < elements.size(); i++) {
                Array.set(array, i, elements.get(i));
            }
            return array;
        }
        return raw == Set.class ? new LinkedHashSet<>(elements) : elements;
    }

    // Value types of the domain model

    private static Optional<Method> serializer(Class<?> type) {
        return serializationMethod("serialize$", type).filter(method -> method.getParameterTypes()[0].isAssignableFrom(type));
    }

    private static Optional<Method> deserializer(Class<?> type) {
        return serializationMethod("deSerialize$", type).filter(method -> type.isAssignableFrom(method.getReturnType()));
    }

    private static Optional<Method> serializationMethod(String prefix, Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            final String name = current.getCanonicalName();
            Optional<Method> method = FenixFramework.getDomainModel().getAllValueTypes().stream()
                    .filter(vt -> !vt.isBuiltin() && !vt.isEnum() && vt.getBaseType().getFullname().equals(name))
                    .map(ValueType::getDomainName).sorted().map(vt -> prefix + vt.replace('.', '$'))
                    .map(ValueConverter::findSerializerMethod).filter(Objects::nonNull).findFirst();
            if (method.isPresent()) {
                return method;
            }
        }
        return Optional.empty();
    }

    private static Method findSerializerMethod(String name) {
        return Arrays.stream(ValueTypeSerializer.class.getDeclaredMethods()).filter(method -> method.getName().equals(name))
                .findAny().orElse(null);
    }

    // Other types that can be read from text

    private static Optional<Method> textFactory(Class<?> type) {
        return Arrays.stream(type.getMethods())
                .filter(method -> Modifier.isStatic(method.getModifiers()) && FACTORY_NAMES.contains(method.getName())
                        && method.getParameterCount() == 1 && method.getParameterTypes()[0].isAssignableFrom(String.class)
                        && type.isAssignableFrom(method.getReturnType()))
                .findFirst();
    }

    private static Optional<Constructor<?>> textConstructor(Class<?> type) {
        return Modifier.isAbstract(type.getModifiers()) ? Optional.empty() : Arrays.stream(type.getConstructors())
                .filter(constructor -> constructor.getParameterCount() == 1 && constructor.getParameterTypes()[0] == String.class)
                .findFirst();
    }

}
