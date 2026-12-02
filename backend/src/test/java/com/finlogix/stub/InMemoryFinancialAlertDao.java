package com.finlogix.stub;

import com.finlogix.beans.FinancialAlert;
import com.finlogix.dao.FinancialAlertDao;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link FinancialAlertDao}.
 */
public class InMemoryFinancialAlertDao implements FinancialAlertDao {

    private final Map<UUID, FinancialAlert> store = new LinkedHashMap<>();

    public void clear() {
        store.clear();
    }

    @Override
    public FinancialAlert create(FinancialAlert alert) {
        UUID id = alert.getAlertId() != null ? alert.getAlertId() : UUID.randomUUID();
        OffsetDateTime createdAt = alert.getCreatedAt() != null ? alert.getCreatedAt() : OffsetDateTime.now();
        FinancialAlert stored = new FinancialAlert(
                id,
                alert.getAlertType(),
                alert.getProductId(),
                alert.getVendorId(),
                alert.getReferenceId(),
                alert.getTitle(),
                alert.getMessage(),
                alert.getOldValue(),
                alert.getNewValue(),
                alert.getStatus() != null ? alert.getStatus() : AlertStatus.OPEN,
                alert.getResolvedBy(),
                createdAt
        );
        store.put(id, stored);
        return copy(stored);
    }

    @Override
    public Optional<FinancialAlert> findById(UUID alertId) {
        FinancialAlert alert = store.get(alertId);
        return alert == null ? Optional.empty() : Optional.of(copy(alert));
    }

    @Override
    public Optional<FinancialAlert> findByIdForUpdate(UUID alertId) {
        return findById(alertId);
    }

    @Override
    public List<FinancialAlert> findByStatus(AlertStatus status) {
        return store.values().stream()
                .filter(a -> a.getStatus() == status)
                .sorted(Comparator.comparing(FinancialAlert::getCreatedAt).reversed())
                .map(InMemoryFinancialAlertDao::copy)
                .toList();
    }

    @Override
    public List<FinancialAlert> findByReferenceId(UUID referenceId) {
        return store.values().stream()
                .filter(a -> referenceId.equals(a.getReferenceId()))
                .sorted(Comparator.comparing(FinancialAlert::getCreatedAt))
                .map(InMemoryFinancialAlertDao::copy)
                .toList();
    }

    @Override
    public List<FinancialAlert> findFiltered(AlertStatus status, AlertType alertType, UUID productId, UUID vendorId) {
        return store.values().stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> alertType == null || a.getAlertType() == alertType)
                .filter(a -> productId == null || productId.equals(a.getProductId()))
                .filter(a -> vendorId == null || vendorId.equals(a.getVendorId()))
                .sorted(Comparator.comparing(FinancialAlert::getCreatedAt).reversed())
                .map(InMemoryFinancialAlertDao::copy)
                .toList();
    }

    @Override
    public boolean existsOpenAlert(UUID productId, AlertType alertType) {
        return store.values().stream()
                .anyMatch(a -> productId.equals(a.getProductId())
                        && a.getAlertType() == alertType
                        && a.getStatus() == AlertStatus.OPEN);
    }

    @Override
    public FinancialAlert updateStatus(UUID alertId, AlertStatus status, UUID resolvedBy) {
        FinancialAlert existing = store.get(alertId);
        if (existing == null) {
            throw new ResourceNotFoundException("FinancialAlert not found: " + alertId);
        }
        existing.setStatus(status);
        existing.setResolvedBy(resolvedBy);
        return copy(existing);
    }

    @Override
    public FinancialAlert updateResolution(UUID alertId, AlertStatus status, UUID resolvedBy, BigDecimal newValue) {
        FinancialAlert existing = store.get(alertId);
        if (existing == null) {
            throw new ResourceNotFoundException("FinancialAlert not found: " + alertId);
        }
        existing.setStatus(status);
        existing.setResolvedBy(resolvedBy);
        existing.setNewValue(newValue);
        return copy(existing);
    }

    @Override
    public int resolveOpenAlertsForProduct(UUID productId, AlertType alertType, UUID resolvedBy) {
        int count = 0;
        for (FinancialAlert alert : store.values()) {
            if (productId.equals(alert.getProductId())
                    && alert.getAlertType() == alertType
                    && alert.getStatus() == AlertStatus.OPEN) {
                alert.setStatus(AlertStatus.RESOLVED);
                alert.setResolvedBy(resolvedBy);
                count++;
            }
        }
        return count;
    }

    private static FinancialAlert copy(FinancialAlert a) {
        return new FinancialAlert(
                a.getAlertId(),
                a.getAlertType(),
                a.getProductId(),
                a.getVendorId(),
                a.getReferenceId(),
                a.getTitle(),
                a.getMessage(),
                a.getOldValue(),
                a.getNewValue(),
                a.getStatus(),
                a.getResolvedBy(),
                a.getCreatedAt()
        );
    }
}
