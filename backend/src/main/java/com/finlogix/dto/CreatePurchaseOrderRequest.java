package com.finlogix.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO for creating a Purchase Order with automatic guardrail evaluation.
 */
public class CreatePurchaseOrderRequest {

    private String poNumber;
    private UUID vendorId;
    private LocalDate expectedDeliveryDate;
    private List<CreatePurchaseOrderItemRequest> items;

    public CreatePurchaseOrderRequest() {
    }

    public CreatePurchaseOrderRequest(String poNumber,
                                      UUID vendorId,
                                      LocalDate expectedDeliveryDate,
                                      List<CreatePurchaseOrderItemRequest> items) {
        this.poNumber = poNumber;
        this.vendorId = vendorId;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.items = items;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }

    public void setExpectedDeliveryDate(LocalDate expectedDeliveryDate) {
        this.expectedDeliveryDate = expectedDeliveryDate;
    }

    public List<CreatePurchaseOrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<CreatePurchaseOrderItemRequest> items) {
        this.items = items;
    }
}
