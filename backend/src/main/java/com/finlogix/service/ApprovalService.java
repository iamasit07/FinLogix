package com.finlogix.service;

import com.finlogix.dto.ApprovalDecisionRequest;
import com.finlogix.dto.ApprovalRequestResponse;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import java.util.List;
import java.util.UUID;

/**
 * Service contract for unified Purchase Order and Sales Order approval queue
 * governance.
 */
public interface ApprovalService {

    List<ApprovalRequestResponse> getPendingApprovals();

    List<ApprovalRequestResponse> getApprovals(ApprovalStatus status, ApprovalEntityType entityType, UUID entityId);

    ApprovalRequestResponse processDecision(UUID approvalId, ApprovalDecisionRequest request, UUID reviewerUserId);
}
