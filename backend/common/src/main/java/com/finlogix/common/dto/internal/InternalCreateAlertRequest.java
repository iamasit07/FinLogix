package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.AlertType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Internal alert creation request sent to {@code governance-service} via
 * {@code POST /internal/v1/alerts}.
 */
public record InternalCreateAlertRequest(
        @NotNull AlertType alertType,
        UUID productId,
        UUID vendorId,
        UUID referenceId,
        @NotBlank String title,
        @NotBlank String message,
        BigDecimal oldValue,
        BigDecimal newValue,
        boolean deduplicateOpenByProduct) {
}
