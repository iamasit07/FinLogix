package com.finlogix.procurement.controller;

import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.procurement.dto.CancelPurchaseOrderRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderRequest;
import com.finlogix.procurement.dto.GoodsReceiptResponse;
import com.finlogix.procurement.dto.PurchaseOrderResponse;
import com.finlogix.procurement.dto.ReceivePurchaseOrderRequest;
import com.finlogix.procurement.service.ProcurementService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST controller for Purchase Order creation, cancellation, and Goods
 * Receipt (GRN) logging.
 */
@RestController
@RequestMapping("/api/v1/purchase-orders")
public class PurchaseOrderController {

    private final ProcurementService procurementService;

    public PurchaseOrderController(ProcurementService procurementService) {
        this.procurementService = procurementService;
    }

    @GetMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<PurchaseOrderResponse>> listPurchaseOrders(
            @RequestParam(required = false) PurchaseOrderStatus status) {
        return ResponseEntity.ok(procurementService.getPurchaseOrders(status));
    }

    @GetMapping("/{poId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<PurchaseOrderResponse> getPurchaseOrder(@PathVariable UUID poId) {
        return ResponseEntity.ok(procurementService.getPurchaseOrderById(poId));
    }

    @PostMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<PurchaseOrderResponse> createPurchaseOrder(
            @Valid @RequestBody CreatePurchaseOrderRequest request, ActorContext actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(procurementService.createPurchaseOrder(request, actor));
    }

    @PostMapping("/{poId}/cancel")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<PurchaseOrderResponse> cancelPurchaseOrder(@PathVariable UUID poId,
            @Valid @RequestBody CancelPurchaseOrderRequest request, ActorContext actor) {
        return ResponseEntity.ok(procurementService.cancelPurchaseOrder(poId, request, actor));
    }

    @PostMapping("/{poId}/receive")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER})
    public ResponseEntity<GoodsReceiptResponse> receivePurchaseOrder(@PathVariable UUID poId,
            @Valid @RequestBody ReceivePurchaseOrderRequest request, ActorContext actor) {
        return ResponseEntity.ok(procurementService.receivePurchaseOrder(poId, request, actor));
    }
}
