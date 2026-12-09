package com.finlogix.procurement.entity;

import com.finlogix.common.enums.GoodsReceiptIssueTag;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

/**
 * JPA entity mapped to {@code goods_receipt_items}. PostgreSQL generated column
 * {@code usable_qty} is read-only ({@code insertable = false},
 * {@code updatable = false}).
 */
@Entity
@Table(name = "goods_receipt_items")
public class GoodsReceiptItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "receipt_item_id", nullable = false, updatable = false)
    private UUID receiptItemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receipt_id", nullable = false)
    private GoodsReceiptEntity goodsReceipt;

    @Column(name = "po_item_id", nullable = false)
    private UUID poItemId;

    @Column(name = "received_qty", nullable = false)
    private int receivedQty;

    @Column(name = "damaged_qty", nullable = false)
    private int damagedQty;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "usable_qty", insertable = false, updatable = false)
    private Integer usableQty;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue_tag", nullable = false, length = 30)
    private GoodsReceiptIssueTag issueTag = GoodsReceiptIssueTag.NONE;

    public GoodsReceiptItemEntity() {
    }

    @PrePersist
    void prePersist() {
        if (issueTag == null) {
            issueTag = GoodsReceiptIssueTag.NONE;
        }
    }

    public UUID getReceiptItemId() {
        return receiptItemId;
    }

    public void setReceiptItemId(UUID receiptItemId) {
        this.receiptItemId = receiptItemId;
    }

    public GoodsReceiptEntity getGoodsReceipt() {
        return goodsReceipt;
    }

    public void setGoodsReceipt(GoodsReceiptEntity goodsReceipt) {
        this.goodsReceipt = goodsReceipt;
    }

    public UUID getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(UUID poItemId) {
        this.poItemId = poItemId;
    }

    public int getReceivedQty() {
        return receivedQty;
    }

    public void setReceivedQty(int receivedQty) {
        this.receivedQty = receivedQty;
    }

    public int getDamagedQty() {
        return damagedQty;
    }

    public void setDamagedQty(int damagedQty) {
        this.damagedQty = damagedQty;
    }

    public Integer getUsableQty() {
        return usableQty;
    }

    public void setUsableQty(Integer usableQty) {
        this.usableQty = usableQty;
    }

    public GoodsReceiptIssueTag getIssueTag() {
        return issueTag;
    }

    public void setIssueTag(GoodsReceiptIssueTag issueTag) {
        this.issueTag = issueTag;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GoodsReceiptItemEntity that)) {
            return false;
        }
        return receiptItemId != null && Objects.equals(receiptItemId, that.receiptItemId);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
