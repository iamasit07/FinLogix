package com.finlogix.analytics.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.finlogix.analytics.dto.AnalyticsSummaryDto;
import com.finlogix.analytics.dto.CategoryValuationDto;
import com.finlogix.analytics.dto.CustomerCreditAuditDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.dto.SkuUnitEconomicsDto;
import com.finlogix.analytics.dto.VendorSpendDto;
import com.finlogix.analytics.repository.AnalyticsRepository;
import com.finlogix.analytics.service.impl.AnalyticsServiceImpl;
import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private AnalyticsRepository analyticsRepository;

    private AnalyticsService analyticsService;

    private ActorContext ownerActor;
    private ActorContext accountantActor;
    private ActorContext clerkActor;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsServiceImpl(analyticsRepository);
        ownerActor = new ActorContext(UUID.randomUUID(), "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        accountantActor = new ActorContext(UUID.randomUUID(), "acct@victorysports.in",
                Set.of(RoleCode.ROLE_ACCOUNTANT));
        clerkActor = new ActorContext(UUID.randomUUID(), "clerk@victorysports.in",
                Set.of(RoleCode.ROLE_PROCUREMENT_CLERK));
    }

    @Test
    @DisplayName("Empty catalog and zero denominators yield 0.00 safely without ArithmeticException")
    void zeroDivisionGuardsWorkAcrossAllMetrics() {
        when(analyticsRepository.findCategoryValuations()).thenReturn(List.of());
        when(analyticsRepository.findSkuUnitEconomics()).thenReturn(List.of());
        when(analyticsRepository.findVendorSpendBreakdown()).thenReturn(List.of(new VendorSpendDto(UUID.randomUUID(),
                "Zero Spend Vendor", true, 0L, BigDecimal.ZERO, BigDecimal.ZERO, 0L, new BigDecimal("100.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, ReliabilityStatus.NEW_VENDOR)));
        when(analyticsRepository.findCustomerCreditAudits())
                .thenReturn(List.of(new CustomerCreditAuditDto(UUID.randomUUID(), "Zero Credit Club",
                        CustomerType.B2B, CustomerStatus.ACTIVE, BigDecimal.ZERO, new BigDecimal("500.00"),
                        new BigDecimal("-500.00"), BigDecimal.ZERO, BigDecimal.ZERO, 1L)));
        when(analyticsRepository.calculateDiscountLeakage()).thenReturn(BigDecimal.ZERO);

        AnalyticsSummaryDto emptySummary = analyticsService.getAnalyticsSummary(accountantActor);
        assertEquals(new BigDecimal("0.00"), emptySummary.totalLandedValue());
        assertEquals(new BigDecimal("0.00"), emptySummary.totalCatalogValue());
        assertEquals(new BigDecimal("0.00"), emptySummary.embeddedProfit());
        assertEquals(new BigDecimal("0.00"), emptySummary.portfolioMarginPct());
        assertEquals(new BigDecimal("0.00"), emptySummary.totalCommittedVendorSpend());
        assertEquals(new BigDecimal("0.00"), emptySummary.vendorSpendBreakdown().get(0).spendSharePct());
        assertEquals(new BigDecimal("0.00"), emptySummary.customerCreditAudits().get(0).utilizationPct());

        when(analyticsRepository.findCategoryValuations()).thenReturn(List.of(new CategoryValuationDto("Cricket", 1L,
                4L, new BigDecimal("2000.00"), new BigDecimal("0.00"), BigDecimal.ZERO, BigDecimal.ZERO)));
        AnalyticsSummaryDto zeroCatalog = analyticsService.getAnalyticsSummary(ownerActor);
        assertEquals(new BigDecimal("2000.00"), zeroCatalog.totalLandedValue());
        assertEquals(new BigDecimal("0.00"), zeroCatalog.totalCatalogValue());
        assertEquals(new BigDecimal("0.00"), zeroCatalog.embeddedProfit());
        assertEquals(new BigDecimal("0.00"), zeroCatalog.portfolioMarginPct());
    }

    @Test
    @DisplayName("Restricts analytics to Owner/Accountant and throws ResourceNotFoundException on missing SKU")
    void enforcesRbacAndNotFoundHandling() {
        assertThrows(ForbiddenException.class, () -> analyticsService.getAnalyticsSummary(clerkActor));
        assertThrows(ForbiddenException.class, () -> analyticsService.exportSkuUnitEconomicsCsv(clerkActor));
        assertThrows(ForbiddenException.class,
                () -> analyticsService.getSkuTraceability(UUID.randomUUID(), clerkActor));
        assertThrows(ValidationException.class, () -> analyticsService.getAnalyticsSummary(null));

        UUID missingId = UUID.randomUUID();
        when(analyticsRepository.findSkuTraceability(missingId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> analyticsService.getSkuTraceability(missingId, accountantActor));
    }

    @Test
    @DisplayName("Exports RFC-4180 CSV with exact canonical headers, scale 2 decimals, and comma/quote/newline escaping")
    void exportsRfc4180CsvWithExactHeadersAndProperEscaping() {
        when(analyticsRepository.findSkuUnitEconomics()).thenReturn(List.of());
        String emptyCsv = analyticsService.exportSkuUnitEconomicsCsv(accountantActor);
        assertEquals(
                "SKU,Product Description,Sport Category,Available Units,Landed Cost (INR),Catalog Price (INR),Unit Margin (%),Locked Capital (INR)",
                emptyCsv);

        when(analyticsRepository.findSkuUnitEconomics()).thenReturn(List.of(
                new SkuUnitEconomicsDto(UUID.randomUUID(), "BAT-01", "English Willow, Grade \"A\"\nPro",
                        "Cricket, Gear", 10, 20, new BigDecimal("1000.00"), new BigDecimal("1500.00"),
                        new BigDecimal("33.33"), new BigDecimal("10000.00"), new BigDecimal("15000.00"), true, true),
                new SkuUnitEconomicsDto(UUID.randomUUID(), "ZERO-02", "Free Kit Bag", "Fitness", 3, 5,
                        new BigDecimal("250.00"), new BigDecimal("0.00"), BigDecimal.ZERO, new BigDecimal("750.00"),
                        BigDecimal.ZERO, true, true)));

        String csv = analyticsService.exportSkuUnitEconomicsCsv(ownerActor);
        String expected = String.join("\r\n",
                "SKU,Product Description,Sport Category,Available Units,Landed Cost (INR),Catalog Price (INR),Unit Margin (%),Locked Capital (INR)",
                "BAT-01,\"English Willow, Grade \"\"A\"\"\nPro\",\"Cricket, Gear\",10,1000.00,1500.00,33.33,10000.00",
                "ZERO-02,Free Kit Bag,Fitness,3,250.00,0.00,0.00,750.00");
        assertEquals(expected, csv);
    }

    @Test
    @DisplayName("Computes summary totals, normalized vendor spend shares, and traceability cleanly")
    void computesSummaryAndTraceabilityViaService() {
        UUID batId = UUID.randomUUID();
        when(analyticsRepository.findCategoryValuations()).thenReturn(List.of(new CategoryValuationDto("Cricket", 1L,
                12L, new BigDecimal("9600.00"), new BigDecimal("14400.00"), new BigDecimal("4800.00"),
                new BigDecimal("33.33"))));
        when(analyticsRepository.findSkuUnitEconomics()).thenReturn(List.of(new SkuUnitEconomicsDto(batId,
                "SRV-BAT-01", "Kashmir Willow Bat", "Cricket", 12, 10, new BigDecimal("800.00"),
                new BigDecimal("1200.00"), new BigDecimal("33.33"), new BigDecimal("9600.00"),
                new BigDecimal("14400.00"), false, true)));
        when(analyticsRepository.findVendorSpendBreakdown()).thenReturn(List.of(new VendorSpendDto(UUID.randomUUID(),
                "SG Direct", true, 1L, new BigDecimal("12000.00"), BigDecimal.ZERO, 1L, new BigDecimal("100.00"),
                BigDecimal.ZERO, new BigDecimal("500.00"), ReliabilityStatus.RELIABLE)));
        when(analyticsRepository.findCustomerCreditAudits()).thenReturn(List.of(new CustomerCreditAuditDto(
                UUID.randomUUID(), "City Club", CustomerType.B2B, CustomerStatus.ACTIVE, new BigDecimal("25000.00"),
                new BigDecimal("2160.00"), new BigDecimal("22840.00"), new BigDecimal("8.64"),
                new BigDecimal("240.00"), 1L)));
        when(analyticsRepository.calculateDiscountLeakage()).thenReturn(new BigDecimal("240.00"));
        when(analyticsRepository.countActiveProducts()).thenReturn(1L);
        when(analyticsRepository.countLowStockProducts()).thenReturn(0L);
        when(analyticsRepository.countOpenAlerts()).thenReturn(0L);
        when(analyticsRepository.countPendingApprovals()).thenReturn(1L);

        AnalyticsSummaryDto summary = analyticsService.getAnalyticsSummary(accountantActor);
        assertEquals(new BigDecimal("9600.00"), summary.totalLandedValue());
        assertEquals(new BigDecimal("14400.00"), summary.totalCatalogValue());
        assertEquals(new BigDecimal("4800.00"), summary.embeddedProfit());
        assertEquals(new BigDecimal("33.33"), summary.portfolioMarginPct());
        assertEquals(new BigDecimal("240.00"), summary.discountLeakage());
        assertEquals(new BigDecimal("12000.00"), summary.totalCommittedVendorSpend());
        assertEquals(new BigDecimal("100.00"), summary.vendorSpendBreakdown().get(0).spendSharePct());
        assertEquals(new BigDecimal("500.00"), summary.totalDamageLossInr());
        assertEquals(new BigDecimal("2160.00"), summary.totalOpenB2bExposure());

        SkuTraceabilityDto trace = new SkuTraceabilityDto(batId, "SRV-BAT-01", "Kashmir Willow Bat", "SS", "Cricket",
                "SH", "PCS", 12, 5, 10, new BigDecimal("800.00"), new BigDecimal("1200.00"),
                new BigDecimal("33.33"), new BigDecimal("9600.00"), false, true, List.of(), List.of(), List.of());
        when(analyticsRepository.findSkuTraceability(batId)).thenReturn(Optional.of(trace));

        SkuTraceabilityDto actualTrace = analyticsService.getSkuTraceability(batId, ownerActor);
        assertEquals("SRV-BAT-01", actualTrace.skuCode());
        assertTrue(actualTrace.purchaseHistory().isEmpty());
    }
}
