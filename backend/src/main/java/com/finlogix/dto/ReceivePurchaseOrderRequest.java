package com.finlogix.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Request DTO for receiving goods against an {@code APPROVED} Purchase Order.
 */
public class ReceivePurchaseOrderRequest {

    private String receiptRefNumber;
    private String documentUrl;
    private LocalDate actualReceivedDate;
    private String remarks;
    private List<ReceivePurchaseOrderItemRequest> items;

    public ReceivePurchaseOrderRequest() {
    }

    public ReceivePurchaseOrderRequest(String receiptRefNumber,
                                       String documentUrl,
                                       LocalDate actualReceivedDate,
                                       String remarks,
                                       List<ReceivePurchaseOrderItemRequest> items) {
        this.receiptRefNumber = receiptRefNumber;
        this.documentUrl = documentUrl;
        this.actualReceivedDate = actualReceivedDate;
        this.remarks = remarks;
        this.items = items;
    }

    public String getReceiptRefNumber() {
        return receiptRefNumber;
    }

    public void setReceiptRefNumber(String receiptRefNumber) {
        this.receiptRefNumber = receiptRefNumber;
    }

    public String getDocumentUrl() {
        return documentUrl;
    }

    public void setDocumentUrl(String documentUrl) {
        this.documentUrl = documentUrl;
    }

    public LocalDate getActualReceivedDate() {
        return actualReceivedDate;
    }

    public void setActualReceivedDate(LocalDate actualReceivedDate) {
        this.actualReceivedDate = actualReceivedDate;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public List<ReceivePurchaseOrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<ReceivePurchaseOrderItemRequest> items) {
        this.items = items;
    }
}
