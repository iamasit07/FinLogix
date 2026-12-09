package com.finlogix.procurement.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request DTO for creating or upserting a vendor-product quotation.
 */
public record UpsertVendorQuoteRequest(
        UUID vendorId,
        @NotNull UUID productId,
        @NotNull BigDecimal quotedUnitPrice,
        @Min(0) int leadTimeDays) {
}
