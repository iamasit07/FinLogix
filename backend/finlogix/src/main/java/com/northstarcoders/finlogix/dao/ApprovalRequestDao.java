package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.ApprovalRequest;
import com.northstarcoders.finlogix.model.enums.ApprovalEntityType;
import com.northstarcoders.finlogix.model.enums.ApprovalStatus;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface ApprovalRequestDao {
    ApprovalRequest create(Connection conn, ApprovalRequest request);
    Optional<ApprovalRequest> findById(long approvalId);
    List<ApprovalRequest> findPending();
    List<ApprovalRequest> findByEntity(ApprovalEntityType type, long entityId);
    void review(Connection conn, long approvalId, long reviewedByUserId, ApprovalStatus decision, String remarks);
}
