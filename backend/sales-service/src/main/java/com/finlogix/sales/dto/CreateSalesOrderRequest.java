package com.finlogix.sales.dto;

import com.finlogix.common.enums.DeliveryMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO for creating a B2B or Walk-In Sales Order.
 */
public record CreateSalesOrderRequest(
        String orderNumber,
        @NotNull UUID customerId,
        BigDecimal discountPct,
        DeliveryMode deliveryMode,
        BigDecimal deliveryCharge,
        @NotEmpty List<@Valid CreateSalesOrderItemRequest> items) {
}
