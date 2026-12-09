package com.finlogix.governance.service;

import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.security.ActorContext;
import com.finlogix.governance.dto.FinancialAlertResponse;
import com.finlogix.governance.dto.RepriceProductRequest;
import com.finlogix.governance.dto.RepriceProductResponse;
import com.finlogix.governance.dto.SupplyChainShockRequest;
import com.finlogix.governance.dto.SupplyChainShockResponse;
import java.util.List;
import java.util.UUID;

/**
 * Financial alert resolution, margin-preserving SKU repricing, and supply-chain
 * shock simulation contract.
 */
public interface FinancialAlertService {

    List<FinancialAlertResponse> getOpenAlerts();

    List<FinancialAlertResponse> getAlerts(AlertStatus status, AlertType alertType, UUID productId, UUID vendorId);

    FinancialAlertResponse resolveAlert(UUID alertId, ActorContext actor);

    FinancialAlertResponse acknowledgeAlert(UUID alertId, ActorContext actor);

    FinancialAlertResponse resolveAlertWithPriceRevision(UUID alertId, RepriceProductRequest request, ActorContext actor);

    RepriceProductResponse resolvePriceSpikeAndReprice(UUID productId, RepriceProductRequest request, ActorContext actor);

    SupplyChainShockResponse simulateSupplyChainShock(SupplyChainShockRequest request, ActorContext actor);

    InternalAlertResponse createAlert(InternalCreateAlertRequest request);
}
