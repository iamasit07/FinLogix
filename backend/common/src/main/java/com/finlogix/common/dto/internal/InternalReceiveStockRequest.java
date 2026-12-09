package com.finlogix.common.dto.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * GRN usable stock increment command sent from {@code procurement-service} to
 * {@code POST /internal/v1/products/receive-stock}.
 */
public record InternalReceiveStockRequest(
        @NotNull UUID poId,
        @NotNull UUID actorId,
        @NotEmpty List<@Valid InternalStockMutationItemDto> items) {

    public InternalReceiveStockRequest {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
