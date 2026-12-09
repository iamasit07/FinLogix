package com.finlogix.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO for creating a Purchase Order with automatic policy guardrail
 * evaluation.
 */
public record CreatePurchaseOrderRequest(
        String poNumber,
        @NotNull UUID vendorId,
        @NotNull LocalDate expectedDeliveryDate,
        @NotEmpty List<@Valid CreatePurchaseOrderItemRequest> items) {

    public CreatePurchaseOrderRequest {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
