package com.finlogix.service;

import com.finlogix.dto.FinancialAlertResponse;
import com.finlogix.dto.RepriceProductRequest;
import com.finlogix.dto.SupplyChainShockRequest;
import com.finlogix.dto.SupplyChainShockResponse;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Service contract for financial alert resolution, repricing, and supply-chain
 * shock simulation.
 */
public interface FinancialAlertService {

    List<FinancialAlertResponse> getOpenAlerts();

    List<FinancialAlertResponse> getAlerts(AlertStatus status, AlertType alertType, UUID productId, UUID vendorId);

    FinancialAlertResponse resolveAlert(UUID alertId, UUID actingUserId);

    FinancialAlertResponse acknowledgeAlert(UUID alertId, UUID actingUserId);

    FinancialAlertResponse resolveAlertWithPriceRevision(UUID alertId, RepriceProductRequest request,
            UUID actingUserId);

    BigDecimal resolvePriceSpikeAndReprice(UUID productId, BigDecimal newSellingPrice, UUID actingUserId);

    SupplyChainShockResponse simulateSupplyChainShock(SupplyChainShockRequest request);
}
