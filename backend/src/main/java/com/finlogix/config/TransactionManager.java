package com.finlogix.config;

import com.finlogix.exceptions.DataAccessException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Re-entrant {@link ThreadLocal}-backed JDBC transaction coordinator.
 * Nested transactional calls reuse the active thread-bound connection and let
 * the outermost
 * boundary control commit, rollback, and connection closure.
 */
public class TransactionManager {

    private final DatabaseConfig databaseConfig;
    private final ThreadLocal<Connection> txConnection = new ThreadLocal<>();

    public TransactionManager(DatabaseConfig databaseConfig) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig must not be null");
    }

    /**
     * For test stubs (such as {@code NoOpTransactionManager}) that do not use JDBC
     * connections.
     */
    protected TransactionManager() {
        this.databaseConfig = null;
    }

    public <T> T executeInTransaction(Supplier<T> action) {
        Objects.requireNonNull(action, "action must not be null");
        if (isTransactionActive()) {
            // Re-entrant call: outermost transaction boundary owns commit/rollback/close.
            return action.get();
        }

        Connection conn = openConnectionWrapped();
        boolean previousAutoCommit = true;
        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            txConnection.set(conn);

            T result = action.get();
            conn.commit();
            return result;
        } catch (Throwable ex) {
            rollbackQuietly(conn, ex);
            if (ex instanceof RuntimeException runtimeEx) {
                throw runtimeEx;
            }
            if (ex instanceof Error err) {
                throw err;
            }
            throw new DataAccessException("Transaction failed: " + ex.getMessage(), ex);
        } finally {
            txConnection.remove();
            restoreAutoCommitAndCloseQuietly(conn, previousAutoCommit);
        }
    }

    public void executeInTransactionVoid(Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        executeInTransaction(() -> {
            action.run();
            return null;
        });
    }

    /**
     * Returns the active thread-bound connection if a transaction is active,
     * otherwise opens a new auto-commit connection.
     */
    public Connection getConnection() throws SQLException {
        Connection active = txConnection.get();
        if (active != null) {
            return active;
        }
        return openConnectionRaw();
    }

    public boolean isTransactionActive() {
        return txConnection.get() != null;
    }

    /**
     * Begins an externally managed transaction on the current thread (used by
     * {@code TestDbSupport}).
     */
    public void beginManagedTransaction() {
        if (isTransactionActive()) {
            throw new IllegalStateException("A transaction is already active on the current thread.");
        }
        Connection conn = openConnectionWrapped();
        try {
            conn.setAutoCommit(false);
            txConnection.set(conn);
        } catch (SQLException e) {
            closeQuietly(conn);
            throw new DataAccessException("Failed to start managed transaction: " + e.getMessage(), e);
        }
    }

    /**
     * Unconditionally rolls back and closes the externally managed transaction on
     * the current thread.
     */
    public void rollbackManagedTransaction() {
        Connection conn = txConnection.get();
        if (conn == null) {
            return;
        }
        txConnection.remove();
        try {
            conn.rollback();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to roll back managed transaction: " + e.getMessage(), e);
        } finally {
            restoreAutoCommitAndCloseQuietly(conn, true);
        }
    }

    private Connection openConnectionWrapped() {
        try {
            return openConnectionRaw();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to open JDBC connection: " + e.getMessage(), e);
        }
    }

    private Connection openConnectionRaw() throws SQLException {
        if (databaseConfig == null) {
            throw new IllegalStateException("DatabaseConfig is not configured.");
        }
        return databaseConfig.openConnection();
    }

    private static void rollbackQuietly(Connection conn, Throwable primaryFailure) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            primaryFailure.addSuppressed(rollbackEx);
        }
    }

    private static void restoreAutoCommitAndCloseQuietly(Connection conn, boolean previousAutoCommit) {
        try {
            if (!conn.isClosed() && conn.getAutoCommit() != previousAutoCommit) {
                conn.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException ignored) {
            // Best-effort cleanup before closing connection
        } finally {
            closeQuietly(conn);
        }
    }

    private static void closeQuietly(Connection conn) {
        try {
            if (!conn.isClosed()) {
                conn.close();
            }
        } catch (SQLException ignored) {
            // Best-effort connection close
        }
    }
}
