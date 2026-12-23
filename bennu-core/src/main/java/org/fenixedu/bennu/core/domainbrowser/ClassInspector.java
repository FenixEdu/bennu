package org.fenixedu.bennu.core.domainbrowser;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import pt.ist.fenixframework.FenixFramework;
import pt.ist.fenixframework.dml.DomainClass;
import pt.ist.fenixframework.dml.ModifiableEntity;
import pt.ist.fenixframework.dml.Role;
import pt.ist.fenixframework.dml.Slot;

/**
 * What a domain class has: slots and relations, from the domain model, and constructors and methods, from the Java class.
 */
public final class ClassInspector {

    private ClassInspector() {
    }

    // Domain model

    static Optional<DomainClass> findDomainClass(String name) {
        return Optional.ofNullable(FenixFramework.getDomainModel().findClass(name));
    }

    static Optional<Class<?>> findJavaClass(String name) {
        return findDomainClass(name).map(domainClass -> {
            try {
                return Class.forName(domainClass.getFullName());
            } catch (ClassNotFoundException e) {
                return null;
            }
        });
    }

    /** The domain class and its superclasses, from the most specific to the most general. */
    static List<DomainClass> hierarchy(DomainClass domainClass) {
        List<DomainClass> result = new ArrayList<>();
        for (DomainClass dc = domainClass; dc != null; dc = (DomainClass) dc.getSuperclass()) {
            result.add(dc);
        }
        return result;
    }

    /** The relations that can be navigated from the class. Unidirectional relations have no name on one of the sides. */
    static Stream<Role> roles(DomainClass domainClass, boolean toOne) {
        return hierarchy(domainClass).stream().flatMap(dc -> dc.getRoleSlotsList().stream())
                .filter(role -> role.getName() != null && (role.getMultiplicityUpper() == 1) == toOne)
                .sorted(Comparator.comparing(Role::getName));
    }

    static JsonArray modifiers(ModifiableEntity entity) {
        return entity.getModifiers().stream().map(modifier -> new JsonPrimitive(modifier.name())).collect(JsonArray::new,
                JsonArray::add, JsonArray::addAll);
    }

    /** The domain classes whose name contains every word of the query. */
    public static JsonArray search(String query) {
        String[] words = query == null ? new String[0] : query.toLowerCase().trim().split("\\s+");
        return FenixFramework.getDomainModel().getDomainClasses().stream()
                .filter(domainClass -> Arrays.stream(words).allMatch(domainClass.getFullName().toLowerCase()::contains))
                .sorted(Comparator.comparing(DomainClass::getName).thenComparing((DomainClass domainClass) -> domainClass.getFullName()))
                .map(ClassInspector::summary).collect(JsonArray::new, JsonArray::add, JsonArray::addAll);
    }

    private static JsonObject summary(DomainClass domainClass) {
        JsonObject json = new JsonObject();
        json.addProperty("name", domainClass.getFullName());
        if (domainClass.getSuperclass() != null) {
            json.addProperty("superclass", domainClass.getSuperclass().getFullName());
        }
        json.addProperty("abstract", findJavaClass(domainClass.getFullName())
                .map(type -> Modifier.isAbstract(type.getModifiers())).orElse(true));
        return json;
    }

    /** Everything about a class, or nothing if it isn't a domain class. */
    public static Optional<JsonObject> describe(String className) {
        return findDomainClass(className).map(domainClass -> {
            JsonObject json = summary(domainClass);
            json.add("slots", slots(domainClass));
            json.add("relations", Stream.concat(roles(domainClass, true), roles(domainClass, false)).map(ClassInspector::role)
                    .collect(JsonArray::new, JsonArray::add, JsonArray::addAll));
            json.add("subclasses", FenixFramework.getDomainModel().getDomainClasses().stream()
                    .filter(other -> other.getSuperclass() == domainClass).map(DomainClass::getFullName).sorted()
                    .map(JsonPrimitive::new).collect(JsonArray::new, JsonArray::add, JsonArray::addAll));
            Optional<Class<?>> type = findJavaClass(className);
            json.add("constructors", executables(type.map(ClassInspector::constructors).orElse(Collections.emptyList())));
            json.add("staticMethods", executables(type.map(ClassInspector::staticMethods).orElse(Collections.emptyList())));
            return json;
        });
    }

    private static JsonArray slots(DomainClass domainClass) {
        return hierarchy(domainClass).stream().flatMap(dc -> dc.getSlotsList().stream())
                .sorted(Comparator.comparing(Slot::getName)).map(slot -> {
                    JsonObject json = new JsonObject();
                    json.addProperty("name", slot.getName());
                    json.addProperty("type", slot.getTypeName());
                    json.add("modifiers", modifiers(slot));
                    json.addProperty("required", slot.hasOption(Slot.Option.REQUIRED));
                    return json;
                }).collect(JsonArray::new, JsonArray::add, JsonArray::addAll);
    }

    static JsonObject role(Role role) {
        JsonObject json = new JsonObject();
        json.addProperty("name", role.getName());
        json.addProperty("type", role.getType().getFullName());
        json.add("modifiers", modifiers(role));
        json.addProperty("required", role.getMultiplicityLower() > 0);
        json.addProperty("many", role.getMultiplicityUpper() != 1);
        return json;
    }

