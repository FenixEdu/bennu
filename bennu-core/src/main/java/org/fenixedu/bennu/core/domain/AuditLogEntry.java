package org.fenixedu.bennu.core.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

import javax.transaction.RollbackException;
import javax.transaction.Status;
import javax.transaction.Synchronization;
import javax.transaction.SystemException;

import org.fenixedu.bennu.core.security.Authenticate;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.io.BaseEncoding;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;

import pt.ist.fenixframework.DomainObject;
import pt.ist.fenixframework.FenixFramework;

/**
 * An entry of the audit log: who changed what, when, and the values before and after the change.
 *
 * The entries form a chain. The checksum of each entry covers its own data and the checksum of the entry before it, so changing,
 * removing or inserting an entry breaks the chain from that point on, which {@link #verify()} reports.
 *
 * The checksums are not signed. Someone able to write to the database can still recompute the whole chain, or drop its most recent
 * entries. For that reason, the checksum of every committed entry is also written to the application log, where it can be compared.
 *
 * Any module may record its own changes, with {@link #log(DomainObject, String, String, String, String)}. The entry belongs to the
 * running transaction: it is recorded only if the change it describes is.
 */
public class AuditLogEntry extends AuditLogEntry_Base {

    private static final Logger logger = LoggerFactory.getLogger(AuditLogEntry.class);

    /** The operation of a change to the value of a field. */
    public static final String CHANGE = "CHANGE";

    /** Values are kept in text columns, limited to 64KB. Longer ones are cut, and identified by their size and digest. */
    static final int MAX_VALUE_LENGTH = 10_000;

    private AuditLogEntry(DomainObject object, String objectType, String operation, String field, String oldValue,
            String newValue, String context) {
        Bennu bennu = Bennu.getInstance();
        AuditLogEntry previous = bennu.getLastAuditLogEntry();
        User user = Authenticate.getUser();

        setSequenceNumber(previous == null ? 1 : previous.getSequenceNumber() + 1);
        setRecordedAtMillis(System.currentTimeMillis());
        setUsername(user == null ? null : user.getUsername());
        setObjectId(object == null ? null : object.getExternalId());
        setObjectType(objectType);
        setOperation(Objects.requireNonNull(operation));
        setField(limit(field));
        setOldValue(limit(oldValue));
        setNewValue(limit(newValue));
        setContext(context);
        setPreviousChecksum(previous == null ? null : previous.getChecksum());
        setChecksum(computeChecksum());

        setPrevious(previous);
        bennu.setLastAuditLogEntry(this);
        logAfterCommit(getSequenceNumber(), getChecksum());
    }

    /**
     * Records the change of a field, in the current transaction.
     */
    public static AuditLogEntry log(DomainObject object, String field, String oldValue, String newValue) {
        return log(object, CHANGE, field, oldValue, newValue, null);
    }

    /**
     * Records an operation over an object, in the current transaction.
     *
     * @param object
     *            the changed object
     * @param operation
     *            the kind of operation, such as {@link #CHANGE}
     * @param field
     *            the field that changed (or the invoked method)
     * @param oldValue
     *            the value before the operation, if any
     * @param newValue
     *            the value after the operation, if any
     * @param context
     *            what groups this entry with others, if anything
     */
    public static AuditLogEntry log(DomainObject object, String operation, String field, String oldValue, String newValue,
            String context) {
        return new AuditLogEntry(object, object.getClass().getName(), operation, field, oldValue, newValue, context);
    }

    /**
     * Records an operation that concerns a type and not one of its instances, in the current transaction.
     */
    public static AuditLogEntry log(Class<?> type, String operation, String field, String oldValue, String newValue,
            String context) {
        return new AuditLogEntry(null, type.getName(), operation, field, oldValue, newValue, context);
    }

    /**
     * The most recent entries, newest first.
     *
     * @param before
     *            return only entries older than this sequence number ({@code null} to start at the most recent)
     */
    public static List<AuditLogEntry> latest(Long before, int limit, Predicate<AuditLogEntry> filter) {
        List<AuditLogEntry> result = new ArrayList<>();
        Set<AuditLogEntry> visited = new HashSet<>();
        AuditLogEntry entry = Bennu.getInstance().getLastAuditLogEntry();
        // a manipulated log may have cycles
        while (entry != null && result.size() < limit && visited.add(entry)) {
            if ((before == null || entry.getSequenceNumber() < before) && filter.test(entry)) {
                result.add(entry);
            }
            entry = entry.getPrevious();
        }
        return result;
    }

