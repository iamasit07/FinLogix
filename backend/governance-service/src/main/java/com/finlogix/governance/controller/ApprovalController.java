package com.finlogix.governance.controller;

import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.governance.dto.ApprovalDecisionRequest;
import com.finlogix.governance.dto.ApprovalRequestResponse;
import com.finlogix.governance.service.ApprovalService;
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
 * Public REST controller for the approval queue and Maker != Checker decisions.
 */
@RestController
@RequestMapping("/api/v1/approvals")
@RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT})
public class ApprovalController {

    private final ApprovalService approvalService;

    public ApprovalController(ApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    @GetMapping
    public ResponseEntity<List<ApprovalRequestResponse>> listApprovals(
            @RequestParam(required = false) ApprovalStatus status,
            @RequestParam(required = false) ApprovalEntityType entityType,
            @RequestParam(required = false) UUID entityId) {
        if (status == null && entityType == null && entityId == null) {
            return ResponseEntity.ok(approvalService.getPendingApprovals());
        }
        return ResponseEntity.ok(approvalService.getApprovals(status, entityType, entityId));
    }

    @PostMapping("/{approvalId}/decision")
    public ResponseEntity<ApprovalRequestResponse> processDecision(@PathVariable UUID approvalId,
            @Valid @RequestBody ApprovalDecisionRequest request, ActorContext actor) {
        return ResponseEntity.ok(approvalService.processDecision(approvalId, request, actor));
    }
}
