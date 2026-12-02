package com.finlogix.beans;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to the single-shop {@code products} table.
 */
public class Product {

    private UUID productId;
    private String skuCode;
    private String productName;
    private String brand;
    private String sportCategory;
    private String sizeSpec;
    private String unitOfMeasure = "PCS";
    private int availableQty;
    private int safetyBuffer = 15;
    private int reorderPoint = 30;
    private BigDecimal landedCost;
    private BigDecimal sellingPrice;
    private long version;
    private boolean active = true;
    private OffsetDateTime updatedAt;

    public Product() {
    }

    public Product(UUID productId,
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
        this.version = version;
        this.active = active;
        this.updatedAt = updatedAt;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public String getSkuCode() {
        return skuCode;
    }

    public void setSkuCode(String skuCode) {
        this.skuCode = skuCode;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getSportCategory() {
        return sportCategory;
    }

    public void setSportCategory(String sportCategory) {
        this.sportCategory = sportCategory;
    }

    public String getSizeSpec() {
        return sizeSpec;
    }

    public void setSizeSpec(String sizeSpec) {
        this.sizeSpec = sizeSpec;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }

    public int getAvailableQty() {
        return availableQty;
    }

    public void setAvailableQty(int availableQty) {
        this.availableQty = availableQty;
    }

    public int getSafetyBuffer() {
        return safetyBuffer;
    }

    public void setSafetyBuffer(int safetyBuffer) {
        this.safetyBuffer = safetyBuffer;
    }

    public int getReorderPoint() {
        return reorderPoint;
    }

    public void setReorderPoint(int reorderPoint) {
        this.reorderPoint = reorderPoint;
    }

    public BigDecimal getLandedCost() {
        return landedCost;
    }

    public void setLandedCost(BigDecimal landedCost) {
        this.landedCost = landedCost;
    }

    public BigDecimal getSellingPrice() {
        return sellingPrice;
    }

    public void setSellingPrice(BigDecimal sellingPrice) {
        this.sellingPrice = sellingPrice;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Product product)) {
            return false;
        }
        return Objects.equals(productId, product.productId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(productId);
    }

    @Override
    public String toString() {
        return "Product{" +
                "productId=" + productId +
                ", skuCode='" + skuCode + '\'' +
                ", productName='" + productName + '\'' +
                ", brand='" + brand + '\'' +
                ", sportCategory='" + sportCategory + '\'' +
                ", availableQty=" + availableQty +
                ", reorderPoint=" + reorderPoint +
                ", landedCost=" + landedCost +
                ", sellingPrice=" + sellingPrice +
                ", version=" + version +
                ", active=" + active +
                '}';
    }
}