    /**
     * Checks the whole log for signs of manipulation.
     */
    public static Verification verify() {
        List<Problem> problems = new ArrayList<>();
        Set<AuditLogEntry> visited = new HashSet<>();
        AuditLogEntry last = Bennu.getInstance().getLastAuditLogEntry();
        AuditLogEntry entry = last;
        while (entry != null) {
            if (!visited.add(entry)) {
                problems.add(new Problem(entry, ProblemType.CYCLE));
                break;
            }
            AuditLogEntry previous = entry.getPrevious();
            if (!entry.computeChecksum().equals(entry.getChecksum())) {
                problems.add(new Problem(entry, ProblemType.CHANGED));
            }
            if (previous == null) {
                if (entry.getSequenceNumber() != 1 || entry.getPreviousChecksum() != null) {
                    problems.add(new Problem(entry, ProblemType.PREVIOUS_MISSING));
                }
            } else if (!Objects.equals(entry.getPreviousChecksum(), previous.getChecksum())
                    || entry.getSequenceNumber() != previous.getSequenceNumber() + 1) {
                problems.add(new Problem(entry, ProblemType.PREVIOUS_MISMATCH));
            }
            entry = previous;
        }
        return new Verification(visited.size(), last == null ? null : last.getChecksum(), problems);
    }

    public DateTime getRecordedAt() {
        return new DateTime(getRecordedAtMillis());
    }

    private String computeChecksum() {
        // a JSON array, so that text moved from one field to the next gives a different checksum
        JsonArray data = new JsonArray();
        data.add(new JsonPrimitive(getSequenceNumber()));
        data.add(new JsonPrimitive(getRecordedAtMillis()));
        for (String value : new String[] { getUsername(), getObjectId(), getObjectType(), getOperation(), getField(),
                getOldValue(), getNewValue(), getContext(), getPreviousChecksum() }) {
            data.add(value == null ? JsonNull.INSTANCE : new JsonPrimitive(value));
        }
        return sha256(data.toString());
    }

    private static String limit(String value) {
        if (value == null || value.length() <= MAX_VALUE_LENGTH) {
            return value;
        }
        // do not cut a surrogate pair in half: the database would not keep it
        int end = Character.isHighSurrogate(value.charAt(MAX_VALUE_LENGTH - 1)) ? MAX_VALUE_LENGTH - 1 : MAX_VALUE_LENGTH;
        return value.substring(0, end) + "… [" + value.length() + " characters, SHA-256 " + sha256(value) + "]";
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return BaseEncoding.base16().lowerCase().encode(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void logAfterCommit(final long sequenceNumber, final String checksum) {
        try {
            FenixFramework.getTransaction().registerSynchronization(new Synchronization() {
                @Override
                public void beforeCompletion() {
                }

                @Override
                public void afterCompletion(int status) {
                    if (status == Status.STATUS_COMMITTED) {
                        logger.info("Audit log entry {} has checksum {}", sequenceNumber, checksum);
                    }
                }
            });
        } catch (RollbackException | SystemException e) {
            throw new IllegalStateException(e);
        }
    }

    public enum ProblemType {
        /** the data of the entry does not match its checksum */
        CHANGED,
        /** the entry does not follow the one before it: something was changed, removed or inserted there */
        PREVIOUS_MISMATCH,
        /** the log starts at an entry that is not the first one: older entries were removed */
        PREVIOUS_MISSING,
        /** the log goes back to an entry already visited */
        CYCLE
    }

    public static class Problem {
        private final AuditLogEntry entry;
        private final ProblemType type;

        private Problem(AuditLogEntry entry, ProblemType type) {
            this.entry = entry;
            this.type = type;
        }

        public AuditLogEntry getEntry() {
            return entry;
        }

        public ProblemType getType() {
            return type;
        }
    }

    public static class Verification {
        private final int entryCount;
        private final String lastChecksum;
        private final List<Problem> problems;

        private Verification(int entryCount, String lastChecksum, List<Problem> problems) {
            this.entryCount = entryCount;
            this.lastChecksum = lastChecksum;
            this.problems = Collections.unmodifiableList(problems);
        }

        public boolean isValid() {
            return problems.isEmpty();
        }

        public int getEntryCount() {
            return entryCount;
        }

        /** To compare with the one in the application log, as the removal of the most recent entries leaves no other trace. */
        public String getLastChecksum() {
            return lastChecksum;
        }

        public List<Problem> getProblems() {
            return problems;
        }
    }

    // Make the data of the entries readable by other modules

    @Override
    public long getSequenceNumber() {
        return super.getSequenceNumber();
    }

    @Override
    public String getUsername() {
        return super.getUsername();
    }

    @Override
    public String getObjectId() {
        return super.getObjectId();
    }

    @Override
    public String getObjectType() {
        return super.getObjectType();
    }

    @Override
    public String getOperation() {
        return super.getOperation();
    }

    @Override
    public String getField() {
        return super.getField();
    }

    @Override
    public String getOldValue() {
        return super.getOldValue();
    }

    @Override
    public String getNewValue() {
        return super.getNewValue();
    }

    @Override
    public String getContext() {
        return super.getContext();
    }

    @Override
    public String getChecksum() {
        return super.getChecksum();
    }

}
