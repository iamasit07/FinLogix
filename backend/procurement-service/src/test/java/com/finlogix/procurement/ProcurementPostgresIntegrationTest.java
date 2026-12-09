package com.finlogix.procurement;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.enums.GoodsReceiptIssueTag;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.util.PasswordHashUtils;
import com.finlogix.procurement.client.AuthPolicyClient;
import com.finlogix.procurement.client.GovernanceClient;
import com.finlogix.procurement.client.InventoryClient;
import com.finlogix.procurement.dto.CancelPurchaseOrderRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderRequest;
import com.finlogix.procurement.dto.CreateVendorRequest;
import com.finlogix.procurement.dto.ReceivePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.ReceivePurchaseOrderRequest;
import com.finlogix.procurement.dto.UpsertVendorQuoteRequest;
import com.finlogix.procurement.dto.VendorComparisonOptionDto;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.entity.GoodsReceiptEntity;
import com.finlogix.procurement.entity.PurchaseOrderEntity;
import com.finlogix.procurement.repository.GoodsReceiptRepository;
import com.finlogix.procurement.repository.PurchaseOrderRepository;
import com.finlogix.procurement.repository.VendorProductQuoteRepository;
import com.finlogix.procurement.repository.VendorReliabilityRepository;
import com.finlogix.procurement.service.InventoryShortfallService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
class ProcurementPostgresIntegrationTest {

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
    private VendorProductQuoteRepository quoteRepository;

    @Autowired
    private PurchaseOrderRepository purchaseOrderRepository;

    @Autowired
    private GoodsReceiptRepository goodsReceiptRepository;

    @Autowired
    private VendorReliabilityRepository vendorReliabilityRepository;

    @Autowired
    private InventoryShortfallService shortfallService;

    @MockitoBean
    private AuthPolicyClient authPolicyClient;

    @MockitoBean
    private InventoryClient inventoryClient;

    @MockitoBean
    private GovernanceClient governanceClient;

    private UUID ownerId;
    private UUID procClerkId;
    private UUID storekeeperId;
    private UUID productId;
    private InternalPolicySnapshotDto policySnapshot;
    private InternalProductSummaryDto batSummary;

