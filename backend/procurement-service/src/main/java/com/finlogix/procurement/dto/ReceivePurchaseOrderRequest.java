package com.finlogix.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

/**
 * Request DTO for receiving goods against an {@code APPROVED} Purchase Order.
 */
public record ReceivePurchaseOrderRequest(
        @NotBlank String receiptRefNumber,
        @NotBlank String documentUrl,
        @NotNull LocalDate actualReceivedDate,
        String remarks,
        @NotEmpty List<@Valid ReceivePurchaseOrderItemRequest> items) {

    public ReceivePurchaseOrderRequest {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
