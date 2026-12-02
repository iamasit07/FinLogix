package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Output metrics from simulating supply-chain cost inflation and defect erosion.
 */
public class SupplyChainShockResponse {

    private final UUID productId;
    private final String skuCode;
    private final BigDecimal currentLandedCost;
    private final BigDecimal currentSellingPrice;
    private final BigDecimal inflatedCost;
    private final BigDecimal effectiveUnitCost;
    private final BigDecimal erodedMarginPct;
    private final BigDecimal recommendedSellingPrice;

    public SupplyChainShockResponse(UUID productId,
                                    String skuCode,
                                    BigDecimal currentLandedCost,
                                    BigDecimal currentSellingPrice,
                                    BigDecimal inflatedCost,
                                    BigDecimal effectiveUnitCost,
                                    BigDecimal erodedMarginPct,
                                    BigDecimal recommendedSellingPrice) {
        this.productId = productId;
        this.skuCode = skuCode;
        this.currentLandedCost = currentLandedCost;
        this.currentSellingPrice = currentSellingPrice;
        this.inflatedCost = inflatedCost;
        this.effectiveUnitCost = effectiveUnitCost;
        this.erodedMarginPct = erodedMarginPct;
        this.recommendedSellingPrice = recommendedSellingPrice;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getSkuCode() {
        return skuCode;
    }

    public BigDecimal getCurrentLandedCost() {
        return currentLandedCost;
    }

    public BigDecimal getCurrentSellingPrice() {
        return currentSellingPrice;
    }

    public BigDecimal getInflatedCost() {
        return inflatedCost;
    }

    public BigDecimal getEffectiveUnitCost() {
        return effectiveUnitCost;
    }

    public BigDecimal getErodedMarginPct() {
        return erodedMarginPct;
    }

    public BigDecimal getRecommendedSellingPrice() {
        return recommendedSellingPrice;
    }
}
