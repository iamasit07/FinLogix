package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.ApprovalEntityType;
import java.util.UUID;

/**
 * Response returned by {@code procurement-service} or {@code sales-service}
 * after cascading an approval decision.
 */
public record InternalOrderDecisionResponse(
        ApprovalEntityType entityType,
        UUID entityId,
        String displayRef,
        String resultingStatus,
        UUID approvedBy) {
}
