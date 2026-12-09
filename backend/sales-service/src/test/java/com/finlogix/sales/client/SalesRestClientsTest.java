package com.finlogix.sales.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.exceptions.UnauthorizedException;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SalesRestClientsTest {

    private static final String SERVICE_KEY = "finlogix-internal-dev-key-2026";

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    private RestClient.Builder newBuilder(String baseUrl) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY);
    }

    @Test
    @DisplayName("AuthPolicyClient calls GET /internal/v1/policy with X-Internal-Service-Key")
    void authPolicyClientContract() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8021");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AuthPolicyClient client = new AuthPolicyClient(builder.build(), objectMapper);

        UUID policyId = UUID.randomUUID();
        InternalPolicySnapshotDto expected = new InternalPolicySnapshotDto(policyId, "Victory Sports Emporium",
                "09AABCV4821M1Z5", "INR", new BigDecimal("50000.00"), new BigDecimal("5.00"),
                new BigDecimal("10.00"), new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"),
                UUID.randomUUID(), OffsetDateTime.now());

        server.expect(requestTo("http://127.0.0.1:8021/internal/v1/policy"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andRespond(withSuccess(objectMapper.writeValueAsString(expected), MediaType.APPLICATION_JSON));

        InternalPolicySnapshotDto actual = client.getPolicy();
        assertEquals(new BigDecimal("5.00"), actual.maxDiscountPct());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8021/internal/v1/policy"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"UNAUTHORIZED\",\"message\":\"Bad key\"}"));

        assertThrows(UnauthorizedException.class, client::getPolicy);
        server.verify();
    }

    @Test
    @DisplayName("InventoryClient verifies batch lookup, stock deduction, and INSUFFICIENT_STOCK error translation")
    void inventoryClientContract() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8022");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InventoryClient client = new InventoryClient(builder.build(), objectMapper);

        UUID productId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        InternalProductSummaryDto summary = new InternalProductSummaryDto(productId, "SPT-BAT-KW01",
                "Kashmir Willow Bat", "Cricket", "PCS", 25, 10, 20, new BigDecimal("1400.00"),
                new BigDecimal("2000.00"), 1L, true);

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/batch"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.productIds[0]").value(productId.toString()))
                .andRespond(withSuccess(objectMapper.writeValueAsString(List.of(summary)), MediaType.APPLICATION_JSON));

        List<InternalProductSummaryDto> batch = client.getProductsBatch(List.of(productId));
        assertEquals(1, batch.size());
        server.verify();
        server.reset();

        InternalStockMutationResponse mutationResp = new InternalStockMutationResponse(orderId,
                List.of(new InternalStockMutationResultItemDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", 25, 15,
                        20, true)));
        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/deduct-stock"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.items[0].quantity").value(10))
                .andRespond(withSuccess(objectMapper.writeValueAsString(mutationResp), MediaType.APPLICATION_JSON));

        InternalStockMutationResponse actual = client.deductStock(new InternalDeductStockRequest(orderId, actorId,
                List.of(new InternalStockMutationItemDto(productId, 10))));
        assertEquals(15, actual.updatedProducts().get(0).newAvailableQty());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/deduct-stock"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"INSUFFICIENT_STOCK\",\"message\":\"Short stock\"}"));

        assertThrows(InsufficientStockException.class,
                () -> client.deductStock(new InternalDeductStockRequest(orderId, actorId,
                        List.of(new InternalStockMutationItemDto(productId, 999)))));
        server.verify();
    }

    @Test
    @DisplayName("GovernanceClient calls approvals, cancel-by-entity, and alerts endpoints cleanly")
    void governanceClientContract() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8025");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GovernanceClient client = new GovernanceClient(builder.build(), objectMapper);

        UUID orderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        InternalApprovalResponse approvalResp = new InternalApprovalResponse(UUID.randomUUID(),
                ApprovalEntityType.SALES_ORDER, orderId, "SO-2026-101", ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED,
                "Discount 10.00% > 5.00% Max Cap", new BigDecimal("18000.00"), actorId, null, ApprovalStatus.PENDING,
                null, OffsetDateTime.now(), null);

        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/approvals"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.entityType").value("SALES_ORDER"))
                .andRespond(withSuccess(objectMapper.writeValueAsString(approvalResp), MediaType.APPLICATION_JSON));

        InternalApprovalResponse createdApproval = client.createApproval(new InternalCreateApprovalRequest(
                ApprovalEntityType.SALES_ORDER, orderId, "SO-2026-101",
                ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED, "Discount 10.00% > 5.00% Max Cap",
                new BigDecimal("18000.00"), actorId));
        assertEquals(ApprovalStatus.PENDING, createdApproval.status());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/approvals/cancel-by-entity"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.cancelReason").value("SO Cancelled"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.cancelApprovalsByEntity(
                new InternalCancelApprovalsRequest(ApprovalEntityType.SALES_ORDER, orderId, "SO Cancelled"));
        server.verify();
        server.reset();

        InternalAlertResponse alertResp = new InternalAlertResponse(UUID.randomUUID(), AlertType.LOW_STOCK_ALERT,
                productId, null, orderId, "Low Stock", "Below reorder point", new BigDecimal("20.00"),
                new BigDecimal("15.00"), AlertStatus.OPEN, null, OffsetDateTime.now());
        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/alerts"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.deduplicateOpenByProduct").value(true))
                .andRespond(withSuccess(objectMapper.writeValueAsString(alertResp), MediaType.APPLICATION_JSON));

        InternalAlertResponse createdAlert = client.createAlert(new InternalCreateAlertRequest(
                AlertType.LOW_STOCK_ALERT, productId, null, orderId, "Low Stock", "Below reorder point",
                new BigDecimal("20.00"), new BigDecimal("15.00"), true));
        assertEquals(AlertType.LOW_STOCK_ALERT, createdAlert.alertType());
        server.verify();
    }
}
