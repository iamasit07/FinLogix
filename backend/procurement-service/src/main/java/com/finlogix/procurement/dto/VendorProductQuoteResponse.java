package com.finlogix.procurement.dto;

import com.finlogix.procurement.entity.VendorProductQuoteEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Response DTO representing a vendor-product quotation.
 */
public record VendorProductQuoteResponse(
        UUID quoteId,
        UUID vendorId,
        UUID productId,
        BigDecimal quotedUnitPrice,
        int leadTimeDays,
        OffsetDateTime updatedAt) {

    public static VendorProductQuoteResponse from(VendorProductQuoteEntity quote) {
        return new VendorProductQuoteResponse(
                quote.getQuoteId(),
                quote.getVendorId(),
                quote.getProductId(),
                quote.getQuotedUnitPrice(),
                quote.getLeadTimeDays(),
                quote.getUpdatedAt());
    }
}
