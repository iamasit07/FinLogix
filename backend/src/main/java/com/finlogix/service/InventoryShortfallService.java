package com.finlogix.service;

import com.finlogix.dto.ShortfallItemDto;
import com.finlogix.dto.VendorComparisonOptionDto;
import com.finlogix.dto.VendorReliabilityDto;
import java.util.List;
import java.util.UUID;

/**
 * Service contract for low-stock shortfall identification and vendor
 * reliability comparison.
 */
public interface InventoryShortfallService {

    List<ShortfallItemDto> getShortfallsWithVendorComparison();

    List<VendorComparisonOptionDto> getVendorComparisonForProduct(UUID productId);

    List<VendorReliabilityDto> getAllVendorReliabilityScorecards();

    VendorReliabilityDto getVendorReliabilityScorecard(UUID vendorId);
}
