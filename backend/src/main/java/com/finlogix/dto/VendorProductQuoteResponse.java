package com.finlogix.dto;

import com.finlogix.beans.VendorProductQuote;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a vendor-product quotation.
 */
public class VendorProductQuoteResponse {

    private final UUID quoteId;
    private final UUID vendorId;
    private final UUID productId;
    private final BigDecimal quotedUnitPrice;
    private final int leadTimeDays;
    private final OffsetDateTime updatedAt;

    public VendorProductQuoteResponse(UUID quoteId,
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

    public static VendorProductQuoteResponse from(VendorProductQuote quote) {
        return new VendorProductQuoteResponse(
                quote.getQuoteId(),
                quote.getVendorId(),
                quote.getProductId(),
                quote.getQuotedUnitPrice(),
                quote.getLeadTimeDays(),
                quote.getUpdatedAt()
        );
    }

    public UUID getQuoteId() {
        return quoteId;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public UUID getProductId() {
        return productId;
    }

    public BigDecimal getQuotedUnitPrice() {
        return quotedUnitPrice;
    }

    public int getLeadTimeDays() {
        return leadTimeDays;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
