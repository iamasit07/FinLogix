package com.finlogix.dao;

import com.finlogix.config.TransactionManager;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DataAccessException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.FinLogixException;
import com.finlogix.exceptions.ValidationException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Shared abstract JDBC helper superclass extended by every {@code Jdbc*Dao}.
 * Handles transaction-aware connection borrowing, PostgreSQL SQLState
 * translation,
 * and null-safe JDBC parameter/column mapping.
 */
public abstract class BaseDao {

    @FunctionalInterface
    protected interface SqlFunction<T, R> {
        R apply(T t) throws SQLException;
    }

    @FunctionalInterface
    protected interface SqlConsumer<T> {
        void accept(T t) throws SQLException;
    }

    protected final TransactionManager transactionManager;

    protected BaseDao(TransactionManager transactionManager) {
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    protected <T> T withConnection(SqlFunction<Connection, T> callback) {
        boolean txActive = transactionManager.isTransactionActive();
        Connection conn = null;
        try {
            conn = transactionManager.getConnection();
            return callback.apply(conn);
        } catch (SQLException e) {
            throw translateSqlException(e);
        } finally {
            if (!txActive && conn != null) {
                try {
                    conn.close();
                } catch (SQLException ignored) {
                    // Best-effort close for non-transactional connection
                }
            }
        }
    }

    protected void withConnectionVoid(SqlConsumer<Connection> callback) {
        withConnection(conn -> {
            callback.accept(conn);
            return null;
        });
    }

    protected FinLogixException translateSqlException(SQLException e) {
        String state = e.getSQLState();
        if ("23505".equals(state)) {
            return new DuplicateResourceException("Duplicate resource violates unique constraint: " + e.getMessage(),
                    e);
        }
        if ("23503".equals(state)) {
            return new ValidationException("Referenced resource does not exist: " + e.getMessage(), e);
        }
        if ("23514".equals(state)) {
            return new BusinessRuleException("Domain check constraint violated: " + e.getMessage(), e);
        }
        return new DataAccessException("Database access error [" + state + "]: " + e.getMessage(), e);
    }

    protected void setUuid(PreparedStatement ps, int index, UUID value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.OTHER);
        } else {
            ps.setObject(index, value);
        }
    }

    protected UUID getUuid(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, UUID.class);
    }

    protected void setBigDecimal(PreparedStatement ps, int index, BigDecimal value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.NUMERIC);
        } else {
            ps.setBigDecimal(index, value);
        }
    }

    protected BigDecimal getBigDecimal(ResultSet rs, String column) throws SQLException {
        return rs.getBigDecimal(column);
    }

    protected void setOffsetDateTime(PreparedStatement ps, int index, OffsetDateTime value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIMESTAMP_WITH_TIMEZONE);
        } else {
            ps.setObject(index, value);
        }
    }

    protected OffsetDateTime getOffsetDateTime(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class);
    }

    protected void setLocalDate(PreparedStatement ps, int index, LocalDate value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.DATE);
        } else {
            ps.setObject(index, value);
        }
    }

    protected LocalDate getLocalDate(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDate.class);
    }

    protected void setInteger(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    protected Integer getInteger(ResultSet rs, String column) throws SQLException {
        int val = rs.getInt(column);
        return rs.wasNull() ? null : val;
    }

    protected <E extends Enum<E>> E getEnum(ResultSet rs, String column, Class<E> enumType) throws SQLException {
        String raw = rs.getString(column);
        return raw == null ? null : Enum.valueOf(enumType, raw);
    }
}
