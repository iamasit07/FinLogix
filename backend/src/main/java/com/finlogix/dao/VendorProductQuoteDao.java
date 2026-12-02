package com.finlogix.dao;

import com.finlogix.beans.VendorProductQuote;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code vendor_product_quotes}.
 */
public interface VendorProductQuoteDao {

    VendorProductQuote create(VendorProductQuote quote);

    VendorProductQuote upsert(VendorProductQuote quote);

    Optional<VendorProductQuote> findById(UUID quoteId);

    Optional<VendorProductQuote> findByVendorAndProduct(UUID vendorId, UUID productId);

    List<VendorProductQuote> findByProductId(UUID productId);

    List<VendorProductQuote> findByVendorId(UUID vendorId);
}
