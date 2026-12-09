package com.finlogix.procurement.controller;

import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.procurement.service.ProcurementService;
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
 * approval decisions onto Purchase Orders ({@code /internal/v1/**} protected by
 * {@code X-Internal-Service-Key}).
 */
@RestController
@RequestMapping("/internal/v1/purchase-orders")
public class InternalProcurementController {

    private final ProcurementService procurementService;

    public InternalProcurementController(ProcurementService procurementService) {
        this.procurementService = procurementService;
    }

    @PostMapping("/{poId}/decision")
    public ResponseEntity<InternalOrderDecisionResponse> applyDecision(@PathVariable UUID poId,
            @Valid @RequestBody InternalOrderDecisionRequest request) {
        return ResponseEntity.ok(procurementService.applyApprovalDecision(poId, request));
    }
}
