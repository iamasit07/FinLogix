package com.finlogix.procurement.service;

import com.finlogix.procurement.dto.ShortfallItemDto;
import com.finlogix.procurement.dto.VendorComparisonOptionDto;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import java.util.List;
import java.util.UUID;

/**
 * Stock shortfall and quality-adjusted vendor comparison service.
 */
public interface InventoryShortfallService {

    List<ShortfallItemDto> getShortfallsWithVendorComparison();

    List<VendorComparisonOptionDto> getVendorComparisonForProduct(UUID productId);

    List<VendorReliabilityDto> getAllVendorReliabilityScorecards();

    VendorReliabilityDto getVendorReliabilityScorecard(UUID vendorId);
}
