package com.finlogix.governance.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import com.finlogix.governance.dto.ApprovalDecisionRequest;
import com.finlogix.governance.dto.ApprovalRequestResponse;
import com.finlogix.governance.dto.RepriceProductRequest;
import com.finlogix.governance.dto.RepriceProductResponse;
import com.finlogix.governance.dto.SupplyChainShockRequest;
import com.finlogix.governance.dto.SupplyChainShockResponse;
import com.finlogix.governance.service.ApprovalService;
import com.finlogix.governance.service.FinancialAlertService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {ApprovalController.class, FinanceAlertController.class, InternalGovernanceController.class})
@Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class})
class GovernanceWebMvcTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private ApprovalService approvalService;

    @MockitoBean
    private FinancialAlertService financialAlertService;

    @Test
    @DisplayName("Enforces JWT, @RequireRoles, ActorContext isolation, and SelfApprovalForbiddenException -> 403")
    void enforcesApprovalsAndFinanceRbac() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID accountantId = UUID.randomUUID();
        UUID approvalId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        String salesToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));
        String accountantToken = jwtTokenProvider.generateToken(accountantId, "acct@victorysports.in",
                List.of(RoleCode.ROLE_ACCOUNTANT));
        String ownerToken = jwtTokenProvider.generateToken(ownerId, "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));

        when(approvalService.getPendingApprovals()).thenReturn(List.of(new ApprovalRequestResponse(approvalId,
                ApprovalEntityType.PURCHASE_ORDER, UUID.randomUUID(), "PO-2026-001",
                ApprovalTriggerReason.PO_LIMIT_EXCEEDED, "> 50000 Limit", new BigDecimal("60000.00"),
                UUID.randomUUID(), null, ApprovalStatus.PENDING, null, OffsetDateTime.now(), null)));

        mockMvc.perform(get("/api/v1/approvals")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/approvals").header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/finance/alerts").header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/approvals").header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].displayRef").value("PO-2026-001"));

        when(approvalService.processDecision(eq(approvalId), any(ApprovalDecisionRequest.class),
                any(ActorContext.class)))
                .thenThrow(new SelfApprovalForbiddenException("Maker != Checker violation"));
        mockMvc.perform(post("/api/v1/approvals/" + approvalId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Self"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("SELF_APPROVAL_FORBIDDEN"));

        verify(approvalService).processDecision(eq(approvalId), any(ApprovalDecisionRequest.class),
                eq(new ActorContext(ownerId, "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER))));

        when(financialAlertService.resolvePriceSpikeAndReprice(eq(productId), any(RepriceProductRequest.class),
                any(ActorContext.class)))
                .thenReturn(new RepriceProductResponse(productId, "SPT-BAT-KW01", new BigDecimal("2500.00"), 1));
        mockMvc.perform(post("/api/v1/finance/products/" + productId + "/reprice")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper
                                .writeValueAsString(new RepriceProductRequest(new BigDecimal("2500.00")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAlertCount").value(1));

        when(financialAlertService.simulateSupplyChainShock(any(SupplyChainShockRequest.class),
                any(ActorContext.class)))
                .thenReturn(new SupplyChainShockResponse(productId, "SPT-BAT-KW01", new BigDecimal("1000.00"),
                        new BigDecimal("2000.00"), new BigDecimal("1200.00"), new BigDecimal("1500.00"),
                        new BigDecimal("25.00"), new BigDecimal("3000.00")));
        mockMvc.perform(post("/api/v1/finance/shock-simulation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SupplyChainShockRequest(productId,
                                new BigDecimal("20.00"), new BigDecimal("20.00")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.effectiveUnitCost").value(1500.00));
    }

    @Test
    @DisplayName("Protects all /internal/v1/approvals* and /internal/v1/alerts endpoints with X-Internal-Service-Key")
    void enforcesInternalServiceKey() throws Exception {
        UUID entityId = UUID.randomUUID();
        UUID requestedBy = UUID.randomUUID();

        InternalCreateApprovalRequest approvalReq = new InternalCreateApprovalRequest(ApprovalEntityType.SALES_ORDER,
                entityId, "SO-2026-101", ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED, "Discount 10% > 5%",
                new BigDecimal("18000.00"), requestedBy);
        when(approvalService.createApproval(approvalReq)).thenReturn(new InternalApprovalResponse(UUID.randomUUID(),
                ApprovalEntityType.SALES_ORDER, entityId, "SO-2026-101", ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED,
                "Discount 10% > 5%", new BigDecimal("18000.00"), requestedBy, null, ApprovalStatus.PENDING, null,
                OffsetDateTime.now(), null));

        mockMvc.perform(post("/internal/v1/approvals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalReq)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/v1/approvals")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "wrong")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalReq)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/v1/approvals")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        InternalCancelApprovalsRequest cancelReq = new InternalCancelApprovalsRequest(
                ApprovalEntityType.PURCHASE_ORDER, entityId, "PO Cancelled");
        when(approvalService.cancelPendingByEntity(cancelReq)).thenReturn(1);
        mockMvc.perform(post("/internal/v1/approvals/cancel-by-entity")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledCount").value(1));

        InternalCreateAlertRequest alertReq = new InternalCreateAlertRequest(AlertType.LOW_STOCK_ALERT,
                UUID.randomUUID(), null, entityId, "Low Stock", "Below ROP", new BigDecimal("20.00"),
                new BigDecimal("10.00"), true);
        when(financialAlertService.createAlert(alertReq)).thenReturn(new InternalAlertResponse(UUID.randomUUID(),
                AlertType.LOW_STOCK_ALERT, alertReq.productId(), null, entityId, "Low Stock", "Below ROP",
                new BigDecimal("20.00"), new BigDecimal("10.00"), AlertStatus.OPEN, null, OffsetDateTime.now()));
        mockMvc.perform(post("/internal/v1/alerts")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(alertReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alertType").value("LOW_STOCK_ALERT"));
    }
}
