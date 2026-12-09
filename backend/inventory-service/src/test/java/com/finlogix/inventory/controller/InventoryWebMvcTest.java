package com.finlogix.inventory.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalProductBatchRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.InternalServiceAuthInterceptor;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import com.finlogix.inventory.dto.AdjustStockRequest;
import com.finlogix.inventory.dto.CreateProductRequest;
import com.finlogix.inventory.dto.ProductResponse;
import com.finlogix.inventory.dto.UpdateProductRequest;
import com.finlogix.inventory.service.ProductService;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {ProductController.class, InternalInventoryController.class})
@Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class})
class InventoryWebMvcTest {

    private static final String INTERNAL_KEY = "finlogix-internal-dev-key-2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private ProductService productService;

    @Test
    @DisplayName("Enforces JWT, RBAC, and Sales Officer landedCost masking on public /api/v1/products endpoints")
    void enforcesPublicEndpointsAndRbac() throws Exception {
        UUID productId = UUID.randomUUID();
        ProductResponse masked = new ProductResponse(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", "SG",
                "Cricket", "SH", "PCS", 12, 15, 30, null, new BigDecimal("2450.00"), null, true, 0L, true,
                OffsetDateTime.now());
        ProductResponse unmasked = new ProductResponse(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", "SG",
                "Cricket", "SH", "PCS", 12, 15, 30, new BigDecimal("1450.00"), new BigDecimal("2450.00"),
                new BigDecimal("40.82"), true, 0L, true, OffsetDateTime.now());

        String salesToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));
        String storeToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "store@victorysports.in",
                List.of(RoleCode.ROLE_STOREKEEPER));
        String ownerToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));

        when(productService.getProducts(eq(false), eq(null), any(ActorContext.class))).thenAnswer(inv -> {
            ActorContext actor = inv.getArgument(2);
            return actor.hasRole(RoleCode.ROLE_SALES_OFFICER) ? List.of(masked) : List.of(unmasked);
        });
        when(productService.getShortfalls(any(ActorContext.class))).thenReturn(List.of(unmasked));
        when(productService.createProduct(any(CreateProductRequest.class), any(ActorContext.class)))
                .thenReturn(unmasked);
        when(productService.adjustStock(eq(productId), any(AdjustStockRequest.class), any(ActorContext.class)))
                .thenReturn(unmasked);

        mockMvc.perform(get("/api/v1/products").header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].landedCost").value(nullValue()))
                .andExpect(jsonPath("$[0].sellingPrice").value(2450.00));

        mockMvc.perform(get("/api/v1/products").header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].landedCost").value(1450.00));

        mockMvc.perform(get("/api/v1/products/shortfalls")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/products/shortfalls")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lowStock").value(true));

        CreateProductRequest createReq = new CreateProductRequest("SPT-BAT-KW01", "Kashmir Willow Bat", "SG",
                "Cricket", "SH", "PCS", 12, 15, 30, new BigDecimal("1450.00"), new BigDecimal("2450.00"));

        mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(productId.toString()));

        when(productService.updateProduct(eq(productId), any(UpdateProductRequest.class), any(ActorContext.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException("ProductEntity", productId));
        mockMvc.perform(put("/api/v1/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProductRequest("SPT-BAT-KW01", "Bat", "SG",
                                "Cricket", "SH", "PCS", 15, 30, new BigDecimal("1450.00"),
                                new BigDecimal("2450.00"), 0L))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("OPTIMISTIC_LOCK_CONFLICT"));

        mockMvc.perform(patch("/api/v1/products/" + productId + "/stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":5}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/products/" + productId + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Protects /internal/v1/products/** with X-Internal-Service-Key and maps domain errors")
    void protectsInternalEndpoints() throws Exception {
        UUID productId = UUID.randomUUID();
        InternalProductSummaryDto summary = new InternalProductSummaryDto(productId, "SPT-BAT-KW01",
                "Kashmir Willow Bat", "Cricket", "PCS", 12, 15, 30, new BigDecimal("1450.00"),
                new BigDecimal("2450.00"), 0L, true);
        InternalStockMutationResponse mutationResp = new InternalStockMutationResponse(UUID.randomUUID(),
                List.of(new InternalStockMutationResultItemDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", 12,
                        22, 30, true)));

        when(productService.getInternalProduct(productId)).thenReturn(summary);
        when(productService.getInternalProductsBatch(any(InternalProductBatchRequest.class)))
                .thenReturn(List.of(summary));
        when(productService.getInternalShortfalls()).thenReturn(List.of(summary));
        when(productService.receiveStock(any(InternalReceiveStockRequest.class))).thenReturn(mutationResp);
        when(productService.deductStock(any(InternalDeductStockRequest.class)))
                .thenThrow(new InsufficientStockException("Insufficient stock."));
        when(productService.updateSellingPrice(eq(productId), any(InternalUpdateSellingPriceRequest.class)))
                .thenReturn(summary);

        mockMvc.perform(get("/internal/v1/products/" + productId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/internal/v1/products/" + productId)
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, "bad-key"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/v1/products/" + productId)
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skuCode").value("SPT-BAT-KW01"));

        mockMvc.perform(post("/internal/v1/products/batch")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalProductBatchRequest(List.of(productId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(productId.toString()));

        mockMvc.perform(get("/internal/v1/products/shortfalls")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].availableQty").value(12));

        mockMvc.perform(post("/internal/v1/products/receive-stock")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalReceiveStockRequest(UUID.randomUUID(),
                                UUID.randomUUID(), List.of(new InternalStockMutationItemDto(productId, 10))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedProducts[0].newAvailableQty").value(22));

        mockMvc.perform(post("/internal/v1/products/deduct-stock")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InternalDeductStockRequest(UUID.randomUUID(),
                                UUID.randomUUID(), List.of(new InternalStockMutationItemDto(productId, 50))))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_STOCK"));

        mockMvc.perform(patch("/internal/v1/products/" + productId + "/selling-price")
                        .header(InternalServiceAuthInterceptor.HEADER_NAME, INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new InternalUpdateSellingPriceRequest(new BigDecimal("2600.00"), UUID.randomUUID()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sellingPrice").value(2450.00));
    }
}
