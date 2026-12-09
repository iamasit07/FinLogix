package com.finlogix.analytics.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Executive analytics summary aggregating portfolio valuation, category
 * breakdown, discount leakage, vendor spend concentration, B2B credit exposure,
 * and SKU unit economics.
 */
public record AnalyticsSummaryDto(
        BigDecimal totalLandedValue,
        BigDecimal totalCatalogValue,
        BigDecimal embeddedProfit,
        BigDecimal portfolioMarginPct,
        BigDecimal discountLeakage,
        BigDecimal totalCommittedVendorSpend,
        BigDecimal totalDamageLossInr,
        BigDecimal totalOpenB2bExposure,
        long activeProductCount,
        long lowStockProductCount,
        long openAlertsCount,
        long pendingApprovalsCount,
        List<CategoryValuationDto> categoryValuations,
        List<VendorSpendDto> vendorSpendBreakdown,
        List<CustomerCreditAuditDto> customerCreditAudits,
        List<SkuUnitEconomicsDto> skuUnitEconomics) {

    public AnalyticsSummaryDto {
        categoryValuations = categoryValuations == null ? List.of() : List.copyOf(categoryValuations);
        vendorSpendBreakdown = vendorSpendBreakdown == null ? List.of() : List.copyOf(vendorSpendBreakdown);
        customerCreditAudits = customerCreditAudits == null ? List.of() : List.copyOf(customerCreditAudits);
        skuUnitEconomics = skuUnitEconomics == null ? List.of() : List.copyOf(skuUnitEconomics);
    }
}
