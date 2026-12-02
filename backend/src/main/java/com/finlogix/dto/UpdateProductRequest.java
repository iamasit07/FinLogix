package com.finlogix.dto;

import java.math.BigDecimal;

/**
 * Request DTO for updating a product with optimistic lock {@code version}.
 */
public class UpdateProductRequest {

    private String skuCode;
    private String productName;
    private String brand;
    private String sportCategory;
    private String sizeSpec;
    private String unitOfMeasure;
    private int safetyBuffer;
    private int reorderPoint;
    private BigDecimal landedCost;
    private BigDecimal sellingPrice;
    private long expectedVersion;

    public UpdateProductRequest() {
    }

    public UpdateProductRequest(String skuCode,
                                String productName,
                                String brand,
                                String sportCategory,
                                String sizeSpec,
                                String unitOfMeasure,
                                int safetyBuffer,
                                int reorderPoint,
                                BigDecimal landedCost,
                                BigDecimal sellingPrice,
                                long expectedVersion) {
        this.skuCode = skuCode;
        this.productName = productName;
        this.brand = brand;
        this.sportCategory = sportCategory;
        this.sizeSpec = sizeSpec;
        this.unitOfMeasure = unitOfMeasure;
        this.safetyBuffer = safetyBuffer;
        this.reorderPoint = reorderPoint;
        this.landedCost = landedCost;
        this.sellingPrice = sellingPrice;
        this.expectedVersion = expectedVersion;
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

    public long getExpectedVersion() {
        return expectedVersion;
    }

    public void setExpectedVersion(long expectedVersion) {
        this.expectedVersion = expectedVersion;
    }
}
