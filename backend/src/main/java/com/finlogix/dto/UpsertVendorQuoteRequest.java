package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request DTO for creating or upserting a vendor-product quotation.
 */
public class UpsertVendorQuoteRequest {

    private UUID vendorId;
    private UUID productId;
    private BigDecimal quotedUnitPrice;
    private int leadTimeDays;

    public UpsertVendorQuoteRequest() {
    }

    public UpsertVendorQuoteRequest(UUID vendorId,
                                    UUID productId,
                                    BigDecimal quotedUnitPrice,
                                    int leadTimeDays) {
        this.vendorId = vendorId;
        this.productId = productId;
        this.quotedUnitPrice = quotedUnitPrice;
        this.leadTimeDays = leadTimeDays;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public BigDecimal getQuotedUnitPrice() {
        return quotedUnitPrice;
    }

    public void setQuotedUnitPrice(BigDecimal quotedUnitPrice) {
        this.quotedUnitPrice = quotedUnitPrice;
    }

    public int getLeadTimeDays() {
        return leadTimeDays;
    }

    public void setLeadTimeDays(int leadTimeDays) {
        this.leadTimeDays = leadTimeDays;
    }
}
