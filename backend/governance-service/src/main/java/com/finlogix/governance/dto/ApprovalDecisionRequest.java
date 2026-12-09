package com.finlogix.governance.dto;

import com.finlogix.common.enums.ApprovalStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for approving or rejecting an approval queue item.
 */
public record ApprovalDecisionRequest(
        @NotNull ApprovalStatus decision,
        String remarks) {
}
