package com.finlogix.procurement.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for cancelling a Purchase Order with a mandatory audit reason.
 */
public record CancelPurchaseOrderRequest(@NotBlank String cancelReason) {
}
