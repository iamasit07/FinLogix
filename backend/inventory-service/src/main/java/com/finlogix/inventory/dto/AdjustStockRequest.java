package com.finlogix.inventory.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for adjusting single-shop stock quantity by a signed
 * {@code delta}.
 */
public record AdjustStockRequest(@NotNull Integer delta) {
}
