package com.finlogix.dto;

import com.finlogix.beans.FinancialAlert;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a financial or operational alert.
 */
public class FinancialAlertResponse {

    private final UUID alertId;
    private final AlertType alertType;
    private final UUID productId;
    private final UUID vendorId;
    private final UUID referenceId;
    private final String title;
    private final String message;
    private final BigDecimal oldValue;
    private final BigDecimal newValue;
    private final AlertStatus status;
    private final UUID resolvedBy;
    private final OffsetDateTime createdAt;

    public FinancialAlertResponse(UUID alertId,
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
        this.alertId = alertId;
        this.alertType = alertType;
        this.productId = productId;
        this.vendorId = vendorId;
        this.referenceId = referenceId;
        this.title = title;
        this.message = message;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.status = status;
        this.resolvedBy = resolvedBy;
        this.createdAt = createdAt;
    }

    public static FinancialAlertResponse from(FinancialAlert alert) {
        return new FinancialAlertResponse(
                alert.getAlertId(),
                alert.getAlertType(),
                alert.getProductId(),
                alert.getVendorId(),
                alert.getReferenceId(),
                alert.getTitle(),
                alert.getMessage(),
                alert.getOldValue(),
                alert.getNewValue(),
                alert.getStatus(),
                alert.getResolvedBy(),
                alert.getCreatedAt()
        );
    }

    public UUID getAlertId() {
        return alertId;
    }

    public AlertType getAlertType() {
        return alertType;
    }

    public UUID getProductId() {
        return productId;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public BigDecimal getOldValue() {
        return oldValue;
    }

    public BigDecimal getNewValue() {
        return newValue;
    }

    public AlertStatus getStatus() {
        return status;
    }

    public UUID getResolvedBy() {
        return resolvedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
