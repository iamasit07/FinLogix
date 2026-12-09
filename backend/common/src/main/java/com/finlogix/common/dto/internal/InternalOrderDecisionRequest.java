package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.ApprovalStatus;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Approval decision callback sent from {@code governance-service} to
 * {@code procurement-service} or {@code sales-service}.
 */
public record InternalOrderDecisionRequest(
        @NotNull ApprovalStatus decision,
        @NotNull UUID reviewerUserId,
        String remarks) {
}
