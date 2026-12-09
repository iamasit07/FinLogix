package com.finlogix.sales.controller;

import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.sales.service.SalesService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal callback endpoint invoked by {@code governance-service} to cascade
 * approval decisions onto Sales Orders ({@code /internal/v1/**} protected by
 * {@code X-Internal-Service-Key}).
 */
@RestController
@RequestMapping("/internal/v1/sales-orders")
public class InternalSalesController {

    private final SalesService salesService;

    public InternalSalesController(SalesService salesService) {
        this.salesService = salesService;
    }

    @PostMapping("/{orderId}/decision")
    public ResponseEntity<InternalOrderDecisionResponse> applyDecision(@PathVariable UUID orderId,
            @Valid @RequestBody InternalOrderDecisionRequest request) {
        return ResponseEntity.ok(salesService.applyApprovalDecision(orderId, request));
    }
}
