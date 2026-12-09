package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.ApprovalEntityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Internal cascade-cancel request sent to {@code governance-service} via
 * {@code POST /internal/v1/approvals/cancel-by-entity}.
 */
public record InternalCancelApprovalsRequest(
        @NotNull ApprovalEntityType entityType,
        @NotNull UUID entityId,
        @NotBlank String cancelReason) {
}
