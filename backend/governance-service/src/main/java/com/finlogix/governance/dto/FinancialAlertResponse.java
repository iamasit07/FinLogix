package com.finlogix.governance.dto;

import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.governance.entity.FinancialAlertEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a financial or operational alert.
 */
public record FinancialAlertResponse(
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

    public static FinancialAlertResponse from(FinancialAlertEntity entity) {
        return new FinancialAlertResponse(
                entity.getAlertId(),
                entity.getAlertType(),
                entity.getProductId(),
                entity.getVendorId(),
                entity.getReferenceId(),
                entity.getTitle(),
                entity.getMessage(),
                entity.getOldValue(),
                entity.getNewValue(),
                entity.getStatus(),
                entity.getResolvedBy(),
                entity.getCreatedAt());
    }
}