    @BeforeEach
    void seedSharedSchemaDependencies() {
        ownerId = UUID.randomUUID();
        procClerkId = UUID.randomUUID();
        storekeeperId = UUID.randomUUID();
        productId = UUID.randomUUID();

        String pwHash = PasswordHashUtils.hashSha256("Pass@123");
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                ownerId, "Vikram Malhotra", "owner-" + ownerId + "@victorysports.in", "9811045201", pwHash);
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                procClerkId, "Rohit Verma", "proc-" + procClerkId + "@victorysports.in", "9811045204", pwHash);
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                storekeeperId, "Arjun Mehta", "store-" + storekeeperId + "@victorysports.in", "9811045203", pwHash);

        Integer policyCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_policies WHERE is_singleton = TRUE",
                Integer.class);
        if (policyCount == null || policyCount == 0) {
            jdbcTemplate.update("""
                    INSERT INTO shop_policies (
                        policy_id, is_singleton, shop_name, shop_gstin, currency,
                        po_approval_limit, max_discount_pct, price_spike_alert_pct,
                        min_acceptable_margin_pct, max_vendor_defect_pct, min_vendor_ontime_pct, updated_by
                    ) VALUES (?, TRUE, 'Victory Sports Emporium', '09AABCV4821M1Z5', 'INR',
                        50000.00, 5.00, 10.00, 15.00, 5.00, 80.00, ?)
                    """, UUID.randomUUID(), ownerId);
        }

        String sku = "SPT-PG-" + UUID.randomUUID().toString().substring(0, 8);
        jdbcTemplate.update("""
                INSERT INTO products (
                    product_id, sku_code, product_name, brand, sport_category, unit_of_measure,
                    available_qty, safety_buffer, reorder_point, landed_cost, selling_price, version, is_active
                ) VALUES (?, ?, 'Kashmir Willow Bat', 'SG', 'Cricket', 'PCS', 10, 15, 30, 1400.00, 2400.00, 0, TRUE)
                """, productId, sku);

        policySnapshot = new InternalPolicySnapshotDto(UUID.randomUUID(), "Victory Sports Emporium", "09AABCV4821M1Z5",
                "INR", new BigDecimal("50000.00"), new BigDecimal("5.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"), ownerId,
                OffsetDateTime.now());
        batSummary = new InternalProductSummaryDto(productId, sku, "Kashmir Willow Bat", "Cricket", "PCS", 10, 15, 30,
                new BigDecimal("1400.00"), new BigDecimal("2400.00"), 0L, true);

        when(authPolicyClient.getPolicy()).thenReturn(policySnapshot);
        when(inventoryClient.getProduct(productId)).thenReturn(batSummary);
        when(inventoryClient.getProductsBatch(anyList())).thenReturn(List.of(batSummary));
        when(inventoryClient.getShortfalls()).thenReturn(List.of(batSummary));
        when(inventoryClient.receiveStock(any(InternalReceiveStockRequest.class))).thenAnswer(inv -> {
            InternalReceiveStockRequest req = inv.getArgument(0);
            return new InternalStockMutationResponse(req.poId(), List.of(
                    new InternalStockMutationResultItemDto(productId, sku, "Kashmir Willow Bat", 10,
                            10 + req.items().get(0).quantity(), 30, false)));
        });
        when(governanceClient.createApproval(any())).thenReturn(new InternalApprovalResponse(UUID.randomUUID(),
                ApprovalEntityType.PURCHASE_ORDER, UUID.randomUUID(), "PO-MOCK", ApprovalTriggerReason.PO_LIMIT_EXCEEDED,
                "Limit", new BigDecimal("60000.00"), procClerkId, null, ApprovalStatus.PENDING, null,
                OffsetDateTime.now(), null));
        when(governanceClient.createAlert(any())).thenReturn(new InternalAlertResponse(UUID.randomUUID(),
                AlertType.VENDOR_QUALITY_ALERT, null, null, null, "Alert", "Message", null, null, AlertStatus.OPEN,
                null, OffsetDateTime.now()));
    }

    @Test
    @DisplayName("Verifies vendors CRUD, native ON CONFLICT quote upsert, generated line_total & usable_qty, and v_vendor_reliability")
    void fullPostgresPersistenceAndViewAccuracy() throws Exception {
        String procToken = jwtTokenProvider.generateToken(procClerkId, "proc@victorysports.in",
                List.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        String storeToken = jwtTokenProvider.generateToken(storekeeperId, "store@victorysports.in",
                List.of(RoleCode.ROLE_STOREKEEPER));

        // 1) Create Vendor 1 & test duplicate GSTIN -> 409 CONFLICT
        String gstin1 = "09AABCV1111K1Z5";
        MvcResult v1Res = mockMvc.perform(post("/api/v1/vendors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVendorRequest("SG Sports India", gstin1,
                                "Amit", "9811055501", "amit@sgsports.in", "Net 15 Days"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reliability.reliabilityStatus").value("NEW_VENDOR"))
                .andReturn();
        UUID vendor1Id = UUID.fromString(
                objectMapper.readTree(v1Res.getResponse().getContentAsString()).get("vendorId").asText());

        mockMvc.perform(post("/api/v1/vendors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVendorRequest("Dup SG", gstin1,
                                "Amit", "9811055502", null, "Net 15 Days"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"));

        // Create Vendor 2 (will remain clean/reliable)
        MvcResult v2Res = mockMvc.perform(post("/api/v1/vendors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVendorRequest("Reliable Sports Co",
                                "27AABCR2222K1Z5", "Rohan", "9811055503", null, "Net 30 Days"))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID vendor2Id = UUID.fromString(
                objectMapper.readTree(v2Res.getResponse().getContentAsString()).get("vendorId").asText());

        // 2) Upsert vendor quote twice -> same quoteId, updated price & leadTime
        MvcResult q1 = mockMvc.perform(put("/api/v1/vendors/" + vendor1Id + "/quotes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpsertVendorQuoteRequest(null, productId, new BigDecimal("1200.00"), 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotedUnitPrice").value(1200.00))
                .andReturn();
        UUID quoteId = UUID.fromString(objectMapper.readTree(q1.getResponse().getContentAsString()).get("quoteId").asText());

        mockMvc.perform(put("/api/v1/vendors/" + vendor1Id + "/quotes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpsertVendorQuoteRequest(null, productId, new BigDecimal("1000.00"), 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quoteId").value(quoteId.toString()))
                .andExpect(jsonPath("$.quotedUnitPrice").value(1000.00))
                .andExpect(jsonPath("$.leadTimeDays").value(3));

        mockMvc.perform(put("/api/v1/vendors/" + vendor2Id + "/quotes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpsertVendorQuoteRequest(null, productId, new BigDecimal("1100.00"), 2))))
                .andExpect(status().isOk());

        assertEquals(2, quoteRepository.findByProductIdOrderByQuotedUnitPriceAscLeadTimeDaysAsc(productId).size());

        // 3) Create PO exceeding limit (60 * 1000 = 60,000 > 50,000) -> PENDING_APPROVAL + generated line_total
        MvcResult poRes = mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(null, vendor1Id,
                                LocalDate.now().minusDays(2),
                                List.of(new CreatePurchaseOrderItemRequest(productId, 60,
                                        new BigDecimal("1000.00"), new BigDecimal("1000.00")))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].lineTotal").value(60000.00))
                .andReturn();

        JsonNode poJson = objectMapper.readTree(poRes.getResponse().getContentAsString());
        UUID poId = UUID.fromString(poJson.get("poId").asText());
        UUID poItemId = UUID.fromString(poJson.get("items").get(0).get("poItemId").asText());

        PurchaseOrderEntity persistedPo = purchaseOrderRepository.findWithItemsByPoId(poId).orElseThrow();
        assertEquals(new BigDecimal("60000.00"), persistedPo.getItems().get(0).getLineTotal());

        // 4) Internal decision callback approves PO
        mockMvc.perform(post("/internal/v1/purchase-orders/" + poId + "/decision")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, ownerId, "Approved"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultingStatus").value("APPROVED"))
                .andExpect(jsonPath("$.approvedBy").value(ownerId.toString()));

        // 5) Receive PO late (+2 days) with 12/60 damaged (20% defect) -> usable_qty = 48 generated by PostgreSQL!
        MvcResult grnRes = mockMvc.perform(post("/api/v1/purchase-orders/" + poId + "/receive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReceivePurchaseOrderRequest("GRN-PG-001",
                                "https://docs.vse.in/grn/pg001.pdf", LocalDate.now(), "Damaged batch",
                                List.of(new ReceivePurchaseOrderItemRequest(poItemId, 60, 12,
                                        GoodsReceiptIssueTag.BROKEN_IN_TRANSIT))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delayDays").value(2))
                .andExpect(jsonPath("$.items[0].usableQty").value(48))
                .andReturn();

        UUID receiptId = UUID.fromString(
                objectMapper.readTree(grnRes.getResponse().getContentAsString()).get("receiptId").asText());
        GoodsReceiptEntity persistedGrn = goodsReceiptRepository.findWithItemsByReceiptId(receiptId).orElseThrow();
        assertNotNull(persistedGrn.getItems().get(0).getUsableQty());
        assertEquals(48, persistedGrn.getItems().get(0).getUsableQty());

        // 6) Verify v_vendor_reliability view updates dynamically and ranks vendor2 (1100) ahead of vendor1 (1000 / 0.8 = 1250)
        VendorReliabilityDto riskyCard = vendorReliabilityRepository.findByVendorId(vendor1Id).orElseThrow();
        assertEquals(ReliabilityStatus.HIGH_RISK, riskyCard.reliabilityStatus());
        assertEquals(new BigDecimal("20.00"), riskyCard.defectRatePct());
        assertEquals(new BigDecimal("0.00"), riskyCard.onTimeRatePct());
        assertEquals(new BigDecimal("12000.00"), riskyCard.totalDamageLossInr());

        List<VendorComparisonOptionDto> ranked = shortfallService.getVendorComparisonForProduct(productId);
        assertEquals(2, ranked.size());
        assertEquals(vendor2Id, ranked.get(0).vendorId());
        assertEquals(new BigDecimal("1100.00"), ranked.get(0).effectiveUnitCost());
        assertTrue(ranked.get(0).recommended());
        assertFalse(ranked.get(0).requiresOwnerApproval());

        assertEquals(vendor1Id, ranked.get(1).vendorId());
        assertEquals(new BigDecimal("1250.00"), ranked.get(1).effectiveUnitCost());
        assertFalse(ranked.get(1).recommended());
        assertTrue(ranked.get(1).requiresOwnerApproval());

        // 7) Verify list endpoints & duplicate GRN rejection
        mockMvc.perform(get("/api/v1/vendors").header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.vendorId == '" + vendor1Id + "')].reliability.reliabilityStatus")
                        .value("HIGH_RISK"));
        mockMvc.perform(get("/api/v1/vendors/reliability").header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/goods-receipts").header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.receiptId == '" + receiptId + "')]", hasSize(1)));

        mockMvc.perform(post("/api/v1/purchase-orders/" + poId + "/receive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReceivePurchaseOrderRequest("GRN-DUP",
                                "https://docs.vse.in/grn/dup.pdf", LocalDate.now(), null,
                                List.of(new ReceivePurchaseOrderItemRequest(poItemId, 1, 0,
                                        GoodsReceiptIssueTag.NONE))))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));

        // 8) Verify triple-guardrail PO against now-HIGH_RISK vendor1 and cancel cascade
        MvcResult triplePoRes = mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(null, vendor1Id,
                                LocalDate.now().plusDays(3),
                                List.of(new CreatePurchaseOrderItemRequest(productId, 50,
                                        new BigDecimal("1600.00"), new BigDecimal("1400.00")))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.riskyVendorOrder").value(true))
                .andReturn();
        UUID triplePoId = UUID.fromString(
                objectMapper.readTree(triplePoRes.getResponse().getContentAsString()).get("poId").asText());

        verify(governanceClient, atLeastOnce()).createApproval(any(InternalCreateApprovalRequest.class));
        verify(governanceClient, atLeastOnce()).createAlert(any(InternalCreateAlertRequest.class));

        mockMvc.perform(post("/api/v1/purchase-orders/" + triplePoId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CancelPurchaseOrderRequest("Risky vendor"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Risky vendor"));

        verify(governanceClient).cancelApprovalsByEntity(new InternalCancelApprovalsRequest(
                ApprovalEntityType.PURCHASE_ORDER, triplePoId, "PO Cancelled: Risky vendor"));
    }

    @Test
    @DisplayName("Persists 100% damaged GRN with usable_qty = 0 and skips inventory receive-stock call")
    void allDamagedGrnGeneratesZeroUsableQtyAndSkipsStockIncrement() throws Exception {
        String procToken = jwtTokenProvider.generateToken(procClerkId, "proc@victorysports.in",
                List.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        String storeToken = jwtTokenProvider.generateToken(storekeeperId, "store@victorysports.in",
                List.of(RoleCode.ROLE_STOREKEEPER));

        MvcResult vRes = mockMvc.perform(post("/api/v1/vendors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVendorRequest("All Damaged Test Vendor",
                                "09AABCV9999K1Z5", null, "9811055599", null, "Net 15 Days"))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID vendorId = UUID.fromString(
                objectMapper.readTree(vRes.getResponse().getContentAsString()).get("vendorId").asText());

        MvcResult poRes = mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(null, vendorId,
                                LocalDate.now().plusDays(2),
                                List.of(new CreatePurchaseOrderItemRequest(productId, 5,
                                        new BigDecimal("1400.00"), null))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andReturn();
        JsonNode poJson = objectMapper.readTree(poRes.getResponse().getContentAsString());
        UUID poId = UUID.fromString(poJson.get("poId").asText());
        UUID poItemId = UUID.fromString(poJson.get("items").get(0).get("poItemId").asText());

        MvcResult grnRes = mockMvc.perform(post("/api/v1/purchase-orders/" + poId + "/receive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ReceivePurchaseOrderRequest("GRN-ZERO-USE",
                                "https://docs.vse.in/grn/zero.pdf", LocalDate.now(), "All damaged",
                                List.of(new ReceivePurchaseOrderItemRequest(poItemId, 5, 5,
                                        GoodsReceiptIssueTag.DEFECTIVE))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delayDays").value(0))
                .andExpect(jsonPath("$.items[0].usableQty").value(0))
                .andReturn();

        UUID receiptId = UUID.fromString(
                objectMapper.readTree(grnRes.getResponse().getContentAsString()).get("receiptId").asText());
        GoodsReceiptEntity savedGrn = goodsReceiptRepository.findWithItemsByReceiptId(receiptId).orElseThrow();
        assertEquals(0, savedGrn.getItems().get(0).getUsableQty());
        verify(inventoryClient, never()).receiveStock(any());
        verify(governanceClient).createAlert(any(InternalCreateAlertRequest.class));
    }
}
