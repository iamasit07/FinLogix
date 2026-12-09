package com.finlogix.governance.service;

import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.security.ActorContext;
import com.finlogix.governance.dto.ApprovalDecisionRequest;
import com.finlogix.governance.dto.ApprovalRequestResponse;
import java.util.List;
import java.util.UUID;

/**
 * Approval queue and strict Maker != Checker governance service contract.
 */
public interface ApprovalService {

    List<ApprovalRequestResponse> getPendingApprovals();

    List<ApprovalRequestResponse> getApprovals(ApprovalStatus status, ApprovalEntityType entityType, UUID entityId);

    ApprovalRequestResponse processDecision(UUID approvalId, ApprovalDecisionRequest request, ActorContext actor);

    InternalApprovalResponse createApproval(InternalCreateApprovalRequest request);

    int cancelPendingByEntity(InternalCancelApprovalsRequest request);
}
