package com.finlogix.dto;

import com.finlogix.beans.SalesOrder;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.SalesOrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO representing a Sales Order with computed totals and line items.
 */
public class SalesOrderResponse {

    private final UUID orderId;
    private final String orderNumber;
    private final UUID customerId;
    private final UUID createdBy;
    private final UUID approvedBy;
    private final BigDecimal materialSubtotal;
    private final BigDecimal discountPct;
    private final BigDecimal discountAmount;
    private final DeliveryMode deliveryMode;
    private final BigDecimal deliveryCharge;
    private final BigDecimal netPayable;
    private final SalesOrderStatus status;
    private final OffsetDateTime createdAt;
    private final List<SalesOrderItemResponse> items;

    public SalesOrderResponse(UUID orderId,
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
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.customerId = customerId;
        this.createdBy = createdBy;
        this.approvedBy = approvedBy;
        this.materialSubtotal = materialSubtotal;
        this.discountPct = discountPct;
        this.discountAmount = discountAmount;
        this.deliveryMode = deliveryMode;
        this.deliveryCharge = deliveryCharge;
        this.netPayable = netPayable;
        this.status = status;
        this.createdAt = createdAt;
        this.items = List.copyOf(items);
    }

    public static SalesOrderResponse from(SalesOrder order) {
        List<SalesOrderItemResponse> itemResponses = order.getItems() == null
                ? List.of()
                : order.getItems().stream().map(SalesOrderItemResponse::from).toList();
        return new SalesOrderResponse(
                order.getOrderId(),
                order.getOrderNumber(),
                order.getCustomerId(),
                order.getCreatedBy(),
                order.getApprovedBy(),
                order.getMaterialSubtotal(),
                order.getDiscountPct(),
                order.getDiscountAmount(),
                order.getDeliveryMode(),
                order.getDeliveryCharge(),
                order.getNetPayable(),
                order.getStatus(),
                order.getCreatedAt(),
                itemResponses
        );
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public BigDecimal getMaterialSubtotal() {
        return materialSubtotal;
    }

    public BigDecimal getDiscountPct() {
        return discountPct;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public DeliveryMode getDeliveryMode() {
        return deliveryMode;
    }

    public BigDecimal getDeliveryCharge() {
        return deliveryCharge;
    }

    public BigDecimal getNetPayable() {
        return netPayable;
    }

    public SalesOrderStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public List<SalesOrderItemResponse> getItems() {
        return items;
    }
}
