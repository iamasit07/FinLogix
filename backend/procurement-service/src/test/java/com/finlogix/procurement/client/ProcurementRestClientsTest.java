package com.finlogix.procurement.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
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
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DataAccessException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.UnauthorizedException;
import com.finlogix.common.exceptions.ValidationException;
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

class ProcurementRestClientsTest {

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
    @DisplayName("AuthPolicyClient calls GET /internal/v1/policy with X-Internal-Service-Key and translates errors")
    void authPolicyClientContractAndErrors() throws Exception {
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
        assertEquals(policyId, actual.policyId());
        assertEquals(new BigDecimal("50000.00"), actual.poApprovalLimit());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8021/internal/v1/policy"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"UNAUTHORIZED\",\"message\":\"Invalid service key\"}"));

        assertThrows(UnauthorizedException.class, client::getPolicy);
        server.verify();
    }

    @Test
    @DisplayName("InventoryClient calls single, batch, shortfalls, and receive-stock endpoints and translates errors")
    void inventoryClientContractAndErrors() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8022");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InventoryClient client = new InventoryClient(builder.build(), objectMapper);

        UUID productId = UUID.randomUUID();
        UUID poId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        InternalProductSummaryDto product = new InternalProductSummaryDto(productId, "SPT-BAT-KW01",
                "Kashmir Willow Bat", "Cricket", "PCS", 10, 15, 30, new BigDecimal("1400.00"),
                new BigDecimal("2400.00"), 0L, true);

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andRespond(withSuccess(objectMapper.writeValueAsString(product), MediaType.APPLICATION_JSON));
        assertEquals("SPT-BAT-KW01", client.getProduct(productId).skuCode());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/batch"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.productIds[0]").value(productId.toString()))
                .andRespond(withSuccess(objectMapper.writeValueAsString(List.of(product)), MediaType.APPLICATION_JSON));
        assertEquals(1, client.getProductsBatch(List.of(productId)).size());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/shortfalls"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andRespond(withSuccess(objectMapper.writeValueAsString(List.of(product)), MediaType.APPLICATION_JSON));
        assertEquals(1, client.getShortfalls().size());
        server.verify();
        server.reset();

        InternalStockMutationResponse mutationResp = new InternalStockMutationResponse(poId,
                List.of(new InternalStockMutationResultItemDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", 10,
                        25, 30, true)));
        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/receive-stock"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.poId").value(poId.toString()))
                .andExpect(jsonPath("$.actorId").value(actorId.toString()))
                .andExpect(jsonPath("$.items[0].quantity").value(15))
                .andRespond(withSuccess(objectMapper.writeValueAsString(mutationResp), MediaType.APPLICATION_JSON));
        InternalStockMutationResponse received = client.receiveStock(new InternalReceiveStockRequest(poId, actorId,
                List.of(new InternalStockMutationItemDto(productId, 15))));
        assertEquals(25, received.updatedProducts().get(0).newAvailableQty());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"RESOURCE_NOT_FOUND\",\"message\":\"Product not found\"}"));
        assertThrows(ResourceNotFoundException.class, () -> client.getProduct(productId));

        server.verify();
    }

    @Test
    @DisplayName("GovernanceClient calls approvals, cancel-by-entity, and alerts and translates 4xx/5xx errors")
    void governanceClientContractAndErrors() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8025");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GovernanceClient client = new GovernanceClient(builder.build(), objectMapper);

        UUID poId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        InternalApprovalResponse approvalResp = new InternalApprovalResponse(UUID.randomUUID(),
                ApprovalEntityType.PURCHASE_ORDER, poId, "PO-2026-001", ApprovalTriggerReason.RISKY_VENDOR,
                "HIGH_RISK Vendor", new BigDecimal("60000.00"), actorId, null, ApprovalStatus.PENDING, null,
                OffsetDateTime.now(), null);

        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/approvals"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.entityType").value("PURCHASE_ORDER"))
                .andExpect(jsonPath("$.triggerReason").value("RISKY_VENDOR"))
                .andRespond(withSuccess(objectMapper.writeValueAsString(approvalResp), MediaType.APPLICATION_JSON));

        InternalApprovalResponse createdApproval = client.createApproval(new InternalCreateApprovalRequest(
                ApprovalEntityType.PURCHASE_ORDER, poId, "PO-2026-001", ApprovalTriggerReason.RISKY_VENDOR,
                "HIGH_RISK Vendor", new BigDecimal("60000.00"), actorId));
        assertNotNull(createdApproval.approvalId());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/approvals/cancel-by-entity"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.cancelReason").value("PO Cancelled: Vendor closed"))
                .andRespond(withSuccess());

        client.cancelApprovalsByEntity(new InternalCancelApprovalsRequest(ApprovalEntityType.PURCHASE_ORDER, poId,
                "PO Cancelled: Vendor closed"));
        server.verify();
        server.reset();

        InternalAlertResponse alertResp = new InternalAlertResponse(UUID.randomUUID(), AlertType.PRICE_SPIKE_ALERT,
                UUID.randomUUID(), UUID.randomUUID(), poId, "Price Spike", "Message", new BigDecimal("1000.00"),
                new BigDecimal("1250.00"), AlertStatus.OPEN, null, OffsetDateTime.now());

        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/alerts"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.alertType").value("PRICE_SPIKE_ALERT"))
                .andRespond(withSuccess(objectMapper.writeValueAsString(alertResp), MediaType.APPLICATION_JSON));

        InternalAlertResponse createdAlert = client.createAlert(new InternalCreateAlertRequest(
                AlertType.PRICE_SPIKE_ALERT, UUID.randomUUID(), UUID.randomUUID(), poId, "Price Spike", "Message",
                new BigDecimal("1000.00"), new BigDecimal("1250.00"), false));
        assertEquals(AlertStatus.OPEN, createdAlert.status());
        server.verify();
        server.reset();

        // Error translations: 400 -> ValidationException, 422 -> BusinessRuleException, 500 -> DataAccessException
        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/alerts"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"VALIDATION_ERROR\",\"message\":\"Invalid alert\"}"));
        assertThrows(ValidationException.class, () -> client.createAlert(new InternalCreateAlertRequest(
                AlertType.PRICE_SPIKE_ALERT, null, null, poId, "T", "M", null, null, false)));
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/approvals"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"BUSINESS_RULE_VIOLATION\",\"message\":\"Rule violation\"}"));
        assertThrows(BusinessRuleException.class, () -> client.createApproval(new InternalCreateApprovalRequest(
                ApprovalEntityType.PURCHASE_ORDER, poId, "PO-1", ApprovalTriggerReason.PO_LIMIT_EXCEEDED, "Limit",
                BigDecimal.TEN, actorId)));
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8025/internal/v1/approvals/cancel-by-entity"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"INTERNAL_ERROR\",\"message\":\"DB down\"}"));
        assertThrows(DataAccessException.class, () -> client.cancelApprovalsByEntity(
                new InternalCancelApprovalsRequest(ApprovalEntityType.PURCHASE_ORDER, poId, "PO Cancelled: x")));

        server.verify();
    }
}
