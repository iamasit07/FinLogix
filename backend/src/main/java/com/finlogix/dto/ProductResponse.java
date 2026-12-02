package com.finlogix.dto;

import com.finlogix.beans.Product;
import com.finlogix.util.MoneyUtils;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a catalog product and its shortfall/margin indicators.
 */
public class ProductResponse {

    private final UUID productId;
    private final String skuCode;
    private final String productName;
    private final String brand;
    private final String sportCategory;
    private final String sizeSpec;
    private final String unitOfMeasure;
    private final int availableQty;
    private final int safetyBuffer;
    private final int reorderPoint;
    private final BigDecimal landedCost;
    private final BigDecimal sellingPrice;
    private final BigDecimal unitMarginPct;
    private final boolean lowStock;
    private final long version;
    private final boolean active;
    private final OffsetDateTime updatedAt;

    public ProductResponse(UUID productId,
                           String skuCode,
                           String productName,
                           String brand,
                           String sportCategory,
                           String sizeSpec,
                           String unitOfMeasure,
                           int availableQty,
                           int safetyBuffer,
                           int reorderPoint,
                           BigDecimal landedCost,
                           BigDecimal sellingPrice,
                           BigDecimal unitMarginPct,
                           boolean lowStock,
                           long version,
                           boolean active,
                           OffsetDateTime updatedAt) {
        this.productId = productId;
        this.skuCode = skuCode;
        this.productName = productName;
        this.brand = brand;
        this.sportCategory = sportCategory;
        this.sizeSpec = sizeSpec;
        this.unitOfMeasure = unitOfMeasure;
        this.availableQty = availableQty;
        this.safetyBuffer = safetyBuffer;
        this.reorderPoint = reorderPoint;
        this.landedCost = landedCost;
        this.sellingPrice = sellingPrice;
        this.unitMarginPct = unitMarginPct;
        this.lowStock = lowStock;
        this.version = version;
        this.active = active;
        this.updatedAt = updatedAt;
    }

    public static ProductResponse from(Product product) {
        BigDecimal selling = MoneyUtils.orZero(product.getSellingPrice());
        BigDecimal cost = MoneyUtils.orZero(product.getLandedCost());
        BigDecimal marginPct = selling.compareTo(BigDecimal.ZERO) > 0
                ? MoneyUtils.divide(selling.subtract(cost).multiply(MoneyUtils.ONE_HUNDRED), selling)
                : MoneyUtils.ZERO;
        boolean isLowStock = product.isActive() && product.getAvailableQty() < product.getReorderPoint();

        return new ProductResponse(
                product.getProductId(),
                product.getSkuCode(),
                product.getProductName(),
                product.getBrand(),
                product.getSportCategory(),
                product.getSizeSpec(),
                product.getUnitOfMeasure(),
                product.getAvailableQty(),
                product.getSafetyBuffer(),
                product.getReorderPoint(),
                cost,
                selling,
                marginPct,
                isLowStock,
                product.getVersion(),
                product.isActive(),
                product.getUpdatedAt()
        );
    }

    public UUID getProductId() {
        return productId;
    }

    public String getSkuCode() {
        return skuCode;
    }

    public String getProductName() {
        return productName;
    }

    public String getBrand() {
        return brand;
    }

    public String getSportCategory() {
        return sportCategory;
    }

    public String getSizeSpec() {
        return sizeSpec;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public int getAvailableQty() {
        return availableQty;
    }

    public int getSafetyBuffer() {
        return safetyBuffer;
    }

    public int getReorderPoint() {
        return reorderPoint;
    }

    public BigDecimal getLandedCost() {
        return landedCost;
    }

    public BigDecimal getSellingPrice() {
        return sellingPrice;
    }

    public BigDecimal getUnitMarginPct() {
        return unitMarginPct;
    }

    public boolean isLowStock() {
        return lowStock;
    }

    public long getVersion() {
        return version;
    }

    public boolean isActive() {
        return active;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
