package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Executive analytics summary aggregating portfolio valuation, category breakdown,
 * discount leakage, vendor spend concentration, B2B credit exposure, and SKU unit economics.
 */
public class AnalyticsSummaryDto {

    private final BigDecimal totalLandedValue;
    private final BigDecimal totalCatalogValue;
    private final BigDecimal embeddedProfit;
    private final BigDecimal portfolioMarginPct;
    private final BigDecimal discountLeakage;
    private final BigDecimal totalCommittedVendorSpend;
    private final BigDecimal totalDamageLossInr;
    private final BigDecimal totalOpenB2bExposure;
    private final long activeProductCount;
    private final long lowStockProductCount;
    private final long openAlertsCount;
    private final long pendingApprovalsCount;
    private final List<CategoryValuationDto> categoryValuations;
    private final List<VendorSpendDto> vendorSpendBreakdown;
    private final List<CustomerCreditAuditDto> customerCreditAudits;
    private final List<SkuUnitEconomicsDto> skuUnitEconomics;

    public AnalyticsSummaryDto(BigDecimal totalLandedValue,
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
        this.totalLandedValue = totalLandedValue;
        this.totalCatalogValue = totalCatalogValue;
        this.embeddedProfit = embeddedProfit;
        this.portfolioMarginPct = portfolioMarginPct;
        this.discountLeakage = discountLeakage;
        this.totalCommittedVendorSpend = totalCommittedVendorSpend;
        this.totalDamageLossInr = totalDamageLossInr;
        this.totalOpenB2bExposure = totalOpenB2bExposure;
        this.activeProductCount = activeProductCount;
        this.lowStockProductCount = lowStockProductCount;
        this.openAlertsCount = openAlertsCount;
        this.pendingApprovalsCount = pendingApprovalsCount;
        this.categoryValuations = categoryValuations == null ? List.of() : List.copyOf(categoryValuations);
        this.vendorSpendBreakdown = vendorSpendBreakdown == null ? List.of() : List.copyOf(vendorSpendBreakdown);
        this.customerCreditAudits = customerCreditAudits == null ? List.of() : List.copyOf(customerCreditAudits);
        this.skuUnitEconomics = skuUnitEconomics == null ? List.of() : List.copyOf(skuUnitEconomics);
    }

    public BigDecimal getTotalLandedValue() {
        return totalLandedValue;
    }

    public BigDecimal getTotalCatalogValue() {
        return totalCatalogValue;
    }

    public BigDecimal getEmbeddedProfit() {
        return embeddedProfit;
    }

    public BigDecimal getPortfolioMarginPct() {
        return portfolioMarginPct;
    }

    public BigDecimal getDiscountLeakage() {
        return discountLeakage;
    }

    public BigDecimal getTotalCommittedVendorSpend() {
        return totalCommittedVendorSpend;
    }

    public BigDecimal getTotalDamageLossInr() {
        return totalDamageLossInr;
    }

    public BigDecimal getTotalOpenB2bExposure() {
        return totalOpenB2bExposure;
    }

    public long getActiveProductCount() {
        return activeProductCount;
    }

    public long getLowStockProductCount() {
        return lowStockProductCount;
    }

    public long getOpenAlertsCount() {
        return openAlertsCount;
    }

    public long getPendingApprovalsCount() {
        return pendingApprovalsCount;
    }

    public List<CategoryValuationDto> getCategoryValuations() {
        return categoryValuations;
    }

    public List<VendorSpendDto> getVendorSpendBreakdown() {
        return vendorSpendBreakdown;
    }

    public List<CustomerCreditAuditDto> getCustomerCreditAudits() {
        return customerCreditAudits;
    }

    public List<SkuUnitEconomicsDto> getSkuUnitEconomics() {
        return skuUnitEconomics;
    }
}
