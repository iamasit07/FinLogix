package com.finlogix.dao;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code approval_requests}.
 */
public interface ApprovalRequestDao {

    ApprovalRequest create(ApprovalRequest request);

    Optional<ApprovalRequest> findById(UUID approvalId);

    Optional<ApprovalRequest> findByIdForUpdate(UUID approvalId);

    List<ApprovalRequest> findByStatus(ApprovalStatus status);

    List<ApprovalRequest> findByEntity(ApprovalEntityType entityType, UUID entityId);

    List<ApprovalRequest> findFiltered(ApprovalStatus status, ApprovalEntityType entityType, UUID entityId);

    ApprovalRequest updateDecision(UUID approvalId,
                                   ApprovalStatus status,
                                   UUID reviewedBy,
                                   String remarks,
                                   OffsetDateTime reviewedAt);

    int rejectPendingForEntity(ApprovalEntityType entityType, UUID entityId, String remarks);
}
