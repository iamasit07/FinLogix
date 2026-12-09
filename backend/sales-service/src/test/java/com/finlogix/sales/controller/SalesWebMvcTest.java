package com.finlogix.sales.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.DeliveryMode;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.SalesOrderStatus;
import com.finlogix.common.exceptions.CreditLimitExceededException;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import com.finlogix.sales.dto.CreateCustomerRequest;
import com.finlogix.sales.dto.CreateSalesOrderItemRequest;
import com.finlogix.sales.dto.CreateSalesOrderRequest;
import com.finlogix.sales.dto.CustomerResponse;
import com.finlogix.sales.dto.SalesOrderResponse;
import com.finlogix.sales.service.CustomerService;
import com.finlogix.sales.service.SalesService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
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

@WebMvcTest(controllers = {CustomerController.class, SalesOrderController.class, InternalSalesController.class})
@Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class})
class SalesWebMvcTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private CustomerService customerService;

    @MockitoBean
    private SalesService salesService;

    @Test
    @DisplayName("Enforces JWT, @RequireRoles, ActorContext identity isolation, and GlobalExceptionHandler")
    void enforcesJwtRbacAndExceptionMappings() throws Exception {
        UUID salesActorId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        String storeToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "store@victorysports.in",
                List.of(RoleCode.ROLE_STOREKEEPER));
        String accountantToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "acct@victorysports.in",
                List.of(RoleCode.ROLE_ACCOUNTANT));
        String salesToken = jwtTokenProvider.generateToken(salesActorId, "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));
        String ownerToken = jwtTokenProvider.generateToken(ownerId, "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));

        CustomerResponse customer = new CustomerResponse(customerId, CustomerType.B2B, "Apex Club", "Coach",
                "9811011101", "Delhi", "07AABCA1234K1Z5", new BigDecimal("50000.00"), CustomerStatus.ACTIVE,
                OffsetDateTime.now());
        when(customerService.getCustomers(true, null)).thenReturn(List.of(customer));
        when(customerService.createCustomer(any(CreateCustomerRequest.class), any(ActorContext.class)))
                .thenReturn(customer);

        SalesOrderResponse orderResp = new SalesOrderResponse(orderId, "SO-2026-101", customerId, salesActorId, null,
                new BigDecimal("10000.00"), BigDecimal.ZERO, BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                new BigDecimal("10000.00"), SalesOrderStatus.AUTO_APPROVED, OffsetDateTime.now(), List.of());
        when(salesService.createSalesOrder(any(CreateSalesOrderRequest.class), any(ActorContext.class)))
                .thenReturn(orderResp);

        mockMvc.perform(get("/api/v1/customers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/customers").header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/customers").header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].companyName").value("Apex Club"));

        mockMvc.perform(post("/api/v1/customers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCustomerRequest(CustomerType.B2B,
                                "Apex Club", "Coach", "9811011101", "Delhi", "07AABCA1234K1Z5",
                                new BigDecimal("50000.00")))))
                .andExpect(status().isCreated());

        // Accountant cannot complete a sale (@RequireRoles OWNER or SALES_OFFICER)
        mockMvc.perform(post("/api/v1/sales-orders/" + orderId + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(null, customerId,
                                BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                                List.of(new CreateSalesOrderItemRequest(UUID.randomUUID(), 2, null))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdBy").value(salesActorId.toString()));

        verify(salesService).createSalesOrder(any(CreateSalesOrderRequest.class),
                eq(new ActorContext(salesActorId, "sales@victorysports.in",
                        java.util.Set.of(RoleCode.ROLE_SALES_OFFICER))));

        // CreditLimitExceededException -> 422 UNPROCESSABLE_ENTITY, InsufficientStockException -> 409 CONFLICT
        when(salesService.createSalesOrder(any(CreateSalesOrderRequest.class), any(ActorContext.class)))
                .thenThrow(new CreditLimitExceededException("Credit overrun"));
        mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSalesOrderRequest(null, customerId,
                                BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                                List.of(new CreateSalesOrderItemRequest(UUID.randomUUID(), 2, null))))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("CREDIT_LIMIT_EXCEEDED"));

        when(salesService.completeSalesOrder(eq(orderId), any(ActorContext.class)))
                .thenThrow(new InsufficientStockException("Out of stock"));
        mockMvc.perform(post("/api/v1/sales-orders/" + orderId + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_STOCK"));
    }

    @Test
    @DisplayName("Protects /internal/v1/sales-orders/{orderId}/decision with X-Internal-Service-Key")
    void enforcesInternalServiceKey() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID reviewerId = UUID.randomUUID();
        InternalOrderDecisionRequest req = new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, reviewerId,
                "Approved");
        when(salesService.applyApprovalDecision(eq(orderId), eq(req))).thenReturn(new InternalOrderDecisionResponse(
                ApprovalEntityType.SALES_ORDER, orderId, "SO-2026-101", "APPROVED", reviewerId));

        mockMvc.perform(post("/internal/v1/sales-orders/" + orderId + "/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/v1/sales-orders/" + orderId + "/decision")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "wrong-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/v1/sales-orders/" + orderId + "/decision")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultingStatus").value("APPROVED"));
    }
}
