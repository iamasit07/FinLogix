package com.finlogix.governance.service.impl;

import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import com.finlogix.governance.client.ProcurementClient;
import com.finlogix.governance.client.SalesClient;
import com.finlogix.governance.dto.ApprovalDecisionRequest;
import com.finlogix.governance.dto.ApprovalRequestResponse;
import com.finlogix.governance.entity.ApprovalRequestEntity;
import com.finlogix.governance.repository.ApprovalRequestRepository;
import com.finlogix.governance.service.ApprovalService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Approval queue service enforcing strict Maker != Checker governance across
 * Purchase Orders and Sales Orders.
 */
@Service
public class ApprovalServiceImpl implements ApprovalService {

    private final ApprovalRequestRepository approvalRequestRepository;
    private final ProcurementClient procurementClient;
    private final SalesClient salesClient;

    public ApprovalServiceImpl(ApprovalRequestRepository approvalRequestRepository,
            ProcurementClient procurementClient, SalesClient salesClient) {
        this.approvalRequestRepository = Objects.requireNonNull(approvalRequestRepository,
                "approvalRequestRepository must not be null");
        this.procurementClient = Objects.requireNonNull(procurementClient, "procurementClient must not be null");
        this.salesClient = Objects.requireNonNull(salesClient, "salesClient must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApprovalRequestResponse> getPendingApprovals() {
        return approvalRequestRepository.findByStatusOrderByCreatedAtAsc(ApprovalStatus.PENDING).stream()
                .map(ApprovalRequestResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApprovalRequestResponse> getApprovals(ApprovalStatus status, ApprovalEntityType entityType,
            UUID entityId) {
        Specification<ApprovalRequestEntity> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (entityType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityType"), entityType));
        }
        if (entityId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityId"), entityId));
        }
        return approvalRequestRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "createdAt")).stream()
                .map(ApprovalRequestResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public ApprovalRequestResponse processDecision(UUID approvalId, ApprovalDecisionRequest request,
            ActorContext actor) {
        ValidationUtils.requireNonNull(approvalId, "approvalId");
        ValidationUtils.requireNonNull(request, "approvalDecisionRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

        ApprovalStatus decision = ValidationUtils.requireNonNull(request.decision(), "decision");
        if (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED) {
            throw new ValidationException("Approval decision must be APPROVED or REJECTED.");
        }
        String remarks = normalizeOptionalText(request.remarks());
        UUID reviewerUserId = actor.getActorId();

        ApprovalRequestEntity approval = approvalRequestRepository.findByIdForUpdate(approvalId)
                .orElseThrow(() -> new ResourceNotFoundException("ApprovalRequest not found: " + approvalId));

        if (approval.getStatus() != ApprovalStatus.PENDING) {
            throw new InvalidStateTransitionException(
                    "ApprovalRequest " + approvalId + " is already in status " + approval.getStatus());
        }
        if (approval.getRequestedBy().equals(reviewerUserId)) {
            throw new SelfApprovalForbiddenException(
                    "Maker != Checker violation: requester cannot approve or reject their own request.");
        }

        InternalOrderDecisionRequest callback = new InternalOrderDecisionRequest(decision, reviewerUserId, remarks);
        if (approval.getEntityType() == ApprovalEntityType.PURCHASE_ORDER) {
            procurementClient.applyDecision(approval.getEntityId(), callback);
        } else if (approval.getEntityType() == ApprovalEntityType.SALES_ORDER) {
            salesClient.applyDecision(approval.getEntityId(), callback);
        }

        approval.setStatus(decision);
        approval.setReviewedBy(reviewerUserId);
        approval.setRemarks(remarks);
        approval.setReviewedAt(OffsetDateTime.now());

        return ApprovalRequestResponse.from(approvalRequestRepository.saveAndFlush(approval));
    }

    @Override
    @Transactional
    public InternalApprovalResponse createApproval(InternalCreateApprovalRequest request) {
        ValidationUtils.requireNonNull(request, "createApprovalRequest");
        ApprovalEntityType entityType = ValidationUtils.requireNonNull(request.entityType(), "entityType");
        UUID entityId = ValidationUtils.requireNonNull(request.entityId(), "entityId");
        String displayRef = ValidationUtils.requireNonBlank(request.displayRef(), "displayRef");
        var triggerReason = ValidationUtils.requireNonNull(request.triggerReason(), "triggerReason");
        BigDecimal amountValue = MoneyUtils.scale(ValidationUtils.requireNonNegative(request.amountValue(), "amountValue"));
        UUID requestedBy = ValidationUtils.requireNonNull(request.requestedBy(), "requestedBy");

        ApprovalRequestEntity entity = new ApprovalRequestEntity();
        entity.setEntityType(entityType);
        entity.setEntityId(entityId);
        entity.setDisplayRef(displayRef);
        entity.setTriggerReason(triggerReason);
        entity.setThresholdText(normalizeOptionalText(request.thresholdText()));
        entity.setAmountValue(amountValue);
        entity.setRequestedBy(requestedBy);
        entity.setStatus(ApprovalStatus.PENDING);

        ApprovalRequestEntity saved = approvalRequestRepository.saveAndFlush(entity);
        return toInternalResponse(saved);
    }

    @Override
    @Transactional
    public int cancelPendingByEntity(InternalCancelApprovalsRequest request) {
        ValidationUtils.requireNonNull(request, "cancelApprovalsRequest");
        ApprovalEntityType entityType = ValidationUtils.requireNonNull(request.entityType(), "entityType");
        UUID entityId = ValidationUtils.requireNonNull(request.entityId(), "entityId");
        String cancelReason = ValidationUtils.requireNonBlank(request.cancelReason(), "cancelReason");

        List<ApprovalRequestEntity> pending = approvalRequestRepository
                .findByEntityTypeAndEntityIdAndStatus(entityType, entityId, ApprovalStatus.PENDING);
        if (pending.isEmpty()) {
            return 0;
        }

        OffsetDateTime now = OffsetDateTime.now();
        for (ApprovalRequestEntity approval : pending) {
            approval.setStatus(ApprovalStatus.REJECTED);
            approval.setRemarks(cancelReason);
            approval.setReviewedAt(now);
        }
        approvalRequestRepository.saveAllAndFlush(pending);
        return pending.size();
    }

    private static InternalApprovalResponse toInternalResponse(ApprovalRequestEntity entity) {
        return new InternalApprovalResponse(
                entity.getApprovalId(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getDisplayRef(),
                entity.getTriggerReason(),
                entity.getThresholdText(),
                entity.getAmountValue(),
                entity.getRequestedBy(),
                entity.getReviewedBy(),
                entity.getStatus(),
                entity.getRemarks(),
                entity.getCreatedAt(),
                entity.getReviewedAt());
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
