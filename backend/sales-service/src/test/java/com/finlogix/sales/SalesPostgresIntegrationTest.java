package com.finlogix.sales;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.DeliveryMode;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.sales.client.AuthPolicyClient;
import com.finlogix.sales.client.GovernanceClient;
import com.finlogix.sales.client.InventoryClient;
import com.finlogix.sales.dto.CreateCustomerRequest;
import com.finlogix.sales.dto.CreateSalesOrderItemRequest;
import com.finlogix.sales.dto.CreateSalesOrderRequest;
import com.finlogix.sales.entity.SalesOrderEntity;
import com.finlogix.sales.repository.SalesOrderRepository;
import java.math.BigDecimal;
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
class SalesPostgresIntegrationTest {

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
    private SalesOrderRepository salesOrderRepository;

    @MockitoBean
    private AuthPolicyClient authPolicyClient;

    @MockitoBean
    private InventoryClient inventoryClient;

    @MockitoBean
    private GovernanceClient governanceClient;

    private UUID ownerId;
    private UUID salesId;
    private UUID productId;
    private String ownerToken;
    private String salesToken;

    @BeforeEach
    void setUp() {
        ownerId = UUID.randomUUID();
        salesId = UUID.randomUUID();
        productId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                ownerId, "Owner IT", "owner-sales-it-" + ownerId + "@victorysports.in", "9811045291", "hash");
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                salesId, "Sales IT", "sales-it-" + salesId + "@victorysports.in", "9811045292", "hash");

        jdbcTemplate.update(
                "INSERT INTO products (product_id, sku_code, product_name, brand, sport_category, available_qty, safety_buffer, reorder_point, landed_cost, selling_price, is_active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, TRUE)",
                productId, "IT-BAT-" + productId.toString().substring(0, 8), "IT Willow Bat", "SG", "Cricket", 50,
                10, 20, new BigDecimal("1400.00"), new BigDecimal("2000.00"));

        ownerToken = jwtTokenProvider.generateToken(ownerId, "owner-sales-it@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
        salesToken = jwtTokenProvider.generateToken(salesId, "sales-it@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));

        when(authPolicyClient.getPolicy()).thenReturn(new InternalPolicySnapshotDto(UUID.randomUUID(),
                "Victory Sports Emporium", "09AABCV4821M1Z5", "INR", new BigDecimal("50000.00"),
                new BigDecimal("5.00"), new BigDecimal("10.00"), new BigDecimal("15.00"), new BigDecimal("5.00"),
                new BigDecimal("80.00"), ownerId, OffsetDateTime.now()));
        when(inventoryClient.getProductsBatch(any())).thenReturn(List.of(new InternalProductSummaryDto(productId,
                "IT-BAT-01", "IT Willow Bat", "Cricket", "PCS", 50, 10, 20, new BigDecimal("1400.00"),
                new BigDecimal("2000.00"), 0L, true)));
        when(governanceClient.createApproval(any(InternalCreateApprovalRequest.class)))
                .thenAnswer(inv -> {
                    InternalCreateApprovalRequest req = inv.getArgument(0);
                    return new InternalApprovalResponse(UUID.randomUUID(), req.entityType(), req.entityId(),
                            req.displayRef(), req.triggerReason(), req.thresholdText(), req.amountValue(),
                            req.requestedBy(), null, ApprovalStatus.PENDING, null, OffsetDateTime.now(), null);
                });
    }

    @Test
    @DisplayName("Validates schema generated columns (net_payable, line_total) and open customer exposure query against finlogix_test")
    void verifiesGeneratedColumnsAndExposureCalculationInPostgres() throws Exception {
        MvcResult custRes = mockMvc.perform(post("/api/v1/customers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCustomerRequest(CustomerType.B2B,
                                "Premier Sports Academy", "Coach", "9811088801", "Delhi", "07AABCP1234K1Z5",
                                new BigDecimal("20000.00")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creditLimit").value(20000.00))
                .andReturn();
        UUID customerId = UUID.fromString(
                objectMapper.readTree(custRes.getResponse().getContentAsString()).get("customerId").asText());

        // Duplicate GSTIN rejected via JPA/Postgres
        mockMvc.perform(post("/api/v1/customers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCustomerRequest(CustomerType.B2B,
                                "Another Club", "Coach", "9811088802", "Delhi", "07AABCP1234K1Z5",
                                BigDecimal.ZERO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"));

        // Order 1: 5 * 2000 = 10000.00, 5% = 500.00, +300 delivery => DB net_payable = 9800.00, line_total = 10000.00
        MvcResult so1Res = mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(null, customerId,
                                new BigDecimal("5.00"), DeliveryMode.LOCAL_DELIVERY, new BigDecimal("300.00"),
                                List.of(new CreateSalesOrderItemRequest(productId, 5, null))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AUTO_APPROVED"))
                .andExpect(jsonPath("$.netPayable").value(9800.00))
                .andExpect(jsonPath("$.items[0].lineTotal").value(10000.00))
                .andReturn();
        UUID so1Id = UUID.fromString(
                objectMapper.readTree(so1Res.getResponse().getContentAsString()).get("orderId").asText());

        SalesOrderEntity savedSo1 = salesOrderRepository.findWithItemsByOrderId(so1Id).orElseThrow();
        assertEquals(new BigDecimal("9800.00"), savedSo1.getNetPayable());
        assertEquals(new BigDecimal("10000.00"), savedSo1.getItems().get(0).getLineTotal());
        assertEquals(new BigDecimal("9800.00"), salesOrderRepository.calculateOpenCustomerExposure(customerId));

        // Order 2: 5 * 2000 = 10000.00, 10% = 1000.00 => 9000.00 PENDING_APPROVAL => exposure = 18800.00
        MvcResult so2Res = mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(null, customerId,
                                new BigDecimal("10.00"), DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                                List.of(new CreateSalesOrderItemRequest(productId, 5, null))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.netPayable").value(9000.00))
                .andReturn();
        JsonNode so2Json = objectMapper.readTree(so2Res.getResponse().getContentAsString());
        UUID so2Id = UUID.fromString(so2Json.get("orderId").asText());

        assertEquals(new BigDecimal("18800.00"), salesOrderRepository.calculateOpenCustomerExposure(customerId));

        // Order 3 for 2000.00 -> 18800 + 2000 = 20800 > 20000 -> 422 CREDIT_LIMIT_EXCEEDED
        mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(null, customerId,
                                BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                                List.of(new CreateSalesOrderItemRequest(productId, 1, null))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("CREDIT_LIMIT_EXCEEDED"));

        // Complete SO1 (COMPLETED -> excluded from open exposure) & Reject SO2 (REJECTED -> excluded)
        when(inventoryClient.deductStock(any())).thenReturn(new InternalStockMutationResponse(so1Id,
                List.of(new InternalStockMutationResultItemDto(productId, "IT-BAT-01", "IT Willow Bat", 50, 45, 20,
                        false))));
        mockMvc.perform(post("/api/v1/sales-orders/" + so1Id + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // SO2 rejected via internal callback -> open exposure drops back to 0.00
        mockMvc.perform(post("/internal/v1/sales-orders/" + so2Id + "/decision")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InternalOrderDecisionRequest(ApprovalStatus.REJECTED, ownerId, "Declined"))))
                .andExpect(status().isOk());

        assertEquals(new BigDecimal("0.00"), salesOrderRepository.calculateOpenCustomerExposure(customerId));
    }
}
