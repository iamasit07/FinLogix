package com.finlogix.procurement.repository;

import com.finlogix.procurement.dto.VendorReliabilityDto;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Native SQL query repository reading the PostgreSQL
 * {@code v_vendor_reliability} scorecard view.
 */
public interface VendorReliabilityRepository {

    Optional<VendorReliabilityDto> findByVendorId(UUID vendorId);

    List<VendorReliabilityDto> findAll();
}
