package com.finlogix.config;

import com.finlogix.stub.NoOpTransactionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionManagerTest {

    @Test
    @DisplayName("Outer transaction commits once and closes connection while nested call reuses active connection")
    void reentrantCallsReuseOuterConnectionAndCommitOnce() {
        RecordingConnectionState state = new RecordingConnectionState();
        DatabaseConfig stubConfig = new StubDatabaseConfig(state);
        TransactionManager txManager = new TransactionManager(stubConfig);

        assertFalse(txManager.isTransactionActive());

        String result = txManager.executeInTransaction(() -> {
            assertTrue(txManager.isTransactionActive());
            Connection outerConn = safeGetConnection(txManager);

            String inner = txManager.executeInTransaction(() -> {
                assertTrue(txManager.isTransactionActive());
                assertSame(outerConn, safeGetConnection(txManager));
                assertEquals(0, state.commitCount.get());
                return "nested-ok";
            });

            // Inner block must not commit or close the shared connection
            assertEquals(0, state.commitCount.get());
            assertFalse(state.closed.get());
            return inner;
        });

        assertEquals("nested-ok", result);
        assertFalse(txManager.isTransactionActive());
        assertEquals(1, state.openCount.get());
        assertEquals(1, state.commitCount.get());
        assertEquals(0, state.rollbackCount.get());
        assertTrue(state.closed.get());
    }

    @Test
    @DisplayName("RuntimeException inside nested block rolls back outermost transaction")
    void exceptionInNestedBlockTriggersOuterRollback() {
        RecordingConnectionState state = new RecordingConnectionState();
        DatabaseConfig stubConfig = new StubDatabaseConfig(state);
        TransactionManager txManager = new TransactionManager(stubConfig);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () ->
                txManager.executeInTransactionVoid(() -> {
                    txManager.executeInTransactionVoid(() -> {
                        throw new IllegalStateException("boom");
                    });
                })
        );

        assertEquals("boom", thrown.getMessage());
        assertFalse(txManager.isTransactionActive());
        assertEquals(0, state.commitCount.get());
        assertEquals(1, state.rollbackCount.get());
        assertTrue(state.closed.get());
    }

    @Test
    @DisplayName("Managed transaction holds connection until explicit rollbackManagedTransaction")
    void managedTransactionSupportsReentrantBlocksAndRollsBack() {
        RecordingConnectionState state = new RecordingConnectionState();
        DatabaseConfig stubConfig = new StubDatabaseConfig(state);
        TransactionManager txManager = new TransactionManager(stubConfig);

        txManager.beginManagedTransaction();
        assertTrue(txManager.isTransactionActive());

        txManager.executeInTransactionVoid(() -> assertTrue(txManager.isTransactionActive()));
        assertEquals(0, state.commitCount.get());
        assertEquals(0, state.rollbackCount.get());

        txManager.rollbackManagedTransaction();
        assertFalse(txManager.isTransactionActive());
        assertEquals(0, state.commitCount.get());
        assertEquals(1, state.rollbackCount.get());
        assertTrue(state.closed.get());
    }

    @Test
    @DisplayName("NoOpTransactionManager runs actions directly without JDBC connections")
    void noOpTransactionManagerExecutesDirectly() {
        NoOpTransactionManager noOp = new NoOpTransactionManager();
        assertFalse(noOp.isTransactionActive());
        assertEquals("done", noOp.executeInTransaction(() -> "done"));
        assertThrows(UnsupportedOperationException.class, noOp::getConnection);
    }

    private static Connection safeGetConnection(TransactionManager txManager) {
        try {
            return txManager.getConnection();
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
    }

    private static final class RecordingConnectionState {
        final AtomicInteger openCount = new AtomicInteger();
        final AtomicInteger commitCount = new AtomicInteger();
        final AtomicInteger rollbackCount = new AtomicInteger();
        final AtomicBoolean autoCommit = new AtomicBoolean(true);
        final AtomicBoolean closed = new AtomicBoolean(false);
    }

    private static final class StubDatabaseConfig extends DatabaseConfig {
        private final RecordingConnectionState state;

        StubDatabaseConfig(RecordingConnectionState state) {
            super("jdbc:postgresql://localhost:5432/unused", "user", "pass");
            this.state = state;
        }

        @Override
        public Connection openConnection() {
            state.openCount.incrementAndGet();
            state.closed.set(false);
            state.autoCommit.set(true);
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getAutoCommit" -> state.autoCommit.get();
                        case "setAutoCommit" -> {
                            state.autoCommit.set((Boolean) args[0]);
                            yield null;
                        }
                        case "commit" -> {
                            state.commitCount.incrementAndGet();
                            yield null;
                        }
                        case "rollback" -> {
                            state.rollbackCount.incrementAndGet();
                            yield null;
                        }
                        case "isClosed" -> state.closed.get();
                        case "close" -> {
                            state.closed.set(true);
                            yield null;
                        }
                        default -> null;
                    }
            );
        }
    }
}
