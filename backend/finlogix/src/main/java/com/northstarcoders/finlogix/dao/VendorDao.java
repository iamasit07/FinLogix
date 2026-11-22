package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.Vendor;
import com.northstarcoders.finlogix.model.VendorProductQuote;
import com.northstarcoders.finlogix.model.VendorReliability;

import java.util.List;
import java.util.Optional;

public interface VendorDao {
    Vendor create(Vendor vendor);
    Optional<Vendor> getById(long id);
    Optional<Vendor> getByGstin(String gstin);
    List<Vendor> findActiveVendors();
    void update(Vendor vendor);
    void setActive(long vendorId, boolean active);

    // vendor_product_quote
    VendorProductQuote upsertQuote(VendorProductQuote quote);
    List<VendorProductQuote> findQuoteByProductId(long productId);

    // v_vendor_reliability (read-only view)
    Optional<VendorReliability> findReliabilityByVendorId(long vendorId);
    List<VendorReliability> findAllReliabilities();
    List<VendorReliability> findHighRiskVendors();
}
