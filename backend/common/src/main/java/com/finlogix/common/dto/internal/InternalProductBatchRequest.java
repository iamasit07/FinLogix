package com.finlogix.common.dto.internal;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * Batch product lookup request sent to {@code POST /internal/v1/products/batch}.
 */
public record InternalProductBatchRequest(
        @NotEmpty List<@NotNull UUID> productIds) {

    public InternalProductBatchRequest {
        productIds = productIds == null ? List.of() : List.copyOf(productIds);
    }
}
