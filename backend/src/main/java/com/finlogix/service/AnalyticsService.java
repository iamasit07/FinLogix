package com.finlogix.service;

import com.finlogix.dto.AnalyticsSummaryDto;
import com.finlogix.dto.SkuTraceabilityDto;
import java.util.UUID;

/**
 * Executive analytics, SKU traceability, and RFC-4180 CSV export service
 * contract.
 */
public interface AnalyticsService {

    AnalyticsSummaryDto getAnalyticsSummary(UUID actingUserId);

    SkuTraceabilityDto getSkuTraceability(UUID productId, UUID actingUserId);

    String exportSkuUnitEconomicsCsv(UUID actingUserId);
}
