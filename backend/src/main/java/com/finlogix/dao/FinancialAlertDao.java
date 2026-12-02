package com.finlogix.dao;

import com.finlogix.beans.FinancialAlert;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code financial_alerts}.
 */
public interface FinancialAlertDao {

    FinancialAlert create(FinancialAlert alert);

    Optional<FinancialAlert> findById(UUID alertId);

    Optional<FinancialAlert> findByIdForUpdate(UUID alertId);

    List<FinancialAlert> findByStatus(AlertStatus status);

    List<FinancialAlert> findByReferenceId(UUID referenceId);

    List<FinancialAlert> findFiltered(AlertStatus status, AlertType alertType, UUID productId, UUID vendorId);

    boolean existsOpenAlert(UUID productId, AlertType alertType);

    FinancialAlert updateStatus(UUID alertId, AlertStatus status, UUID resolvedBy);

    FinancialAlert updateResolution(UUID alertId, AlertStatus status, UUID resolvedBy, BigDecimal newValue);

    int resolveOpenAlertsForProduct(UUID productId, AlertType alertType, UUID resolvedBy);
}
