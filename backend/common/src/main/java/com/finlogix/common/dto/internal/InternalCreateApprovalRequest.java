package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalTriggerReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Internal request sent to {@code governance-service} via
 * {@code POST /internal/v1/approvals}.
 */
public record InternalCreateApprovalRequest(
        @NotNull ApprovalEntityType entityType,
        @NotNull UUID entityId,
        @NotBlank String displayRef,
        @NotNull ApprovalTriggerReason triggerReason,
        String thresholdText,
        @NotNull BigDecimal amountValue,
        @NotNull UUID requestedBy) {
}
