package com.finlogix.governance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.governance.client.InventoryClient;
import com.finlogix.governance.client.ProcurementClient;
import com.finlogix.governance.client.SalesClient;
import com.finlogix.governance.dto.ApprovalDecisionRequest;
import com.finlogix.governance.dto.RepriceProductRequest;
import com.finlogix.governance.entity.ApprovalRequestEntity;
import com.finlogix.governance.entity.FinancialAlertEntity;
import com.finlogix.governance.repository.ApprovalRequestRepository;
import com.finlogix.governance.repository.FinancialAlertRepository;
import java.math.BigDecimal;
import java.sql.Savepoint;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GovernancePostgresIntegrationTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApprovalRequestRepository approvalRequestRepository;

    @Autowired
    private FinancialAlertRepository financialAlertRepository;

    @MockitoBean
    private ProcurementClient procurementClient;

    @MockitoBean
    private SalesClient salesClient;

    @MockitoBean
    private InventoryClient inventoryClient;

    private UUID ownerId;
    private UUID accountantId;
    private UUID procId;
    private UUID productId;
    private String ownerToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        ownerId = UUID.randomUUID();
        accountantId = UUID.randomUUID();
        procId = UUID.randomUUID();
        productId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                ownerId, "Owner IT", "owner-gov-it-" + ownerId + "@victorysports.in", "9811045301", "hash");
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                accountantId, "Acct IT", "acct-gov-it-" + accountantId + "@victorysports.in", "9811045302", "hash");
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                procId, "Proc IT", "proc-gov-it-" + procId + "@victorysports.in", "9811045304", "hash");
        jdbcTemplate.update(
                "INSERT INTO products (product_id, sku_code, product_name, brand, sport_category, available_qty, safety_buffer, reorder_point, landed_cost, selling_price, is_active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, TRUE)",
                productId, "GOV-BAT-" + productId.toString().substring(0, 8), "Gov Test Bat", "SG", "Cricket", 12,
                10, 20, new BigDecimal("1400.00"), new BigDecimal("2000.00"));

        ownerToken = jwtTokenProvider.generateToken(ownerId, "owner-gov@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
        accountantToken = jwtTokenProvider.generateToken(accountantId, "acct-gov@victorysports.in",
                List.of(RoleCode.ROLE_ACCOUNTANT));
    }

    @Test
    @DisplayName("Verifies Maker != Checker DB constraint, cancelPendingByEntity, LOW_STOCK_ALERT deduplication, and reprice alert cleanup in finlogix_test")
    void verifiesGovernanceWorkflowsAgainstPostgres() throws Exception {
        UUID soId = UUID.randomUUID();
        UUID poId = UUID.randomUUID();

        // 1. Create SO approval requested by ownerId -> self-approval returns 403
        MvcResult soAppRes = mockMvc.perform(post("/internal/v1/approvals")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalCreateApprovalRequest(
                                ApprovalEntityType.SALES_ORDER, soId, "SO-GOV-1",
                                ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED, "Discount 10% > 5%",
                                new BigDecimal("18000.00"), ownerId))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID soApprovalId = UUID.fromString(
                objectMapper.readTree(soAppRes.getResponse().getContentAsString()).get("approvalId").asText());

        mockMvc.perform(post("/api/v1/approvals/" + soApprovalId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Self"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("SELF_APPROVAL_FORBIDDEN"));

        // Verify PostgreSQL CHECK constraint (chk_approval_maker_checker) directly using a savepoint
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.execute((ConnectionCallback<Void>) con -> {
            Savepoint sp = con.setSavepoint("maker_checker_check");
            try {
                jdbcTemplate.update(
                        "UPDATE approval_requests SET reviewed_by = ?, status = 'APPROVED' WHERE approval_id = ?",
                        ownerId, soApprovalId);
                return null;
            } catch (RuntimeException ex) {
                con.rollback(sp);
                throw ex;
            }
        }));

        // Accountant approves SO cleanly -> persists status = APPROVED, reviewed_by = accountantId
        when(salesClient.applyDecision(eq(soId), any(InternalOrderDecisionRequest.class)))
                .thenReturn(new InternalOrderDecisionResponse(ApprovalEntityType.SALES_ORDER, soId, "SO-GOV-1",
                        "APPROVED", accountantId));
        mockMvc.perform(post("/api/v1/approvals/" + soApprovalId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Verified"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // 2. Create PO approval and cancel via cancel-by-entity -> REJECTED with reviewed_by = NULL
        MvcResult poAppRes = mockMvc.perform(post("/internal/v1/approvals")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalCreateApprovalRequest(
                                ApprovalEntityType.PURCHASE_ORDER, poId, "PO-GOV-1",
                                ApprovalTriggerReason.PO_LIMIT_EXCEEDED, "> 50000 Limit",
                                new BigDecimal("75000.00"), procId))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID poApprovalId = UUID.fromString(
                objectMapper.readTree(poAppRes.getResponse().getContentAsString()).get("approvalId").asText());

        mockMvc.perform(post("/internal/v1/approvals/cancel-by-entity")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalCancelApprovalsRequest(
                                ApprovalEntityType.PURCHASE_ORDER, poId, "PO Cancelled: Duplicate"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledCount").value(1));

        ApprovalRequestEntity cancelledPoApp = approvalRequestRepository.findById(poApprovalId).orElseThrow();
        assertEquals(ApprovalStatus.REJECTED, cancelledPoApp.getStatus());
        assertNull(cancelledPoApp.getReviewedBy());
        assertEquals("PO Cancelled: Duplicate", cancelledPoApp.getRemarks());

        // 3. LOW_STOCK_ALERT open-alert deduplication in PostgreSQL
        InternalCreateAlertRequest lowStockReq = new InternalCreateAlertRequest(AlertType.LOW_STOCK_ALERT, productId,
                null, UUID.randomUUID(), "Low Stock: Bat", "Below ROP", new BigDecimal("20.00"),
                new BigDecimal("12.00"), true);
        MvcResult alert1 = mockMvc.perform(post("/internal/v1/alerts")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lowStockReq)))
                .andExpect(status().isCreated())
                .andReturn();
        MvcResult alert2 = mockMvc.perform(post("/internal/v1/alerts")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lowStockReq)))
                .andExpect(status().isCreated())
                .andReturn();

        UUID alert1Id = UUID.fromString(
                objectMapper.readTree(alert1.getResponse().getContentAsString()).get("alertId").asText());
        UUID alert2Id = UUID.fromString(
                objectMapper.readTree(alert2.getResponse().getContentAsString()).get("alertId").asText());
        assertEquals(alert1Id, alert2Id);
        List<FinancialAlertEntity> dbLowStock = financialAlertRepository.findByProductIdAndAlertTypeAndStatus(
                productId, AlertType.LOW_STOCK_ALERT, AlertStatus.OPEN);
        assertEquals(1, dbLowStock.size());

        // 4. Multiple PRICE_SPIKE_ALERT rows resolved together on SKU reprice
        mockMvc.perform(post("/internal/v1/alerts")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalCreateAlertRequest(
                                AlertType.PRICE_SPIKE_ALERT, productId, null, UUID.randomUUID(), "Spike 1",
                                "Spike msg 1", new BigDecimal("1400.00"), new BigDecimal("1700.00"), false))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/internal/v1/alerts")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalCreateAlertRequest(
                                AlertType.PRICE_SPIKE_ALERT, productId, null, UUID.randomUUID(), "Spike 2",
                                "Spike msg 2", new BigDecimal("1400.00"), new BigDecimal("1800.00"), false))))
                .andExpect(status().isCreated());

        when(inventoryClient.updateSellingPrice(eq(productId),
                eq(new InternalUpdateSellingPriceRequest(new BigDecimal("2600.00"), ownerId))))
                .thenReturn(new InternalProductSummaryDto(productId, "GOV-BAT-01", "Gov Test Bat", "Cricket", "PCS",
                        12, 10, 20, new BigDecimal("1400.00"), new BigDecimal("2600.00"), 1L, true));

        mockMvc.perform(post("/api/v1/finance/products/" + productId + "/reprice")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RepriceProductRequest(new BigDecimal("2600.00")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAlertCount").value(2));

        assertEquals(0, financialAlertRepository
                .findByProductIdAndAlertTypeAndStatus(productId, AlertType.PRICE_SPIKE_ALERT, AlertStatus.OPEN)
                .size());

        // Open alert queue still shows only the single open LOW_STOCK_ALERT
        mockMvc.perform(get("/api/v1/finance/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].alertType").value("LOW_STOCK_ALERT"));
    }
}
