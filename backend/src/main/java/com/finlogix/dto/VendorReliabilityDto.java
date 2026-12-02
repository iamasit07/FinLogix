package com.finlogix.dto;

import com.finlogix.enums.ReliabilityStatus;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Scorecard DTO mapped from the PostgreSQL {@code v_vendor_reliability} view.
 */
public class VendorReliabilityDto {

    private final UUID vendorId;
    private final String legalName;
    private final long deliveredOrders;
    private final BigDecimal avgLateDays;
    private final BigDecimal onTimeRatePct;
    private final BigDecimal defectRatePct;
    private final BigDecimal totalDamageLossInr;
    private final ReliabilityStatus reliabilityStatus;

    public VendorReliabilityDto(UUID vendorId,
                                String legalName,
                                long deliveredOrders,
                                BigDecimal avgLateDays,
                                BigDecimal onTimeRatePct,
                                BigDecimal defectRatePct,
                                BigDecimal totalDamageLossInr,
                                ReliabilityStatus reliabilityStatus) {
        this.vendorId = vendorId;
        this.legalName = legalName;
        this.deliveredOrders = deliveredOrders;
        this.avgLateDays = avgLateDays;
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

    public long getDeliveredOrders() {
        return deliveredOrders;
    }

    public BigDecimal getAvgLateDays() {
        return avgLateDays;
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
