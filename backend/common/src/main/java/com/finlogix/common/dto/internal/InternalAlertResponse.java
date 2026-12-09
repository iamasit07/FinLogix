package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Internal alert payload returned by {@code governance-service}.
 */
public record InternalAlertResponse(
        UUID alertId,
        AlertType alertType,
        UUID productId,
        UUID vendorId,
        UUID referenceId,
        String title,
        String message,
        BigDecimal oldValue,
        BigDecimal newValue,
        AlertStatus status,
        UUID resolvedBy,
        OffsetDateTime createdAt) {
}
