package com.finlogix.dto;

import com.finlogix.enums.ReliabilityStatus;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only procurement spend concentration and reliability loss audit per vendor.
 */
public class VendorSpendDto {

    private final UUID vendorId;
    private final String legalName;
    private final boolean active;
    private final long poCount;
    private final BigDecimal committedSpend;
    private final BigDecimal spendSharePct;
    private final long deliveredOrders;
    private final BigDecimal onTimeRatePct;
    private final BigDecimal defectRatePct;
    private final BigDecimal totalDamageLossInr;
    private final ReliabilityStatus reliabilityStatus;

    public VendorSpendDto(UUID vendorId,
                          String legalName,
                          boolean active,
                          long poCount,
                          BigDecimal committedSpend,
                          BigDecimal spendSharePct,
                          long deliveredOrders,
                          BigDecimal onTimeRatePct,
                          BigDecimal defectRatePct,
                          BigDecimal totalDamageLossInr,
                          ReliabilityStatus reliabilityStatus) {
        this.vendorId = vendorId;
        this.legalName = legalName;
        this.active = active;
        this.poCount = poCount;
        this.committedSpend = committedSpend;
        this.spendSharePct = spendSharePct;
        this.deliveredOrders = deliveredOrders;
        this.onTimeRatePct = onTimeRatePct;
        this.defectRatePct = defectRatePct;
        this.totalDamageLossInr = totalDamageLossInr;
        this.reliabilityStatus = reliabilityStatus;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public String getLegalName() {
        return legalName;
    }

    public boolean isActive() {
        return active;
    }

    public long getPoCount() {
        return poCount;
    }

    public BigDecimal getCommittedSpend() {
        return committedSpend;
    }

    public BigDecimal getSpendSharePct() {
        return spendSharePct;
    }

    public long getDeliveredOrders() {
        return deliveredOrders;
    }

    public BigDecimal getOnTimeRatePct() {
        return onTimeRatePct;
    }

    public BigDecimal getDefectRatePct() {
        return defectRatePct;
    }

    public BigDecimal getTotalDamageLossInr() {
        return totalDamageLossInr;
    }

    public ReliabilityStatus getReliabilityStatus() {
        return reliabilityStatus;
    }
}
