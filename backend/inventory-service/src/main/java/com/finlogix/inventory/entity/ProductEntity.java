package com.finlogix.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity mapped to the single-shop {@code products} table with optimistic
 * locking via {@link Version}.
 */
@Entity
@Table(name = "products")
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "sku_code", nullable = false, unique = true, length = 40)
    private String skuCode;

    @Column(name = "product_name", nullable = false, length = 150)
    private String productName;

    @Column(name = "brand", nullable = false, length = 60)
    private String brand;

    @Column(name = "sport_category", nullable = false, length = 50)
    private String sportCategory;

    @Column(name = "size_spec", length = 40)
    private String sizeSpec;

    @Column(name = "unit_of_measure", nullable = false, length = 20)
    private String unitOfMeasure = "PCS";

    @Column(name = "available_qty", nullable = false)
    private int availableQty;

    @Column(name = "safety_buffer", nullable = false)
    private int safetyBuffer = 15;

    @Column(name = "reorder_point", nullable = false)
    private int reorderPoint = 30;

    @Column(name = "landed_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal landedCost;

    @Column(name = "selling_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal sellingPrice;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public ProductEntity() {
    }

    @PrePersist
    void prePersist() {
        if (unitOfMeasure == null || unitOfMeasure.trim().isEmpty()) {
            unitOfMeasure = "PCS";
        }
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = OffsetDateTime.now();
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
        if (!(o instanceof ProductEntity that)) {
            return false;
        }
        return productId != null && Objects.equals(productId, that.productId);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "ProductEntity{productId=" + productId + ", skuCode='" + skuCode + "', productName='" + productName
                + "', availableQty=" + availableQty + ", reorderPoint=" + reorderPoint + ", version=" + version
                + ", active=" + active + '}';
    }
}
