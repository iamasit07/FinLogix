package com.finlogix.stub;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.dao.ApprovalRequestDao;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link ApprovalRequestDao}.
 */
public class InMemoryApprovalRequestDao implements ApprovalRequestDao {

    private final Map<UUID, ApprovalRequest> store = new LinkedHashMap<>();

    public void clear() {
        store.clear();
    }

    @Override
    public ApprovalRequest create(ApprovalRequest request) {
        if (request.getReviewedBy() != null && request.getReviewedBy().equals(request.getRequestedBy())) {
            throw new BusinessRuleException("Maker != Checker violated: requested_by == reviewed_by.");
        }
        UUID id = request.getApprovalId() != null ? request.getApprovalId() : UUID.randomUUID();
        OffsetDateTime createdAt = request.getCreatedAt() != null ? request.getCreatedAt() : OffsetDateTime.now();
        ApprovalRequest stored = new ApprovalRequest(
                id,
                request.getEntityType(),
                request.getEntityId(),
                request.getDisplayRef(),
                request.getTriggerReason(),
                request.getThresholdText(),
                request.getAmountValue(),
                request.getRequestedBy(),
                request.getReviewedBy(),
                request.getStatus() != null ? request.getStatus() : ApprovalStatus.PENDING,
                request.getRemarks(),
                createdAt,
                request.getReviewedAt()
        );
        store.put(id, stored);
        return copy(stored);
    }

    @Override
    public Optional<ApprovalRequest> findById(UUID approvalId) {
        ApprovalRequest req = store.get(approvalId);
        return req == null ? Optional.empty() : Optional.of(copy(req));
    }

    @Override
    public Optional<ApprovalRequest> findByIdForUpdate(UUID approvalId) {
        return findById(approvalId);
    }

    @Override
    public List<ApprovalRequest> findByStatus(ApprovalStatus status) {
        return store.values().stream()
                .filter(a -> a.getStatus() == status)
                .sorted(Comparator.comparing(ApprovalRequest::getCreatedAt))
                .map(InMemoryApprovalRequestDao::copy)
                .toList();
    }

    @Override
    public List<ApprovalRequest> findByEntity(ApprovalEntityType entityType, UUID entityId) {
        return store.values().stream()
                .filter(a -> a.getEntityType() == entityType && a.getEntityId().equals(entityId))
                .sorted(Comparator.comparing(ApprovalRequest::getCreatedAt))
                .map(InMemoryApprovalRequestDao::copy)
                .toList();
    }

    @Override
    public List<ApprovalRequest> findFiltered(ApprovalStatus status, ApprovalEntityType entityType, UUID entityId) {
        return store.values().stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> entityType == null || a.getEntityType() == entityType)
                .filter(a -> entityId == null || a.getEntityId().equals(entityId))
                .sorted(Comparator.comparing(ApprovalRequest::getCreatedAt))
                .map(InMemoryApprovalRequestDao::copy)
                .toList();
    }

    @Override
    public ApprovalRequest updateDecision(UUID approvalId,
                                          ApprovalStatus status,
                                          UUID reviewedBy,
                                          String remarks,
                                          OffsetDateTime reviewedAt) {
        ApprovalRequest existing = store.get(approvalId);
        if (existing == null) {
            throw new ResourceNotFoundException("ApprovalRequest not found: " + approvalId);
        }
        if (reviewedBy != null && reviewedBy.equals(existing.getRequestedBy())) {
            throw new BusinessRuleException("Maker != Checker violated: requested_by == reviewed_by.");
        }
        ApprovalRequest updated = new ApprovalRequest(
                existing.getApprovalId(),
                existing.getEntityType(),
                existing.getEntityId(),
                existing.getDisplayRef(),
                existing.getTriggerReason(),
                existing.getThresholdText(),
                existing.getAmountValue(),
                existing.getRequestedBy(),
                reviewedBy,
                status,
                remarks,
                existing.getCreatedAt(),
                reviewedAt != null ? reviewedAt : OffsetDateTime.now()
        );
        store.put(approvalId, updated);
        return copy(updated);
    }

    @Override
    public int rejectPendingForEntity(ApprovalEntityType entityType, UUID entityId, String remarks) {
        int updatedCount = 0;
        for (Map.Entry<UUID, ApprovalRequest> entry : store.entrySet()) {
            ApprovalRequest req = entry.getValue();
            if (req.getEntityType() == entityType
                    && req.getEntityId().equals(entityId)
                    && req.getStatus() == ApprovalStatus.PENDING) {
                req.setStatus(ApprovalStatus.REJECTED);
                req.setRemarks(remarks);
                req.setReviewedAt(OffsetDateTime.now());
                updatedCount++;
            }
        }
        return updatedCount;
    }

    private static ApprovalRequest copy(ApprovalRequest a) {
        return new ApprovalRequest(
                a.getApprovalId(),
                a.getEntityType(),
                a.getEntityId(),
                a.getDisplayRef(),
                a.getTriggerReason(),
                a.getThresholdText(),
                a.getAmountValue(),
                a.getRequestedBy(),
                a.getReviewedBy(),
                a.getStatus(),
                a.getRemarks(),
                a.getCreatedAt(),
                a.getReviewedAt()
        );
    }
}
