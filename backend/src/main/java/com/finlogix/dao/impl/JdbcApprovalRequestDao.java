package com.finlogix.dao.impl;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.ApprovalRequestDao;
import com.finlogix.dao.BaseDao;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link ApprovalRequestDao}.
 */
public class JdbcApprovalRequestDao extends BaseDao implements ApprovalRequestDao {

    private static final String APPROVAL_COLUMNS = """
            approval_id, entity_type, entity_id, display_ref, trigger_reason, threshold_text,
            amount_value, requested_by, reviewed_by, status, remarks, created_at, reviewed_at
            """;

    public JdbcApprovalRequestDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public ApprovalRequest create(ApprovalRequest request) {
        String sql = """
                INSERT INTO approval_requests (
                    approval_id, entity_type, entity_id, display_ref, trigger_reason, threshold_text,
                    amount_value, requested_by, reviewed_by, status, remarks
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?
                )
                RETURNING\s""" + APPROVAL_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, request.getApprovalId());
                ps.setString(2, request.getEntityType().name());
                setUuid(ps, 3, request.getEntityId());
                ps.setString(4, request.getDisplayRef());
                ps.setString(5, request.getTriggerReason().name());
                ps.setString(6, request.getThresholdText());
                setBigDecimal(ps, 7, request.getAmountValue());
                setUuid(ps, 8, request.getRequestedBy());
                setUuid(ps, 9, request.getReviewedBy());
                ps.setString(10, request.getStatus().name());
                ps.setString(11, request.getRemarks());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public Optional<ApprovalRequest> findById(UUID approvalId) {
        String sql = "SELECT " + APPROVAL_COLUMNS + " FROM approval_requests WHERE approval_id = ?";
        return findSingle(sql, approvalId);
    }

    @Override
    public Optional<ApprovalRequest> findByIdForUpdate(UUID approvalId) {
        String sql = "SELECT " + APPROVAL_COLUMNS + " FROM approval_requests WHERE approval_id = ? FOR UPDATE";
        return findSingle(sql, approvalId);
    }

    @Override
    public List<ApprovalRequest> findByStatus(ApprovalStatus status) {
        String sql = "SELECT " + APPROVAL_COLUMNS + " FROM approval_requests WHERE status = ? ORDER BY created_at ASC";
        return withConnection(conn -> {
            List<ApprovalRequest> results = new ArrayList<>();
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
    public List<ApprovalRequest> findByEntity(ApprovalEntityType entityType, UUID entityId) {
        String sql = "SELECT " + APPROVAL_COLUMNS + """
                 FROM approval_requests
                WHERE entity_type = ? AND entity_id = ?
                ORDER BY created_at ASC
                """;
        return withConnection(conn -> {
            List<ApprovalRequest> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, entityType.name());
                setUuid(ps, 2, entityId);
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
    public List<ApprovalRequest> findFiltered(ApprovalStatus status, ApprovalEntityType entityType, UUID entityId) {
        StringBuilder sql = new StringBuilder("SELECT ").append(APPROVAL_COLUMNS)
                .append(" FROM approval_requests WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status.name());
        }
        if (entityType != null) {
            sql.append(" AND entity_type = ?");
            params.add(entityType.name());
        }
        if (entityId != null) {
            sql.append(" AND entity_id = ?");
            params.add(entityId);
        }
        sql.append(" ORDER BY created_at ASC");

        return withConnection(conn -> {
            List<ApprovalRequest> results = new ArrayList<>();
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
    public ApprovalRequest updateDecision(UUID approvalId,
                                          ApprovalStatus status,
                                          UUID reviewedBy,
                                          String remarks,
                                          OffsetDateTime reviewedAt) {
        String sql = """
                UPDATE approval_requests
                SET status = ?,
                    reviewed_by = ?,
                    remarks = ?,
                    reviewed_at = COALESCE(?, CURRENT_TIMESTAMP)
                WHERE approval_id = ?
                RETURNING\s""" + APPROVAL_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                setUuid(ps, 2, reviewedBy);
                ps.setString(3, remarks);
                setOffsetDateTime(ps, 4, reviewedAt);
                setUuid(ps, 5, approvalId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("ApprovalRequest not found: " + approvalId);
                    }
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public int rejectPendingForEntity(ApprovalEntityType entityType, UUID entityId, String remarks) {
        String sql = """
                UPDATE approval_requests
                SET status = 'REJECTED',
                    remarks = ?,
                    reviewed_at = CURRENT_TIMESTAMP
                WHERE entity_type = ? AND entity_id = ? AND status = 'PENDING'
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, remarks);
                ps.setString(2, entityType.name());
                setUuid(ps, 3, entityId);
                return ps.executeUpdate();
            }
        });
    }

    private Optional<ApprovalRequest> findSingle(String sql, UUID approvalId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, approvalId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    private ApprovalRequest mapRow(ResultSet rs) throws SQLException {
        return new ApprovalRequest(
                getUuid(rs, "approval_id"),
                getEnum(rs, "entity_type", ApprovalEntityType.class),
                getUuid(rs, "entity_id"),
                rs.getString("display_ref"),
                getEnum(rs, "trigger_reason", ApprovalTriggerReason.class),
                rs.getString("threshold_text"),
                getBigDecimal(rs, "amount_value"),
                getUuid(rs, "requested_by"),
                getUuid(rs, "reviewed_by"),
                getEnum(rs, "status", ApprovalStatus.class),
                rs.getString("remarks"),
                getOffsetDateTime(rs, "created_at"),
                getOffsetDateTime(rs, "reviewed_at")
        );
    }
}
