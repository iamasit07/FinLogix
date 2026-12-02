package com.finlogix.dao;

import com.finlogix.dto.VendorComparisonOptionDto;
import com.finlogix.dto.VendorReliabilityDto;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code v_vendor_reliability} and shortfall vendor
 * comparisons.
 */
public interface VendorReliabilityDao {

    Optional<VendorReliabilityDto> findByVendorId(UUID vendorId);

    List<VendorReliabilityDto> findAll();

    List<VendorComparisonOptionDto> findComparisonOptionsForProduct(UUID productId);
}
