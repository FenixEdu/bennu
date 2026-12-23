package org.fenixedu.bennu.core.domainbrowser;

import java.util.function.Supplier;

import javax.transaction.Status;
import javax.transaction.SystemException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import pt.ist.fenixframework.FenixFramework;
import pt.ist.fenixframework.Transaction;
import pt.ist.fenixframework.TransactionManager;

/**
 * A write transaction that outlives the request where it began. Between uses it is suspended, attached to no thread and holding no
 * database connection.
 *
 * When resumed, the framework checks that nothing read by this transaction was changed in the meantime by another one. If it was,
 * this transaction can no longer commit, and {@link TransactionLostException} is thrown.
 *
 * Every request already runs in a read-only transaction, which can not be suspended: the framework refuses to resume it once other
 * transactions commit. So it ends here and a new one begins afterwards, as the framework itself does for {@code @Atomic} methods
 * that write. This class must therefore not be used inside a write transaction, which would be committed.
 *
 * Instances are not thread safe.
 */
class DetachedTransaction {

    private static final Logger logger = LoggerFactory.getLogger(DetachedTransaction.class);

    /** The transaction is over, without having been committed. */
    static class TransactionLostException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        TransactionLostException(Throwable cause) {
            super(ObjectInspector.messageOf(cause), cause);
        }
    }

    private Transaction transaction;

    DetachedTransaction() {
        this.transaction = outsideCurrentTransaction(() -> {
            try {
                manager().begin(false);
                return (Transaction) manager().suspend();
            } catch (Exception e) {
                discardCurrentTransaction();
                throw new IllegalStateException("Could not begin a transaction", e);
            }
        });
    }

    boolean isActive() {
        return transaction != null;
    }

    /** Runs a command inside the transaction. */
    <T> T call(Supplier<T> command) {
        return outsideCurrentTransaction(() -> {
            resume();
            try {
                return command.get();
            } finally {
                suspend();
            }
        });
    }

    /**
     * Runs a last command and commits. The transaction is over, whatever the outcome.
     */
    void commit(Runnable lastCommand) {
        outsideCurrentTransaction(() -> {
            resume();
            Transaction current = transaction;
            transaction = null;
            try {
                lastCommand.run();
                manager().commit();
            } catch (Exception | Error e) {
                if (isCommitted(current)) {
                    // the failure is of something that runs after the commit
                    logger.error("The transaction was committed, but a commit listener failed", e);
                } else {
                    throw new TransactionLostException(e);
                }
            } finally {
                discardCurrentTransaction();
            }
            return null;
        });
    }

    void rollback() {
        if (transaction != null) {
            outsideCurrentTransaction(() -> {
                try {
                    resume();
                } catch (TransactionLostException e) {
                    // it had ended already
                    logger.debug("Could not resume a transaction to abort it", e);
                }
                transaction = null;
                discardCurrentTransaction();
                return null;
            });
        }
    }

    private void resume() {
        if (transaction == null) {
            throw new IllegalStateException("The transaction is over");
        }
        try {
            manager().resume(transaction);
        } catch (Exception | Error e) {
            transaction = null;
            discardCurrentTransaction();
            throw new TransactionLostException(e);
        }
    }

    private void suspend() {
        Transaction current = manager().getTransaction();
        if (current != transaction) {
            // the command ended the transaction, on its own
            transaction = null;
            discardCurrentTransaction();
            throw new TransactionLostException(new IllegalStateException("The transaction was ended by the invoked code"));
        }
        try {
            transaction = (Transaction) manager().suspend();
        } catch (SystemException e) {
            transaction = null;
            discardCurrentTransaction();
            throw new TransactionLostException(e);
        }
    }

    private static boolean isCommitted(Transaction transaction) {
        try {
            return transaction.getStatus() == Status.STATUS_COMMITTED;
        } catch (SystemException e) {
            return false;
        }
    }

    private static TransactionManager manager() {
        return FenixFramework.getTransactionManager();
    }

    /** Leaves the thread without a transaction. */
    private static void discardCurrentTransaction() {
        try {
            if (manager().getTransaction() != null) {
                manager().rollback();
            }
        } catch (Exception | Error e) {
            logger.warn("Could not abort a transaction", e);
        }
        // when resuming fails half way, only the underlying transaction is left in the thread
        if (jvstm.Transaction.isInTransaction()) {
            jvstm.Transaction.abort();
        }
    }

    private static <T> T outsideCurrentTransaction(Supplier<T> command) {
        boolean insideTransaction = manager().getTransaction() != null;
        try {
            if (insideTransaction) {
                manager().commit();
            }
            try {
                return command.get();
            } finally {
                if (insideTransaction) {
                    manager().begin(true);
                }
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

}
