package com.finlogix.dao;

import com.finlogix.dto.CategoryValuationDto;
import com.finlogix.dto.CustomerCreditAuditDto;
import com.finlogix.dto.SkuTraceabilityDto;
import com.finlogix.dto.SkuUnitEconomicsDto;
import com.finlogix.dto.VendorSpendDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only cross-domain reporting and SKU traceability data access contract.
 */
public interface AnalyticsDao {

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
