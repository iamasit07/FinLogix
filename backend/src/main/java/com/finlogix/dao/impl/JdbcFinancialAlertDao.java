package com.finlogix.dao.impl;

import com.finlogix.beans.FinancialAlert;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.FinancialAlertDao;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link FinancialAlertDao}.
 */
public class JdbcFinancialAlertDao extends BaseDao implements FinancialAlertDao {

    private static final String ALERT_COLUMNS = """
            alert_id, alert_type, product_id, vendor_id, reference_id,
            title, message, old_value, new_value, status, resolved_by, created_at
            """;

    public JdbcFinancialAlertDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public FinancialAlert create(FinancialAlert alert) {
        String sql = """
                INSERT INTO financial_alerts (
                    alert_id, alert_type, product_id, vendor_id, reference_id,
                    title, message, old_value, new_value, status, resolved_by
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?
                )
                RETURNING\s""" + ALERT_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, alert.getAlertId());
                ps.setString(2, alert.getAlertType().name());
                setUuid(ps, 3, alert.getProductId());
                setUuid(ps, 4, alert.getVendorId());
                setUuid(ps, 5, alert.getReferenceId());
                ps.setString(6, alert.getTitle());
                ps.setString(7, alert.getMessage());
                setBigDecimal(ps, 8, alert.getOldValue());
                setBigDecimal(ps, 9, alert.getNewValue());
                ps.setString(10, alert.getStatus().name());
                setUuid(ps, 11, alert.getResolvedBy());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public Optional<FinancialAlert> findById(UUID alertId) {
        String sql = "SELECT " + ALERT_COLUMNS + " FROM financial_alerts WHERE alert_id = ?";
        return findSingleByUuid(sql, alertId);
    }

    @Override
    public Optional<FinancialAlert> findByIdForUpdate(UUID alertId) {
        String sql = "SELECT " + ALERT_COLUMNS + " FROM financial_alerts WHERE alert_id = ? FOR UPDATE";
        return findSingleByUuid(sql, alertId);
    }

    private Optional<FinancialAlert> findSingleByUuid(String sql, UUID alertId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, alertId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<FinancialAlert> findByStatus(AlertStatus status) {
        String sql = "SELECT " + ALERT_COLUMNS + " FROM financial_alerts WHERE status = ? ORDER BY created_at DESC";
        return withConnection(conn -> {
            List<FinancialAlert> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        results.add(mapRow(rs));
                    }
                }
            }
            return results;
        });
    }

    @Override
    public List<FinancialAlert> findByReferenceId(UUID referenceId) {
        String sql = "SELECT " + ALERT_COLUMNS + " FROM financial_alerts WHERE reference_id = ? ORDER BY created_at ASC";
        return withConnection(conn -> {
            List<FinancialAlert> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, referenceId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        results.add(mapRow(rs));
                    }
                }
            }
            return results;
        });
    }

    @Override
    public List<FinancialAlert> findFiltered(AlertStatus status, AlertType alertType, UUID productId, UUID vendorId) {
        StringBuilder sql = new StringBuilder("SELECT ").append(ALERT_COLUMNS)
                .append(" FROM financial_alerts WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status.name());
        }
        if (alertType != null) {
            sql.append(" AND alert_type = ?");
            params.add(alertType.name());
        }
        if (productId != null) {
            sql.append(" AND product_id = ?");
            params.add(productId);
        }
        if (vendorId != null) {
            sql.append(" AND vendor_id = ?");
            params.add(vendorId);
        }
        sql.append(" ORDER BY created_at DESC");

        return withConnection(conn -> {
            List<FinancialAlert> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    Object param = params.get(i);
                    if (param instanceof UUID uuidParam) {
                        setUuid(ps, i + 1, uuidParam);
                    } else {
                        ps.setString(i + 1, (String) param);
                    }
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        results.add(mapRow(rs));
                    }
                }
            }
            return results;
        });
    }

    @Override
    public boolean existsOpenAlert(UUID productId, AlertType alertType) {
        String sql = """
                SELECT 1
                FROM financial_alerts
                WHERE product_id = ? AND alert_type = ? AND status = 'OPEN'
                LIMIT 1
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, productId);
                ps.setString(2, alertType.name());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public FinancialAlert updateStatus(UUID alertId, AlertStatus status, UUID resolvedBy) {
        String sql = """
                UPDATE financial_alerts
                SET status = ?,
                    resolved_by = ?
                WHERE alert_id = ?
                RETURNING\s""" + ALERT_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                setUuid(ps, 2, resolvedBy);
                setUuid(ps, 3, alertId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("FinancialAlert not found: " + alertId);
                    }
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public FinancialAlert updateResolution(UUID alertId, AlertStatus status, UUID resolvedBy, BigDecimal newValue) {
        String sql = """
                UPDATE financial_alerts
                SET status = ?,
                    resolved_by = ?,
                    new_value = ?
                WHERE alert_id = ?
                RETURNING\s""" + ALERT_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                setUuid(ps, 2, resolvedBy);
                setBigDecimal(ps, 3, newValue);
                setUuid(ps, 4, alertId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("FinancialAlert not found: " + alertId);
                    }
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public int resolveOpenAlertsForProduct(UUID productId, AlertType alertType, UUID resolvedBy) {
        String sql = """
                UPDATE financial_alerts
                SET status = 'RESOLVED',
                    resolved_by = ?
                WHERE product_id = ? AND alert_type = ? AND status = 'OPEN'
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, resolvedBy);
                setUuid(ps, 2, productId);
                ps.setString(3, alertType.name());
                return ps.executeUpdate();
            }
        });
    }

    private FinancialAlert mapRow(ResultSet rs) throws SQLException {
        return new FinancialAlert(
                getUuid(rs, "alert_id"),
                getEnum(rs, "alert_type", AlertType.class),
                getUuid(rs, "product_id"),
                getUuid(rs, "vendor_id"),
                getUuid(rs, "reference_id"),
                rs.getString("title"),
                rs.getString("message"),
                getBigDecimal(rs, "old_value"),
                getBigDecimal(rs, "new_value"),
                getEnum(rs, "status", AlertStatus.class),
                getUuid(rs, "resolved_by"),
                getOffsetDateTime(rs, "created_at")
        );
    }
}
