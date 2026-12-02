package com.finlogix.dto;

import com.finlogix.enums.DeliveryMode;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO for creating a B2B or Walk-In Sales Order.
 */
public class CreateSalesOrderRequest {

    private String orderNumber;
    private UUID customerId;
    private BigDecimal discountPct;
    private DeliveryMode deliveryMode;
    private BigDecimal deliveryCharge;
    private List<CreateSalesOrderItemRequest> items;

    public CreateSalesOrderRequest() {
    }

    public CreateSalesOrderRequest(String orderNumber,
                                 UUID customerId,
                                 BigDecimal discountPct,
                                 DeliveryMode deliveryMode,
                                 BigDecimal deliveryCharge,
                                 List<CreateSalesOrderItemRequest> items) {
        this.orderNumber = orderNumber;
        this.customerId = customerId;
        this.discountPct = discountPct;
        this.deliveryMode = deliveryMode;
        this.deliveryCharge = deliveryCharge;
        this.items = items;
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

    public BigDecimal getDiscountPct() {
        return discountPct;
    }

    public void setDiscountPct(BigDecimal discountPct) {
        this.discountPct = discountPct;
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

    public List<CreateSalesOrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<CreateSalesOrderItemRequest> items) {
        this.items = items;
    }
}
