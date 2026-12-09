package com.finlogix.procurement.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity mapped to {@code goods_receipts}.
 */
@Entity
@Table(name = "goods_receipts")
public class GoodsReceiptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "receipt_id", nullable = false, updatable = false)
    private UUID receiptId;

    @Column(name = "po_id", nullable = false, unique = true)
    private UUID poId;

    @Column(name = "received_by", nullable = false)
    private UUID receivedBy;

    @Column(name = "receipt_ref_number", nullable = false, length = 60)
    private String receiptRefNumber;

    @Column(name = "document_url", nullable = false, length = 255)
    private String documentUrl;

    @Column(name = "actual_received_date", nullable = false)
    private LocalDate actualReceivedDate;

    @Column(name = "delay_days", nullable = false)
    private int delayDays;

    @Column(name = "remarks", columnDefinition = "TEXT")
    private String remarks;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "goodsReceipt", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("receiptItemId ASC")
    private List<GoodsReceiptItemEntity> items = new ArrayList<>();

    public GoodsReceiptEntity() {
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }

    public void addItem(GoodsReceiptItemEntity item) {
        item.setGoodsReceipt(this);
        this.items.add(item);
    }

    public UUID getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(UUID receiptId) {
        this.receiptId = receiptId;
    }

    public UUID getPoId() {
        return poId;
    }

    public void setPoId(UUID poId) {
        this.poId = poId;
    }

    public UUID getReceivedBy() {
        return receivedBy;
    }

    public void setReceivedBy(UUID receivedBy) {
        this.receivedBy = receivedBy;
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

    public int getDelayDays() {
        return delayDays;
    }

    public void setDelayDays(int delayDays) {
        this.delayDays = delayDays;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<GoodsReceiptItemEntity> getItems() {
        return items;
    }

    public void setItems(List<GoodsReceiptItemEntity> items) {
        this.items.clear();
        if (items != null) {
            for (GoodsReceiptItemEntity item : items) {
                addItem(item);
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GoodsReceiptEntity that)) {
            return false;
        }
        return receiptId != null && Objects.equals(receiptId, that.receiptId);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
