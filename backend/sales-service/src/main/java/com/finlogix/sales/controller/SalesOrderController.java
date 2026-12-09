package com.finlogix.sales.controller;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.SalesOrderStatus;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.sales.dto.CreateSalesOrderRequest;
import com.finlogix.sales.dto.SalesOrderResponse;
import com.finlogix.sales.service.SalesService;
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
 * Public REST controller for Sales Order creation, completion, and cancellation.
 */
@RestController
@RequestMapping("/api/v1/sales-orders")
public class SalesOrderController {

    private final SalesService salesService;

    public SalesOrderController(SalesService salesService) {
        this.salesService = salesService;
    }

    @GetMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<List<SalesOrderResponse>> listSalesOrders(
            @RequestParam(required = false) SalesOrderStatus status) {
        return ResponseEntity.ok(salesService.getSalesOrders(status));
    }

    @GetMapping("/{orderId}")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<SalesOrderResponse> getSalesOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(salesService.getSalesOrderById(orderId));
    }

    @PostMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<SalesOrderResponse> createSalesOrder(@Valid @RequestBody CreateSalesOrderRequest request,
            ActorContext actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(salesService.createSalesOrder(request, actor));
    }

    @PostMapping("/{orderId}/complete")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<SalesOrderResponse> completeSalesOrder(@PathVariable UUID orderId, ActorContext actor) {
        return ResponseEntity.ok(salesService.completeSalesOrder(orderId, actor));
    }

    @PostMapping("/{orderId}/cancel")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER})
    public ResponseEntity<SalesOrderResponse> cancelSalesOrder(@PathVariable UUID orderId, ActorContext actor) {
        return ResponseEntity.ok(salesService.cancelSalesOrder(orderId, actor));
    }
}
