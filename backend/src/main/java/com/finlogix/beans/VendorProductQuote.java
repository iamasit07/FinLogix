package com.finlogix.beans;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code vendor_product_quotes}.
 */
public class VendorProductQuote {

    private UUID quoteId;
    private UUID vendorId;
    private UUID productId;
    private BigDecimal quotedUnitPrice;
    private int leadTimeDays = 3;
    private OffsetDateTime updatedAt;

    public VendorProductQuote() {
    }

    public VendorProductQuote(UUID quoteId,
                              UUID vendorId,
                              UUID productId,
                              BigDecimal quotedUnitPrice,
                              int leadTimeDays,
                              OffsetDateTime updatedAt) {
        this.quoteId = quoteId;
        this.vendorId = vendorId;
        this.productId = productId;
        this.quotedUnitPrice = quotedUnitPrice;
        this.leadTimeDays = leadTimeDays;
        this.updatedAt = updatedAt;
    }

    public UUID getQuoteId() {
        return quoteId;
    }

    public void setQuoteId(UUID quoteId) {
        this.quoteId = quoteId;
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
        if (!(o instanceof VendorProductQuote that)) {
            return false;
        }
        return Objects.equals(quoteId, that.quoteId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(quoteId);
    }

    @Override
    public String toString() {
        return "VendorProductQuote{" +
                "quoteId=" + quoteId +
                ", vendorId=" + vendorId +
                ", productId=" + productId +
                ", quotedUnitPrice=" + quotedUnitPrice +
                ", leadTimeDays=" + leadTimeDays +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
