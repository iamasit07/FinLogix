package com.finlogix.governance.controller;

import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.governance.dto.FinancialAlertResponse;
import com.finlogix.governance.dto.RepriceProductRequest;
import com.finlogix.governance.dto.RepriceProductResponse;
import com.finlogix.governance.dto.SupplyChainShockRequest;
import com.finlogix.governance.dto.SupplyChainShockResponse;
import com.finlogix.governance.service.FinancialAlertService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST controller for financial alert triage, SKU repricing, and
 * supply-chain shock simulation.
 */
@RestController
@RequestMapping("/api/v1/finance")
@RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT})
public class FinanceAlertController {

    private final FinancialAlertService financialAlertService;

    public FinanceAlertController(FinancialAlertService financialAlertService) {
        this.financialAlertService = financialAlertService;
    }

    @GetMapping("/alerts")
    public ResponseEntity<List<FinancialAlertResponse>> listAlerts(
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) AlertType alertType,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) UUID vendorId) {
        if (status == null && alertType == null && productId == null && vendorId == null) {
            return ResponseEntity.ok(financialAlertService.getOpenAlerts());
        }
        return ResponseEntity.ok(financialAlertService.getAlerts(status, alertType, productId, vendorId));
    }

    @PostMapping("/alerts/{alertId}/resolve")
    public ResponseEntity<FinancialAlertResponse> resolveAlert(@PathVariable UUID alertId, ActorContext actor) {
        return ResponseEntity.ok(financialAlertService.resolveAlert(alertId, actor));
    }

    @PostMapping("/alerts/{alertId}/acknowledge")
    public ResponseEntity<FinancialAlertResponse> acknowledgeAlert(@PathVariable UUID alertId, ActorContext actor) {
        return ResponseEntity.ok(financialAlertService.acknowledgeAlert(alertId, actor));
    }

    @PostMapping("/alerts/{alertId}/resolve-reprice")
    public ResponseEntity<FinancialAlertResponse> resolveAlertWithPriceRevision(@PathVariable UUID alertId,
            @Valid @RequestBody RepriceProductRequest request, ActorContext actor) {
        return ResponseEntity.ok(financialAlertService.resolveAlertWithPriceRevision(alertId, request, actor));
    }

    @PostMapping("/products/{productId}/reprice")
    public ResponseEntity<RepriceProductResponse> repriceProduct(@PathVariable UUID productId,
            @Valid @RequestBody RepriceProductRequest request, ActorContext actor) {
        return ResponseEntity.ok(financialAlertService.resolvePriceSpikeAndReprice(productId, request, actor));
    }

    @PostMapping("/shock-simulation")
    public ResponseEntity<SupplyChainShockResponse> simulateShock(@Valid @RequestBody SupplyChainShockRequest request,
            ActorContext actor) {
        return ResponseEntity.ok(financialAlertService.simulateSupplyChainShock(request, actor));
    }
}
