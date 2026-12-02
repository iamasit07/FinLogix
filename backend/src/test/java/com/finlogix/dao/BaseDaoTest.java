package com.finlogix.dao;

import com.finlogix.config.TransactionManager;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DataAccessException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.stub.NoOpTransactionManager;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class BaseDaoTest {

    private static final class TestableDao extends BaseDao {
        TestableDao(TransactionManager txManager) {
            super(txManager);
        }

        RuntimeException map(SQLException ex) {
            return translateSqlException(ex);
        }
    }

    @Test
    void translatesPostgresSqlStatesToDomainExceptions() {
        TestableDao dao = new TestableDao(new NoOpTransactionManager());

        assertInstanceOf(DuplicateResourceException.class, dao.map(new SQLException("unique", "23505")));
        assertInstanceOf(ValidationException.class, dao.map(new SQLException("fk", "23503")));
        assertInstanceOf(BusinessRuleException.class, dao.map(new SQLException("check", "23514")));
        assertInstanceOf(DataAccessException.class, dao.map(new SQLException("other", "08001")));
    }
}
