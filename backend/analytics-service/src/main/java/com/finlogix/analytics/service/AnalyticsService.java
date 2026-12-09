package com.finlogix.analytics.service;

import com.finlogix.analytics.dto.AnalyticsSummaryDto;
import com.finlogix.analytics.dto.CategoryValuationDto;
import com.finlogix.analytics.dto.CustomerCreditAuditDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.dto.SkuUnitEconomicsDto;
import com.finlogix.analytics.dto.VendorSpendDto;
import com.finlogix.common.security.ActorContext;
import java.util.List;
import java.util.UUID;

/**
 * Executive analytics, SKU traceability, and RFC-4180 CSV export service
 * contract.
 */
public interface AnalyticsService {

    AnalyticsSummaryDto getAnalyticsSummary(ActorContext actor);

    List<CategoryValuationDto> getCategoryValuations(ActorContext actor);

    List<SkuUnitEconomicsDto> getSkuUnitEconomics(ActorContext actor);

    List<VendorSpendDto> getVendorSpendBreakdown(ActorContext actor);

    List<CustomerCreditAuditDto> getCustomerCreditAudits(ActorContext actor);

    SkuTraceabilityDto getSkuTraceability(UUID productId, ActorContext actor);

    String exportSkuUnitEconomicsCsv(ActorContext actor);
}
