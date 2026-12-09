package com.finlogix.analytics.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finlogix.analytics.dto.AnalyticsSummaryDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.service.AnalyticsService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.JwtTokenProvider;
import com.finlogix.common.web.FinLogixCommonConfig;
import com.finlogix.common.web.FinLogixWebMvcConfigurer;
import com.finlogix.common.web.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AnalyticsController.class)
@Import({FinLogixCommonConfig.class, FinLogixWebMvcConfigurer.class, GlobalExceptionHandler.class})
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private AnalyticsService analyticsService;

    @Test
    @DisplayName("Enforces JWT (401), executive RBAC (403), 404 for unknown SKU, and returns summary + RFC-4180 CSV headers")
    void enforcesAuthRbacHeadersAndErrorMappings() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID accountantId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID missingProductId = UUID.randomUUID();

        String salesToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "sales@victorysports.in",
                List.of(RoleCode.ROLE_SALES_OFFICER));
        String storeToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "store@victorysports.in",
                List.of(RoleCode.ROLE_STOREKEEPER));
        String procToken = jwtTokenProvider.generateToken(UUID.randomUUID(), "proc@victorysports.in",
                List.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        String accountantToken = jwtTokenProvider.generateToken(accountantId, "acct@victorysports.in",
                List.of(RoleCode.ROLE_ACCOUNTANT));
        String ownerToken = jwtTokenProvider.generateToken(ownerId, "owner@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));

        AnalyticsSummaryDto summary = new AnalyticsSummaryDto(new BigDecimal("10000.00"), new BigDecimal("15000.00"),
                new BigDecimal("5000.00"), new BigDecimal("33.33"), new BigDecimal("250.00"),
                new BigDecimal("30000.00"), new BigDecimal("1000.00"), new BigDecimal("5000.00"), 2L, 1L, 1L, 1L,
                List.of(), List.of(), List.of(), List.of());
        when(analyticsService.getAnalyticsSummary(any(ActorContext.class))).thenReturn(summary);
        when(analyticsService.getSkuTraceability(eq(productId), any(ActorContext.class)))
                .thenReturn(new SkuTraceabilityDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", "SG", "Cricket",
                        "SH", "PCS", 10, 5, 20, new BigDecimal("1000.00"), new BigDecimal("1500.00"),
                        new BigDecimal("33.33"), new BigDecimal("10000.00"), true, true, List.of(), List.of(),
                        List.of()));
        when(analyticsService.getSkuTraceability(eq(missingProductId), any(ActorContext.class)))
                .thenThrow(new ResourceNotFoundException("Product not found"));
        when(analyticsService.exportSkuUnitEconomicsCsv(any(ActorContext.class))).thenReturn(
                "SKU,Product Description,Sport Category,Available Units,Landed Cost (INR),Catalog Price (INR),Unit Margin (%),Locked Capital (INR)\r\n"
                        + "SPT-BAT-KW01,Kashmir Willow Bat,Cricket,10,1000.00,1500.00,33.33,10000.00");

        mockMvc.perform(get("/api/v1/analytics/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/summary").header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/analytics/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + storeToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/analytics/export/csv").header(HttpHeaders.AUTHORIZATION, "Bearer " + procToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/analytics/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLandedValue").value(10000.00))
                .andExpect(jsonPath("$.portfolioMarginPct").value(33.33));

        mockMvc.perform(get("/api/v1/analytics/products/" + productId + "/traceability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skuCode").value("SPT-BAT-KW01"));

        mockMvc.perform(get("/api/v1/analytics/products/" + missingProductId + "/traceability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/analytics/export/csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("finlogix-sku-unit-economics.csv")))
                .andExpect(content().string(containsString("SPT-BAT-KW01,Kashmir Willow Bat,Cricket,10,1000.00")));
    }
}
