package org.fenixedu.bennu.core.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Locale;

import org.fenixedu.bennu.core.domain.AuditLogEntry.ProblemType;
import org.fenixedu.bennu.core.domain.AuditLogEntry.Verification;
import org.fenixedu.bennu.core.security.Authenticate;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import pt.ist.fenixframework.FenixFramework;
import pt.ist.fenixframework.test.core.FenixFrameworkRunner;

@RunWith(FenixFrameworkRunner.class)
public class AuditLogEntryTest {

    private AuditLogEntry first;
    private AuditLogEntry second;
    private AuditLogEntry third;

    @Before
    public void log() {
        Bennu.getInstance().setLastAuditLogEntry(null);
        User user = new User(new UserProfile("Ana", "Silva", null, "ana@example.org", Locale.getDefault()));
        Authenticate.mock(user, "test");
        first = AuditLogEntry.log(user, "email", "a", "b");
        second = AuditLogEntry.log(user, "email", "b", null);
        third = AuditLogEntry.log(User.class, "INVOKE", "x()", null, "[]", "session");
    }

    @After
    public void clear() {
        Authenticate.unmock();
    }

    private static void assertProblem(AuditLogEntry entry, ProblemType type) {
        Verification verification = AuditLogEntry.verify();
        assertFalse(verification.isValid());
        assertTrue(verification.getProblems().stream().anyMatch(p -> p.getEntry() == entry && p.getType() == type));
    }

    @Test
    public void entriesHaveWhoWhenAndWhat() {
        assertEquals(Authenticate.getUser().getUsername(), first.getUsername());
        assertEquals(Authenticate.getUser().getExternalId(), first.getObjectId());
        assertEquals(User.class.getName(), first.getObjectType());
        assertEquals("email", first.getField());
        assertEquals("a", first.getOldValue());
        assertEquals("b", first.getNewValue());
        assertTrue(Math.abs(System.currentTimeMillis() - first.getRecordedAt().getMillis()) < 60_000);
        assertNull(third.getObjectId());
        assertEquals(3, third.getSequenceNumber());
    }

    @Test
    public void untouchedLogIsValid() {
        Verification verification = AuditLogEntry.verify();
        assertTrue(verification.isValid());
        assertEquals(3, verification.getEntryCount());
        assertEquals(third.getChecksum(), verification.getLastChecksum());
        assertNotEquals(first.getChecksum(), second.getChecksum());
    }

    @Test
    public void emptyLogIsValid() {
        Bennu.getInstance().setLastAuditLogEntry(null);
        assertTrue(AuditLogEntry.verify().isValid());
    }

    @Test
    public void changedValueIsDetected() {
        first.setNewValue("c");
        assertProblem(first, ProblemType.CHANGED);
    }

    @Test
    public void everyFieldIsCovered() {
        second.setUsername("other");
        assertProblem(second, ProblemType.CHANGED);
        second.setUsername(first.getUsername());
        assertTrue(AuditLogEntry.verify().isValid());
        second.setRecordedAtMillis(second.getRecordedAtMillis() + 1);
        assertProblem(second, ProblemType.CHANGED);
        second.setRecordedAtMillis(second.getRecordedAtMillis() - 1);
        // null and empty are different
        second.setNewValue("");
        assertProblem(second, ProblemType.CHANGED);
    }

    @Test
    public void replacedChecksumIsDetectedInTheNextEntry() {
        first.setChecksum(third.getChecksum());
        assertProblem(second, ProblemType.PREVIOUS_MISMATCH);
    }

    @Test
    public void removedEntryIsDetected() {
        third.setPrevious(first);
        assertProblem(third, ProblemType.PREVIOUS_MISMATCH);
    }

    @Test
    public void removedBeginningIsDetected() {
        second.setPrevious(null);
        assertProblem(second, ProblemType.PREVIOUS_MISSING);
    }

    @Test
    public void cycleIsDetectedAndDoesNotHang() {
        first.setPrevious(third);
        assertProblem(third, ProblemType.CYCLE);
        assertEquals(3, AuditLogEntry.latest(null, 100, e -> true).size());
    }

    @Test
    public void latestIsPagedAndFiltered() {
        assertEquals(Arrays.asList(third, second), AuditLogEntry.latest(null, 2, e -> true));
        assertEquals(Arrays.asList(first), AuditLogEntry.latest(2L, 2, e -> true));
        assertEquals(1, AuditLogEntry.latest(null, 9, e -> "session".equals(e.getContext())).size());
    }

    @Test
    public void longValuesAreCut() {
        String value = new String(new char[50_000]).replace("\0", "é");
        AuditLogEntry entry = AuditLogEntry.log(FenixFramework.getDomainRoot(), "x", null, value);
        assertTrue(entry.getNewValue().length() < AuditLogEntry.MAX_VALUE_LENGTH + 200);
        assertTrue(entry.getNewValue().contains("50000 characters"));
        assertTrue(AuditLogEntry.verify().isValid());
    }

}
