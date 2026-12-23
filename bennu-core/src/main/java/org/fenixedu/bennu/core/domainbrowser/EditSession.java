package org.fenixedu.bennu.core.domainbrowser;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.fenixedu.bennu.core.domain.AuditLogEntry;
import org.fenixedu.bennu.core.domainbrowser.DetachedTransaction.TransactionLostException;
import org.joda.time.DateTime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import pt.ist.fenixframework.DomainObject;
import pt.ist.fenixframework.dml.DomainClass;
import pt.ist.fenixframework.dml.Slot;

/**
 * A sequence of changes to domain objects, made by one user inside a single transaction. The user sees the effect of each change
 * right away, but nobody else does until the session is committed.
 *
 * Everything that is committed is recorded in the audit log, by the same transaction.
 */
public class EditSession {

    /** The operation could not be performed, and may have been left half way. */
    public static class OperationFailedException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private OperationFailedException(Throwable cause) {
            super(ObjectInspector.messageOf(cause), cause);
        }
    }

    /** The session is over, and its changes were lost. */
    public static class SessionLostException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private SessionLostException(Throwable cause) {
            super(cause.getMessage(), cause);
        }
    }

    /** There are failed operations, and the user did not confirm that the others are to be committed. */
    public static class UnconfirmedFailuresException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    /** What is recorded in the audit log about something that was done. */
    private static class Record {
        private final DomainObject object;
        private final Class<?> type;
        private final String operation;
        private final String field;
        private final String oldValue;
        private final String newValue;
        private final String error;

        private Record(DomainObject object, Class<?> type, String operation, String field, String oldValue, String newValue,
                String error) {
            this.object = object;
            this.type = type;
            this.operation = operation;
            this.field = field;
            this.oldValue = oldValue;
            this.newValue = newValue;
            this.error = error;
        }

        private JsonObject json() {
            JsonObject json = new JsonObject();
            json.addProperty("object", object == null ? null : object.getExternalId());
            json.addProperty("type", type.getName());
            json.addProperty("operation", operation);
            json.addProperty("field", field);
            json.addProperty("oldValue", oldValue);
            json.addProperty("newValue", newValue);
            json.addProperty("error", error);
            return json;
        }

        private void audit(String session) {
            String operationName = error == null ? operation : operation + "_FAILED";
            String value = error == null ? newValue : newValue == null ? error : newValue + " → " + error;
            if (object == null) {
                AuditLogEntry.log(type, operationName, field, oldValue, value, session);
            } else {
                AuditLogEntry.log(object, operationName, field, oldValue, value, session);
            }
        }
    }

    private final String id = UUID.randomUUID().toString();
    private final String username;
    private final DateTime openedAt = new DateTime();
    private final DetachedTransaction transaction = new DetachedTransaction();
    private final List<Record> records = new ArrayList<>();
    private volatile long lastUsed = System.currentTimeMillis();

    EditSession(String username) {
        this.username = username;
    }

    public String getId() {
        return id;
    }

    String getUsername() {
        return username;
    }

    long getLastUsed() {
        return lastUsed;
    }

    synchronized boolean isOpen() {
        return transaction.isActive();
    }

    public synchronized JsonObject json() {
        JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("openedAt", openedAt.toString());
        json.addProperty("timeoutMinutes", EditSessions.timeoutMinutes());
        json.addProperty("open", isOpen());
        json.add("operations", records.stream().map(Record::json).collect(JsonArray::new, JsonArray::add, JsonArray::addAll));
        return json;
    }

    /** Runs a command that sees the uncommitted changes of this session. */
    public synchronized <T> T call(Supplier<T> command) {
        lastUsed = System.currentTimeMillis();
        try {
            return transaction.call(command);
        } catch (TransactionLostException e) {
            EditSessions.remove(this);
            throw new SessionLostException(e);
        } finally {
            lastUsed = System.currentTimeMillis();
        }
    }

    /**
     * Makes the changes permanent. The session is over, unless {@link UnconfirmedFailuresException} is thrown.
     */
    public synchronized void commit(boolean acceptFailures) {
        if (!acceptFailures && records.stream().anyMatch(record -> record.error != null)) {
            throw new UnconfirmedFailuresException();
        }
        EditSessions.remove(this);
        try {
            transaction.commit(() -> records.forEach(record -> record.audit(id)));
        } catch (TransactionLostException e) {
            throw new SessionLostException(e);
        }
    }

    public synchronized void abort() {
        EditSessions.remove(this);
        transaction.rollback();
    }

    // Operations

    /** Changes the value of a slot. */
    public void setSlot(String oid, String slotName, JsonElement json) {
        call(() -> {
            DomainObject object = object(oid);
            Slot slot = ObjectInspector.slot(object, slotName);
            Method setter = ObjectInspector.accessor(object, "set", slot.getName(), 1);
            return change(object, setter, AuditLogEntry.CHANGE, slotName,
                    ValueConverter.fromJson(json, setter.getGenericParameterTypes()[0]));
        });
    }

    /** Changes the object of a to-one relation, or clears it if there is no target. */
    public void setRelation(String oid, String role, String targetOid) {
        call(() -> {
            DomainObject object = object(oid);
            ObjectInspector.role(object, role, false);
            Method setter = ObjectInspector.accessor(object, "set", role, 1);
            return change(object, setter, AuditLogEntry.CHANGE, role,
                    targetOid == null ? null : target(targetOid, setter.getParameterTypes()[0]));
        });
    }

    private Void change(DomainObject object, Method setter, String operation, String field, Object value) {
        String oldValue = textOf(object, field);
        String newValue = ValueConverter.toText(value);
        perform(object, object.getClass(), operation, field, oldValue, newValue, () -> ObjectInspector.invoke(object, setter, value));
        return null;
    }

    public void addToRelation(String oid, String role, String targetOid) {
        changeSet(oid, role, targetOid, true);
    }

    public void removeFromRelation(String oid, String role, String targetOid) {
        changeSet(oid, role, targetOid, false);
    }

    private void changeSet(String oid, String role, String targetOid, boolean add) {
        call(() -> {
            DomainObject object = object(oid);
            ObjectInspector.role(object, role, true);
            Method method = ObjectInspector.accessor(object, add ? "add" : "remove", role, 1);
            DomainObject target = target(targetOid, method.getParameterTypes()[0]);
            perform(object, object.getClass(), add ? "ADD" : "REMOVE", role, add ? null : targetOid, add ? targetOid : null,
                    () -> ObjectInspector.invoke(object, method, target));
            return null;
        });
    }

    /** Invokes a method of an object, and returns the JSON of the result. */
    public JsonElement invoke(String oid, String signature, JsonArray arguments) {
        return call(() -> {
            DomainObject object = object(oid);
            Method method = ClassInspector.findBySignature(ClassInspector.instanceMethods(object.getClass()), signature)
                    .orElseThrow(() -> noSuch(object.getClass(), signature));
            if (signature.equals("delete()")) {
                delete(object, method);
                return JsonNull.INSTANCE;
            }
            Object[] values = arguments(method, arguments);
            Map<String, String> before = state(object);
            try {
                return perform(object, object.getClass(), "INVOKE", signature, null, arguments.toString(),
                        () -> ObjectInspector.invoke(object, method, values));
            } finally {
                recordChanges(object, before);
            }
        });
    }

    /** Invokes a static method of a domain class, and returns the JSON of the result. */
    public JsonElement invokeStatic(String className, String signature, JsonArray arguments) {
        return call(() -> {
            Class<?> type = domainClass(className);
            Method method = ClassInspector.findBySignature(ClassInspector.staticMethods(type), signature)
                    .orElseThrow(() -> noSuch(type, signature));
            Object[] values = arguments(method, arguments);
            return perform(null, type, "INVOKE", signature, null, arguments.toString(),
                    () -> ObjectInspector.invoke(null, method, values));
        });
    }

    /** Creates an object with one of the constructors of a domain class, and returns a reference to it. */
    public JsonElement create(String className, String signature, JsonArray arguments) {
        return call(() -> {
            Class<?> type = domainClass(className);
            Constructor<?> constructor = ClassInspector.findBySignature(ClassInspector.constructors(type), signature)
                    .orElseThrow(() -> noSuch(type, signature));
            Object[] values = arguments(constructor, arguments);
            int position = records.size();
            Object[] created = new Object[1];
            JsonElement result = perform(null, type, "CREATE", signature, null, arguments.toString(), () -> {
                constructor.setAccessible(true);
                try {
                    created[0] = constructor.newInstance(values);
                    return created[0];
                } catch (InstantiationException | IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            });
            // now there is an object to refer to
            DomainObject object = (DomainObject) created[0];
            records.set(position, new Record(object, type, "CREATE", signature, null, arguments.toString(), null));
            recordChanges(object, Collections.emptyMap());
            return result;
        });
    }

    /** Deletes an object, if it has a delete method. */
    public void delete(String oid) {
        call(() -> {
            DomainObject object = object(oid);
            delete(object, ObjectInspector.deleteMethod(object).orElseThrow(() -> noSuch(object.getClass(), "delete()")));
            return null;
        });
    }

    private void delete(DomainObject object, Method method) {
        JsonObject state = new JsonObject();
        state(object).forEach(state::addProperty);
        perform(object, object.getClass(), "DELETE", "delete()", state.toString(), null, () -> ObjectInspector.invoke(object, method));
    }

    // Support

    private interface Command {
        Object run() throws InvocationTargetException;
    }

    /**
     * Runs an operation and takes note of it. What comes before (finding the object, converting values) changes nothing, so its
     * failures are not recorded. But code that fails here may already have changed something.
     */
    private JsonElement perform(DomainObject object, Class<?> type, String operation, String field, String oldValue,
            String newValue, Command command) {
        try {
            Object result = command.run();
            JsonElement json = ValueConverter.toJson(result);
            String value = operation.equals("INVOKE") && !json.isJsonNull() ? newValue + " → " + ValueConverter.toText(json) : newValue;
            records.add(new Record(object, type, operation, field, oldValue, value, null));
            return json;
        } catch (InvocationTargetException | RuntimeException e) {
            Throwable cause = e instanceof InvocationTargetException ? e.getCause() : e;
            if (cause instanceof VirtualMachineError) {
                throw (VirtualMachineError) cause;
            }
            records.add(new Record(object, type, operation, field, oldValue, newValue, ObjectInspector.messageOf(cause)));
            throw new OperationFailedException(cause);
        }
    }

    /** The text of every slot and to-one relation of an object. */
    private static Map<String, String> state(DomainObject object) {
        Map<String, String> state = new LinkedHashMap<>();
        DomainClass domainClass = ObjectInspector.domainClass(object);
        ClassInspector.hierarchy(domainClass).stream().flatMap(dc -> dc.getSlotsList().stream()).map(Slot::getName)
                .forEach(slot -> state.put(slot, textOf(object, slot)));
        ClassInspector.roles(domainClass, true).forEach(role -> state.put(role.getName(), textOf(object, role.getName())));
        return state;
    }

    private static String textOf(DomainObject object, String field) {
        try {
            return ValueConverter.toText(ObjectInspector.read(object, field));
        } catch (InvocationTargetException | RuntimeException e) {
            return "(" + ObjectInspector.messageOf(e) + ")";
        }
    }

    /** Takes note of what an invocation changed in the object itself. */
    private void recordChanges(DomainObject object, Map<String, String> before) {
        if (ObjectInspector.find(object.getExternalId()).isPresent()) {
            state(object).forEach((field, value) -> {
                if (!Objects.equals(before.get(field), value)) {
                    records.add(new Record(object, object.getClass(), AuditLogEntry.CHANGE, field, before.get(field), value, null));
                }
            });
        }
    }

    private static DomainObject object(String oid) {
        return Optional.ofNullable(oid).flatMap(ObjectInspector::find)
                .orElseThrow(() -> new IllegalArgumentException("There is no object " + oid));
    }

    private static DomainObject target(String oid, Class<?> type) {
        DomainObject target = object(oid);
        if (!type.isInstance(target)) {
            throw new IllegalArgumentException(oid + " is a " + target.getClass().getName() + ", not a " + type.getName());
        }
        return target;
    }

    private static Class<?> domainClass(String name) {
        return Optional.ofNullable(name).flatMap(ClassInspector::findJavaClass)
                .orElseThrow(() -> new IllegalArgumentException("There is no domain class " + name));
    }

    private static IllegalArgumentException noSuch(Class<?> type, String signature) {
        return new IllegalArgumentException(type.getName() + " has no " + signature);
    }

    private static Object[] arguments(Executable executable, JsonArray json) {
        Type[] types = ClassInspector.parameterTypes(executable);
        if (json.size() != types.length) {
            throw new IllegalArgumentException("Expected " + types.length + " arguments but got " + json.size());
        }
        Object[] values = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            values[i] = ValueConverter.fromJson(json.get(i), types[i]);
        }
        return values;
    }

}
