package com.finlogix.dto;

import java.math.BigDecimal;

/**
 * Request DTO for creating a new product in the single-shop catalog.
 */
public class CreateProductRequest {

    private String skuCode;
    private String productName;
    private String brand;
    private String sportCategory;
    private String sizeSpec;
    private String unitOfMeasure;
    private int availableQty;
    private int safetyBuffer;
    private int reorderPoint;
    private BigDecimal landedCost;
    private BigDecimal sellingPrice;

    public CreateProductRequest() {
    }

    public CreateProductRequest(String skuCode,
                                String productName,
                                String brand,
                                String sportCategory,
                                String sizeSpec,
                                String unitOfMeasure,
                                int availableQty,
                                int safetyBuffer,
                                int reorderPoint,
                                BigDecimal landedCost,
                                BigDecimal sellingPrice) {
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
}