    // Java class

    /** Whether the class belongs to the framework, instead of being a domain class or one generated for it. */
    private static boolean isFrameworkClass(Class<?> type) {
        return type == null || type == Object.class || type.getName().startsWith("pt.ist.fenixframework.core.")
                || type.getName().startsWith("pt.ist.fenixframework.backend.");
    }

    /** The class and its superclasses, up to where the framework starts. */
    static List<Class<?>> javaHierarchy(Class<?> type) {
        List<Class<?>> result = new ArrayList<>();
        for (Class<?> current = type; !isFrameworkClass(current); current = current.getSuperclass()) {
            result.add(current);
        }
        return result;
    }

    /** All the methods that can be invoked on the instances of a class, whatever their visibility. */
    static List<Method> instanceMethods(Class<?> type) {
        return methods(type, method -> !Modifier.isStatic(method.getModifiers()));
    }

    /** The static methods of a class. Many are factories, and the only proper way to create instances. */
    static List<Method> staticMethods(Class<?> type) {
        return methods(type, method -> Modifier.isStatic(method.getModifiers()));
    }

    private static List<Method> methods(Class<?> type, Predicate<Method> filter) {
        Set<String> signatures = new HashSet<>();
        return javaHierarchy(type).stream().flatMap(current -> Arrays.stream(current.getDeclaredMethods()))
                // names with $ belong to the code generated by the framework and by the compiler
                .filter(method -> !method.isSynthetic() && !method.isBridge() && !method.getName().contains("$"))
                .filter(filter)
                // the most specific class comes first, so what is left out are the overridden methods
                .filter(method -> signatures.add(signature(method)))
                .sorted(Comparator.comparing(ClassInspector::signature)).collect(Collectors.toList());
    }

    static List<Constructor<?>> constructors(Class<?> type) {
        if (Modifier.isAbstract(type.getModifiers())) {
            return Collections.emptyList();
        }
        return Arrays.stream(type.getDeclaredConstructors()).filter(constructor -> !constructor.isSynthetic())
                // used by the framework to load existing objects
                .filter(constructor -> Arrays.stream(constructor.getParameterTypes())
                        .noneMatch(parameter -> parameter.getName().startsWith("pt.ist.fenixframework.core.DomainObjectAllocator")))
                .sorted(Comparator.comparing(ClassInspector::signature)).collect(Collectors.toList());
    }

    /** The name and parameter types, which identify a method (or constructor) of a class. */
    static String signature(Executable executable) {
        String name = executable instanceof Constructor ? executable.getDeclaringClass().getSimpleName() : executable.getName();
        return name + Arrays.stream(executable.getParameterTypes()).map(Class::getTypeName)
                .collect(Collectors.joining(", ", "(", ")"));
    }

    static <T extends Executable> Optional<T> findBySignature(List<T> executables, String signature) {
        return executables.stream().filter(executable -> signature(executable).equals(signature)).findAny();
    }

    static JsonArray executables(List<? extends Executable> executables) {
        return executables.stream().map(ClassInspector::describe).collect(JsonArray::new, JsonArray::add, JsonArray::addAll);
    }

    private static JsonObject describe(Executable executable) {
        JsonObject json = new JsonObject();
        json.addProperty("signature", signature(executable));
        json.addProperty("name", executable instanceof Constructor ? executable.getDeclaringClass().getSimpleName()
                : executable.getName());
        json.addProperty("declaredIn", executable.getDeclaringClass().getName());
        json.addProperty("visibility", Modifier.isPublic(executable.getModifiers()) ? "public"
                : Modifier.isProtected(executable.getModifiers()) ? "protected"
                        : Modifier.isPrivate(executable.getModifiers()) ? "private" : "package");
        // accessors generated by the framework: the interface already has better ways to do the same
        json.addProperty("generated", executable.getDeclaringClass().getSimpleName().endsWith("_Base"));
        if (executable instanceof Method) {
            json.addProperty("returns", ((Method) executable).getGenericReturnType().getTypeName());
        }

        JsonArray parameters = new JsonArray();
        boolean supported = true;
        Type[] types = parameterTypes(executable);
        for (int i = 0; i < types.length; i++) {
            Parameter parameter = executable.getParameters()[i];
            JsonObject parameterJson = ValueConverter.describe(types[i]);
            parameterJson.addProperty("type", types[i].getTypeName());
            if (parameter.isNamePresent()) {
                parameterJson.addProperty("name", parameter.getName());
            }
            parameters.add(parameterJson);
            supported &= ValueConverter.isSupported(types[i]) || !ValueConverter.rawType(types[i]).isPrimitive();
        }
        json.add("parameters", parameters);
        json.addProperty("supported", supported);
        return json;
    }

    static Type[] parameterTypes(Executable executable) {
        Type[] generic = executable.getGenericParameterTypes();
        // the generic types may leave out parameters added by the compiler
        return generic.length == executable.getParameterCount() ? generic : executable.getParameterTypes();
    }

}
