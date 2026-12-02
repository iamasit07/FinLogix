package com.finlogix.beans;

import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code financial_alerts}.
 */
public class FinancialAlert {

    private UUID alertId;
    private AlertType alertType;
    private UUID productId;
    private UUID vendorId;
    private UUID referenceId;
    private String title;
    private String message;
    private BigDecimal oldValue;
    private BigDecimal newValue;
    private AlertStatus status = AlertStatus.OPEN;
    private UUID resolvedBy;
    private OffsetDateTime createdAt;

    public FinancialAlert() {
    }

    public FinancialAlert(UUID alertId,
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

    public UUID getAlertId() {
        return alertId;
    }

    public void setAlertId(UUID alertId) {
        this.alertId = alertId;
    }

    public AlertType getAlertType() {
        return alertType;
    }

    public void setAlertType(AlertType alertType) {
        this.alertType = alertType;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(UUID referenceId) {
        this.referenceId = referenceId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public BigDecimal getOldValue() {
        return oldValue;
    }

    public void setOldValue(BigDecimal oldValue) {
        this.oldValue = oldValue;
    }

    public BigDecimal getNewValue() {
        return newValue;
    }

    public void setNewValue(BigDecimal newValue) {
        this.newValue = newValue;
    }

    public AlertStatus getStatus() {
        return status;
    }

    public void setStatus(AlertStatus status) {
        this.status = status;
    }

    public UUID getResolvedBy() {
        return resolvedBy;
    }

    public void setResolvedBy(UUID resolvedBy) {
        this.resolvedBy = resolvedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FinancialAlert that)) {
            return false;
        }
        return Objects.equals(alertId, that.alertId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(alertId);
    }
}
