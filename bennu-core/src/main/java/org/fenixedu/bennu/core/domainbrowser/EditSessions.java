package org.fenixedu.bennu.core.domainbrowser;

import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.fenixedu.bennu.core.domain.User;
import org.fenixedu.bennu.core.util.CoreConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The open edit sessions, at most one for each user.
 *
 * A session holds a transaction, so it only exists in the server where it was opened. The ones left idle are aborted, since open
 * transactions keep the framework from discarding old versions of the objects.
 */
public final class EditSessions {

    private static final Logger logger = LoggerFactory.getLogger(EditSessions.class);

    private static final Map<String, EditSession> sessions = new ConcurrentHashMap<>();

    private static ScheduledExecutorService cleaner;

    private EditSessions() {
    }

    static int timeoutMinutes() {
        return CoreConfiguration.getConfiguration().domainBrowserSessionTimeout();
    }

    /** The session of the user, if there is one. */
    public static Optional<EditSession> find(User user) {
        return Optional.ofNullable(sessions.get(user.getUsername()));
    }

    /** The session with the given id, if it belongs to the user. */
    public static Optional<EditSession> find(User user, String id) {
        return find(user).filter(session -> session.getId().equals(id));
    }

    /** Opens a session for the user, or returns the one already open. */
    public static synchronized EditSession open(User user) {
        final String username = user.getUsername();
        EditSession session = sessions.get(username);
        if (session == null) {
            session = new EditSession(username);
            sessions.put(username, session);
            startCleaner();
        }
        return session;
    }

    static void remove(EditSession session) {
        sessions.remove(session.getUsername(), session);
    }

    private static void startCleaner() {
        if (cleaner == null) {
            cleaner = Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "domain-browser-session-cleaner");
                thread.setDaemon(true);
                return thread;
            });
            cleaner.scheduleWithFixedDelay(() -> abortIdle(TimeUnit.MINUTES.toMillis(timeoutMinutes())), 1, 1, TimeUnit.MINUTES);
        }
    }

    static void abortIdle(long maxIdleMillis) {
        for (EditSession session : new ArrayList<>(sessions.values())) {
            // the session may be used while waiting for its lock
            synchronized (session) {
                if (System.currentTimeMillis() - session.getLastUsed() >= maxIdleMillis) {
                    try {
                        logger.info("Aborting the idle edit session {} of {}", session.getId(), session.getUsername());
                        session.abort();
                    } catch (RuntimeException | Error e) {
                        logger.error("Could not abort the edit session {}", session.getId(), e);
                    }
                }
            }
        }
    }

    /** Aborts every session. */
    public static synchronized void shutdown() {
        if (cleaner != null) {
            cleaner.shutdownNow();
            cleaner = null;
        }
        abortIdle(0);
    }

}
