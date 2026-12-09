package com.finlogix.analytics.repository;

import com.finlogix.analytics.dto.CategoryValuationDto;
import com.finlogix.analytics.dto.CustomerCreditAuditDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.dto.SkuUnitEconomicsDto;
import com.finlogix.analytics.dto.VendorSpendDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only native SQL repository contract for executive reporting, spend
 * concentration, B2B credit audits, and end-to-end SKU traceability.
 */
public interface AnalyticsRepository {

    List<CategoryValuationDto> findCategoryValuations();

    List<SkuUnitEconomicsDto> findSkuUnitEconomics();

    BigDecimal calculateDiscountLeakage();

    List<VendorSpendDto> findVendorSpendBreakdown();

    List<CustomerCreditAuditDto> findCustomerCreditAudits();

    long countActiveProducts();

    long countLowStockProducts();

    long countOpenAlerts();

    long countPendingApprovals();

    Optional<SkuTraceabilityDto> findSkuTraceability(UUID productId);
}
