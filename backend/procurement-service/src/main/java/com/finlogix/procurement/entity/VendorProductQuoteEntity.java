package com.finlogix.procurement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity mapped to {@code vendor_product_quotes} with unique constraint on
 * {@code (vendor_id, product_id)}.
 */
@Entity
@Table(name = "vendor_product_quotes", uniqueConstraints = {
        @UniqueConstraint(name = "uq_vendor_product_quote", columnNames = {"vendor_id", "product_id"})
})
public class VendorProductQuoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "quote_id", nullable = false, updatable = false)
    private UUID quoteId;

    @Column(name = "vendor_id", nullable = false)
    private UUID vendorId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "quoted_unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal quotedUnitPrice;

    @Column(name = "lead_time_days", nullable = false)
    private int leadTimeDays = 3;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public VendorProductQuoteEntity() {
    }

    @PrePersist
    void prePersist() {
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getQuoteId() {
        return quoteId;
    }

    public void setQuoteId(UUID quoteId) {
        this.quoteId = quoteId;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public BigDecimal getQuotedUnitPrice() {
        return quotedUnitPrice;
    }

    public void setQuotedUnitPrice(BigDecimal quotedUnitPrice) {
        this.quotedUnitPrice = quotedUnitPrice;
    }

    public int getLeadTimeDays() {
        return leadTimeDays;
    }

    public void setLeadTimeDays(int leadTimeDays) {
        this.leadTimeDays = leadTimeDays;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof VendorProductQuoteEntity that)) {
            return false;
        }
        return quoteId != null && Objects.equals(quoteId, that.quoteId);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
