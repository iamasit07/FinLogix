package com.finlogix.dto;

import java.math.BigDecimal;

/**
 * Read-only inventory valuation breakdown grouped by sport category.
 */
public class CategoryValuationDto {

    private final String sportCategory;
    private final long productCount;
    private final long totalUnits;
    private final BigDecimal landedValue;
    private final BigDecimal catalogValue;
    private final BigDecimal embeddedProfit;
    private final BigDecimal categoryMarginPct;

    public CategoryValuationDto(String sportCategory,
                                long productCount,
                                long totalUnits,
                                BigDecimal landedValue,
                                BigDecimal catalogValue,
                                BigDecimal embeddedProfit,
                                BigDecimal categoryMarginPct) {
        this.sportCategory = sportCategory;
        this.productCount = productCount;
        this.totalUnits = totalUnits;
        this.landedValue = landedValue;
        this.catalogValue = catalogValue;
        this.embeddedProfit = embeddedProfit;
        this.categoryMarginPct = categoryMarginPct;
    }

    public String getSportCategory() {
        return sportCategory;
    }

    public long getProductCount() {
        return productCount;
    }

    public long getTotalUnits() {
        return totalUnits;
    }

    public BigDecimal getLandedValue() {
        return landedValue;
    }

    public BigDecimal getCatalogValue() {
        return catalogValue;
    }

    public BigDecimal getEmbeddedProfit() {
        return embeddedProfit;
    }

    public BigDecimal getCategoryMarginPct() {
        return categoryMarginPct;
    }
}
