package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Internal approval queue entry returned by {@code governance-service}.
 */
public record InternalApprovalResponse(
        UUID approvalId,
        ApprovalEntityType entityType,
        UUID entityId,
        String displayRef,
        ApprovalTriggerReason triggerReason,
        String thresholdText,
        BigDecimal amountValue,
        UUID requestedBy,
        UUID reviewedBy,
        ApprovalStatus status,
        String remarks,
        OffsetDateTime createdAt,
        OffsetDateTime reviewedAt) {
}
