package com.finlogix.governance.client;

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
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GovernanceRestClientsTest {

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
    @DisplayName("ProcurementClient cascades decision and translates SelfApprovalForbiddenException")
    void procurementClientContract() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8023");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ProcurementClient client = new ProcurementClient(builder.build(), objectMapper);

        UUID poId = UUID.randomUUID();
        UUID reviewerId = UUID.randomUUID();
        InternalOrderDecisionResponse expected = new InternalOrderDecisionResponse(ApprovalEntityType.PURCHASE_ORDER,
                poId, "PO-2026-001", "APPROVED", reviewerId);

        server.expect(requestTo("http://127.0.0.1:8023/internal/v1/purchase-orders/" + poId + "/decision"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.decision").value("APPROVED"))
                .andRespond(withSuccess(objectMapper.writeValueAsString(expected), MediaType.APPLICATION_JSON));

        InternalOrderDecisionResponse actual = client.applyDecision(poId,
                new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, reviewerId, "OK"));
        assertEquals("APPROVED", actual.resultingStatus());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8023/internal/v1/purchase-orders/" + poId + "/decision"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"SELF_APPROVAL_FORBIDDEN\",\"message\":\"Self approval blocked\"}"));

        assertThrows(SelfApprovalForbiddenException.class, () -> client.applyDecision(poId,
                new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, reviewerId, "Self")));
        server.verify();
    }

    @Test
    @DisplayName("SalesClient cascades decision and translates missing order to ResourceNotFoundException")
    void salesClientContract() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8024");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SalesClient client = new SalesClient(builder.build(), objectMapper);

        UUID orderId = UUID.randomUUID();
        UUID reviewerId = UUID.randomUUID();
        InternalOrderDecisionResponse expected = new InternalOrderDecisionResponse(ApprovalEntityType.SALES_ORDER,
                orderId, "SO-2026-101", "REJECTED", null);

        server.expect(requestTo("http://127.0.0.1:8024/internal/v1/sales-orders/" + orderId + "/decision"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.decision").value("REJECTED"))
                .andRespond(withSuccess(objectMapper.writeValueAsString(expected), MediaType.APPLICATION_JSON));

        InternalOrderDecisionResponse actual = client.applyDecision(orderId,
                new InternalOrderDecisionRequest(ApprovalStatus.REJECTED, reviewerId, "Cap exceeded"));
        assertEquals("REJECTED", actual.resultingStatus());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8024/internal/v1/sales-orders/" + orderId + "/decision"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"RESOURCE_NOT_FOUND\",\"message\":\"Order missing\"}"));

        assertThrows(ResourceNotFoundException.class, () -> client.applyDecision(orderId,
                new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, reviewerId, "OK")));
        server.verify();
    }

    @Test
    @DisplayName("InventoryClient executes GET product, PATCH selling-price, and translates validation errors")
    void inventoryClientContract() throws Exception {
        RestClient.Builder builder = newBuilder("http://127.0.0.1:8022");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InventoryClient client = new InventoryClient(builder.build(), objectMapper);

        UUID productId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        InternalProductSummaryDto product = new InternalProductSummaryDto(productId, "SPT-BAT-KW01",
                "Kashmir Willow Bat", "Cricket", "PCS", 20, 10, 15, new BigDecimal("1400.00"),
                new BigDecimal("2000.00"), 1L, true);

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/" + productId))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andRespond(withSuccess(objectMapper.writeValueAsString(product), MediaType.APPLICATION_JSON));

        InternalProductSummaryDto fetched = client.getProduct(productId);
        assertEquals("SPT-BAT-KW01", fetched.skuCode());
        server.verify();
        server.reset();

        InternalProductSummaryDto repriced = new InternalProductSummaryDto(productId, "SPT-BAT-KW01",
                "Kashmir Willow Bat", "Cricket", "PCS", 20, 10, 15, new BigDecimal("1400.00"),
                new BigDecimal("2650.00"), 2L, true);
        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/" + productId + "/selling-price"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(header(InternalServiceAuthInterceptor.HEADER_NAME, SERVICE_KEY))
                .andExpect(jsonPath("$.newSellingPrice").value(2650.00))
                .andRespond(withSuccess(objectMapper.writeValueAsString(repriced), MediaType.APPLICATION_JSON));

        InternalProductSummaryDto updated = client.updateSellingPrice(productId,
                new InternalUpdateSellingPriceRequest(new BigDecimal("2650.00"), actorId));
        assertEquals(new BigDecimal("2650.00"), updated.sellingPrice());
        server.verify();
        server.reset();

        server.expect(requestTo("http://127.0.0.1:8022/internal/v1/products/" + productId + "/selling-price"))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":\"VALIDATION_ERROR\",\"message\":\"Price must be positive\"}"));

        assertThrows(ValidationException.class, () -> client.updateSellingPrice(productId,
                new InternalUpdateSellingPriceRequest(new BigDecimal("10.00"), actorId)));
        server.verify();
    }
}
