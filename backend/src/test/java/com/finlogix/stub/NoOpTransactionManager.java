package com.finlogix.stub;

import com.finlogix.config.TransactionManager;

import java.sql.Connection;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * In-memory no-op {@link TransactionManager} for pure-Java service unit tests.
 * Executes transactional blocks directly without opening a JDBC connection.
 */
public class NoOpTransactionManager extends TransactionManager {

    @Override
    public <T> T executeInTransaction(Supplier<T> action) {
        Objects.requireNonNull(action, "action must not be null");
        return action.get();
    }

    @Override
    public void executeInTransactionVoid(Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        action.run();
    }

    @Override
    public Connection getConnection() {
        throw new UnsupportedOperationException("NoOpTransactionManager does not provide JDBC connections.");
    }

    @Override
    public boolean isTransactionActive() {
        return false;
    }
}
