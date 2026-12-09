package com.finlogix.procurement.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.GoodsReceiptIssueTag;
import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import com.finlogix.procurement.dto.CancelPurchaseOrderRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderRequest;
import com.finlogix.procurement.dto.CreateVendorRequest;
import com.finlogix.procurement.dto.GoodsReceiptResponse;
import com.finlogix.procurement.dto.PurchaseOrderResponse;
import com.finlogix.procurement.dto.ReceivePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.ReceivePurchaseOrderRequest;
import com.finlogix.procurement.dto.UpsertVendorQuoteRequest;
import com.finlogix.procurement.dto.VendorComparisonOptionDto;
import com.finlogix.procurement.dto.VendorProductQuoteResponse;
import com.finlogix.procurement.dto.VendorResponse;
import com.finlogix.procurement.service.InventoryShortfallService;
import com.finlogix.procurement.service.ProcurementService;
import com.finlogix.procurement.service.VendorProductQuoteService;
import com.finlogix.procurement.service.VendorService;
import java.math.BigDecimal;
import java.time.LocalDate;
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

@WebMvcTest(controllers = {VendorController.class, ShortfallComparisonController.class, PurchaseOrderController.class,
        GoodsReceiptController.class, InternalProcurementController.class})
@Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class})
class ProcurementWebMvcTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private VendorService vendorService;

    @MockitoBean
    private VendorProductQuoteService quoteService;

    @MockitoBean
    private InventoryShortfallService shortfallService;

    @MockitoBean
    private ProcurementService procurementService;

    @Test
    @DisplayName("Enforces JWT & RBAC across vendors, quotes, and vendor-comparison endpoints")
    void enforcesVendorAndComparisonRbac() throws Exception {
        UUID vendorId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID procId = UUID.randomUUID();

        String salesToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));
        String procToken = jwtTokenProvider.generateToken(procId, "proc@victorysports.in",
                List.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        String ownerToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));

        VendorResponse vendor = new VendorResponse(vendorId, "SG Sports India", "09AABCS1234K1Z5", "Amit",
                "9811055501", null, "Net 15 Days", true, OffsetDateTime.now(), null);
        when(vendorService.getVendors(true)).thenReturn(List.of(vendor));
        when(vendorService.createVendor(any(CreateVendorRequest.class), any(ActorContext.class))).thenReturn(vendor);
        when(vendorService.deactivateVendor(eq(vendorId), any(ActorContext.class))).thenReturn(vendor);
        when(quoteService.upsertQuote(eq(vendorId), any(UpsertVendorQuoteRequest.class), any(ActorContext.class)))
                .thenReturn(new VendorProductQuoteResponse(UUID.randomUUID(), vendorId, productId,
                        new BigDecimal("1400.00"), 3, OffsetDateTime.now()));
        when(shortfallService.getVendorComparisonForProduct(productId)).thenReturn(List.of(
                new VendorComparisonOptionDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", vendorId,
                        "SG Sports India", new BigDecimal("1400.00"), 3, new BigDecimal("100.00"),
                        BigDecimal.ZERO, BigDecimal.ZERO, ReliabilityStatus.NEW_VENDOR, new BigDecimal("1400.00"),
                        true, false)));

        mockMvc.perform(get("/api/v1/vendors")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/vendors").header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/products/" + productId + "/vendor-comparison")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/vendors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateVendorRequest("SG Sports India",
                                "09AABCS1234K1Z5", "Amit", "9811055501", null, null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vendorId").value(vendorId.toString()));

        verify(vendorService).createVendor(any(CreateVendorRequest.class),
                eq(new ActorContext(procId, "proc@victorysports.in", Set.of(RoleCode.ROLE_PROCUREMENT_CLERK))));

        mockMvc.perform(patch("/api/v1/vendors/" + vendorId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/vendors/" + vendorId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/vendors/" + vendorId + "/quotes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpsertVendorQuoteRequest(null, productId, new BigDecimal("1400.00"), 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotedUnitPrice").value(1400.00));

        mockMvc.perform(get("/api/v1/products/" + productId + "/vendor-comparison")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recommended").value(true));
    }

    @Test
    @DisplayName("Enforces RBAC on PO & GRN endpoints and X-Internal-Service-Key on internal decision callback")
    void enforcesPoGrnAndInternalCallback() throws Exception {
        UUID poId = UUID.randomUUID();
        UUID vendorId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID procId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        String procToken = jwtTokenProvider.generateToken(procId, "proc@victorysports.in",
                List.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        String storeToken = jwtTokenProvider.generateToken(storeId, "store@victorysports.in",
                List.of(RoleCode.ROLE_STOREKEEPER));

        PurchaseOrderResponse poResp = new PurchaseOrderResponse(poId, "PO-2026-001", vendorId, procId, null,
                PurchaseOrderStatus.APPROVED, new BigDecimal("14000.00"), LocalDate.now().plusDays(3), false, null,
                OffsetDateTime.now(), List.of());
        GoodsReceiptResponse grnResp = new GoodsReceiptResponse(UUID.randomUUID(), poId, storeId, "GRN-001",
                "https://docs.vse.in/grn/001.pdf", LocalDate.now(), 0, null, OffsetDateTime.now(), List.of());

        when(procurementService.createPurchaseOrder(any(CreatePurchaseOrderRequest.class), any(ActorContext.class)))
                .thenReturn(poResp);
        when(procurementService.cancelPurchaseOrder(eq(poId), any(CancelPurchaseOrderRequest.class),
                any(ActorContext.class))).thenReturn(poResp);
        when(procurementService.receivePurchaseOrder(eq(poId), any(ReceivePurchaseOrderRequest.class),
                any(ActorContext.class))).thenReturn(grnResp);

        String createPoJson = objectMapper.writeValueAsString(new CreatePurchaseOrderRequest(null, vendorId,
                LocalDate.now().plusDays(3),
                List.of(new CreatePurchaseOrderItemRequest(productId, 10, new BigDecimal("1400.00"), null))));

        mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPoJson))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPoJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.poNumber").value("PO-2026-001"));

        String grnJson = objectMapper.writeValueAsString(new ReceivePurchaseOrderRequest("GRN-001",
                "https://docs.vse.in/grn/001.pdf", LocalDate.now(), null,
                List.of(new ReceivePurchaseOrderItemRequest(UUID.randomUUID(), 10, 0, GoodsReceiptIssueTag.NONE))));

        mockMvc.perform(post("/api/v1/purchase-orders/" + poId + "/receive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(grnJson))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/purchase-orders/" + poId + "/receive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(grnJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptRefNumber").value("GRN-001"));

        mockMvc.perform(post("/api/v1/purchase-orders/" + poId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancelReason\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // Internal decision endpoint
        UUID ownerId = UUID.randomUUID();
        String decisionJson = objectMapper.writeValueAsString(
                new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, ownerId, "Approved"));

        mockMvc.perform(post("/internal/v1/purchase-orders/" + poId + "/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(decisionJson))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/v1/purchase-orders/" + poId + "/decision")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "wrong-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(decisionJson))
                .andExpect(status().isUnauthorized());

        when(procurementService.applyApprovalDecision(eq(poId), any(InternalOrderDecisionRequest.class)))
                .thenReturn(new InternalOrderDecisionResponse(ApprovalEntityType.PURCHASE_ORDER, poId, "PO-2026-001",
                        "APPROVED", ownerId));

        mockMvc.perform(post("/internal/v1/purchase-orders/" + poId + "/decision")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(decisionJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultingStatus").value("APPROVED"));

        when(procurementService.applyApprovalDecision(eq(poId), any(InternalOrderDecisionRequest.class)))
                .thenThrow(new SelfApprovalForbiddenException("Maker != Checker violation."));
        mockMvc.perform(post("/internal/v1/purchase-orders/" + poId + "/decision")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(decisionJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("SELF_APPROVAL_FORBIDDEN"));
    }
}
