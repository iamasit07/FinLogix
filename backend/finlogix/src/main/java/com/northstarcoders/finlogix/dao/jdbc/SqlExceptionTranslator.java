package com.northstarcoders.finlogix.dao.jdbc;

import com.northstarcoders.finlogix.dao.DataAccessException;

import java.sql.SQLException;

public final class SqlExceptionTranslator {
    private SqlExceptionTranslator() {}

    static DataAccessException translate(String action, SQLException e) {
        String state = e.getSQLState();
        if ("23505".equals(state)) {
            return new DataAccessException(action + ": duplicate unique value", e, state);
        }
        if ("23503".equals(state)) {
            return new DataAccessException(action + ": foreign key violation", e, state);
        }
        if ("23514".equals(state)) {
            return new DataAccessException(action + ": check constraint violation", e, state);
        }
        return new DataAccessException(action + ": SQL error", e, state);
    }
}
