package com.finlogix.beans;

import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.SalesOrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain entity mapped to {@code sales_orders} and its {@code sales_order_items}.
 * Note: {@code netPayable} is PostgreSQL {@code GENERATED ALWAYS AS (material_subtotal - discount_amount + delivery_charge) STORED}.
 */
public class SalesOrder {

    private UUID orderId;
    private String orderNumber;
    private UUID customerId;
    private UUID createdBy;
    private UUID approvedBy;
    private BigDecimal materialSubtotal = BigDecimal.ZERO;
    private BigDecimal discountPct = BigDecimal.ZERO;
    private BigDecimal discountAmount = BigDecimal.ZERO;
    private DeliveryMode deliveryMode = DeliveryMode.SHOP_PICKUP;
    private BigDecimal deliveryCharge = BigDecimal.ZERO;
    private BigDecimal netPayable;
    private SalesOrderStatus status = SalesOrderStatus.PENDING_APPROVAL;
    private OffsetDateTime createdAt;
    private List<SalesOrderItem> items = new ArrayList<>();

    public SalesOrder() {
    }

    public SalesOrder(UUID orderId,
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
                      List<SalesOrderItem> items) {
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
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public void setCustomerId(UUID customerId) {
        this.customerId = customerId;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UUID createdBy) {
        this.createdBy = createdBy;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(UUID approvedBy) {
        this.approvedBy = approvedBy;
    }

    public BigDecimal getMaterialSubtotal() {
        return materialSubtotal;
    }

    public void setMaterialSubtotal(BigDecimal materialSubtotal) {
        this.materialSubtotal = materialSubtotal;
    }

    public BigDecimal getDiscountPct() {
        return discountPct;
    }

    public void setDiscountPct(BigDecimal discountPct) {
        this.discountPct = discountPct;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public DeliveryMode getDeliveryMode() {
        return deliveryMode;
    }

    public void setDeliveryMode(DeliveryMode deliveryMode) {
        this.deliveryMode = deliveryMode;
    }

    public BigDecimal getDeliveryCharge() {
        return deliveryCharge;
    }

    public void setDeliveryCharge(BigDecimal deliveryCharge) {
        this.deliveryCharge = deliveryCharge;
    }

    public BigDecimal getNetPayable() {
        return netPayable;
    }

    public void setNetPayable(BigDecimal netPayable) {
        this.netPayable = netPayable;
    }

    public SalesOrderStatus getStatus() {
        return status;
    }

    public void setStatus(SalesOrderStatus status) {
        this.status = status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<SalesOrderItem> getItems() {
        return items;
    }

    public void setItems(List<SalesOrderItem> items) {
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SalesOrder that)) {
            return false;
        }
        return Objects.equals(orderId, that.orderId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(orderId);
    }
}
