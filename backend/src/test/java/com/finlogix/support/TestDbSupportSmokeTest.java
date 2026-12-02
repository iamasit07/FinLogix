package com.finlogix.support;

import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestDbSupportSmokeTest extends TestDbSupport {

    private static final class SmokeDao extends BaseDao {
        SmokeDao(TransactionManager txManager) {
            super(txManager);
        }

        int selectOne() {
            return withConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement("SELECT 1");
                     ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            });
        }

        boolean tableExists(String tableName) {
            return withConnection(conn -> {
                String sql = "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name = ?";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, tableName);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        return rs.getInt(1) == 1;
                    }
                }
            });
        }
    }

    @Test
    @DisplayName("Connects to PostgreSQL finlogix_test inside rolled-back re-entrant transaction")
    void connectsAndVerifiesCoreSchemaInsideTransaction() throws Exception {
        assertTrue(transactionManager().isTransactionActive());
        Connection outerConnection = transactionManager().getConnection();
        SmokeDao smokeDao = new SmokeDao(transactionManager());

        assertEquals(1, smokeDao.selectOne());

        transactionManager().executeInTransactionVoid(() -> {
            try {
                assertSame(outerConnection, transactionManager().getConnection());
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            assertTrue(smokeDao.tableExists("shop_policies"), "Expected shop_policies table in finlogix_test");
            assertTrue(smokeDao.tableExists("roles"), "Expected roles table in finlogix_test");
            assertTrue(smokeDao.tableExists("products"), "Expected products table in finlogix_test");
        });
    }
}
