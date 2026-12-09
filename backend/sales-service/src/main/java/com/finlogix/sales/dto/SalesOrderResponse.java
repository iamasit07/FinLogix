package com.finlogix.sales.dto;

import com.finlogix.common.enums.DeliveryMode;
import com.finlogix.common.enums.SalesOrderStatus;
import com.finlogix.sales.entity.SalesOrderEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO representing a Sales Order with computed totals and line items.
 */
public record SalesOrderResponse(
        UUID orderId,
        String orderNumber,
        UUID customerId,
        UUID createdBy,
        UUID approvedBy,
        BigDecimal materialSubtotal,
        BigDecimal discountPct,
        BigDecimal discountAmount,
        DeliveryMode deliveryMode,
        BigDecimal deliveryCharge,
        BigDecimal netPayable,
        SalesOrderStatus status,
        OffsetDateTime createdAt,
        List<SalesOrderItemResponse> items) {

    public SalesOrderResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static SalesOrderResponse from(SalesOrderEntity entity) {
        List<SalesOrderItemResponse> itemResponses = entity.getItems() == null
                ? List.of()
                : entity.getItems().stream().map(SalesOrderItemResponse::from).toList();
        return new SalesOrderResponse(
                entity.getOrderId(),
                entity.getOrderNumber(),
                entity.getCustomerId(),
                entity.getCreatedBy(),
                entity.getApprovedBy(),
                entity.getMaterialSubtotal(),
                entity.getDiscountPct(),
                entity.getDiscountAmount(),
                entity.getDeliveryMode(),
                entity.getDeliveryCharge(),
                entity.getNetPayable(),
                entity.getStatus(),
                entity.getCreatedAt(),
                itemResponses);
    }
}
