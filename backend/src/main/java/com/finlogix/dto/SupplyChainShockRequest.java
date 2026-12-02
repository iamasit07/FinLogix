package com.finlogix.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Input parameters for running a supplier-inflation and vendor-defect shock simulation.
 */
public class SupplyChainShockRequest {

    private UUID productId;
    private BigDecimal supplierInflationPct;
    private BigDecimal vendorDefectPct;

    public SupplyChainShockRequest() {
    }

    public SupplyChainShockRequest(UUID productId,
                                   BigDecimal supplierInflationPct,
                                   BigDecimal vendorDefectPct) {
        this.productId = productId;
        this.supplierInflationPct = supplierInflationPct;
        this.vendorDefectPct = vendorDefectPct;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public BigDecimal getSupplierInflationPct() {
        return supplierInflationPct;
    }

    public void setSupplierInflationPct(BigDecimal supplierInflationPct) {
        this.supplierInflationPct = supplierInflationPct;
    }

    public BigDecimal getVendorDefectPct() {
        return vendorDefectPct;
    }

    public void setVendorDefectPct(BigDecimal vendorDefectPct) {
        this.vendorDefectPct = vendorDefectPct;
    }
}
