package com.finlogix.governance.controller;

import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.governance.service.ApprovalService;
import com.finlogix.governance.service.FinancialAlertService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal inter-service endpoints for creating/cancelling approvals and
 * persisting operational alerts ({@code /internal/v1/**} protected by
 * {@code X-Internal-Service-Key}).
 */
@RestController
@RequestMapping("/internal/v1")
public class InternalGovernanceController {

    private final ApprovalService approvalService;
    private final FinancialAlertService financialAlertService;

    public InternalGovernanceController(ApprovalService approvalService,
            FinancialAlertService financialAlertService) {
        this.approvalService = approvalService;
        this.financialAlertService = financialAlertService;
    }

    @PostMapping("/approvals")
    public ResponseEntity<InternalApprovalResponse> createApproval(
            @Valid @RequestBody InternalCreateApprovalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(approvalService.createApproval(request));
    }

    @PostMapping("/approvals/cancel-by-entity")
    public ResponseEntity<Map<String, Integer>> cancelPendingByEntity(
            @Valid @RequestBody InternalCancelApprovalsRequest request) {
        int cancelledCount = approvalService.cancelPendingByEntity(request);
        return ResponseEntity.ok(Map.of("cancelledCount", cancelledCount));
    }

    @PostMapping("/alerts")
    public ResponseEntity<InternalAlertResponse> createAlert(@Valid @RequestBody InternalCreateAlertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(financialAlertService.createAlert(request));
    }
}
