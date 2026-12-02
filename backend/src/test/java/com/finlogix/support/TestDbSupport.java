package com.finlogix.support;

import com.finlogix.config.DatabaseConfig;
import com.finlogix.config.TransactionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/**
 * Base support class for PostgreSQL DAO and integration tests. Opens a
 * transaction on {@code db-test.properties} before each test and
 * unconditionally rolls it back after each test so {@code finlogix_test} stays
 * clean.
 */
public abstract class TestDbSupport {

    private static final String TEST_DB_PROPERTIES = "db-test.properties";

    private final DatabaseConfig databaseConfig;
    private final TransactionManager transactionManager;

    protected TestDbSupport() {
        this.databaseConfig = new DatabaseConfig(TEST_DB_PROPERTIES);
        this.transactionManager = new TransactionManager(this.databaseConfig);
    }

    @BeforeEach
    void beginRolledBackTransaction() {
        transactionManager.beginManagedTransaction();
    }

    @AfterEach
    void rollbackTestTransaction() {
        transactionManager.rollbackManagedTransaction();
    }

    protected DatabaseConfig databaseConfig() {
        return databaseConfig;
    }

    protected TransactionManager transactionManager() {
        return transactionManager;
    }
}
