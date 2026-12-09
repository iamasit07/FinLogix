package com.finlogix.analytics.service.impl;

import com.finlogix.analytics.dto.AnalyticsSummaryDto;
import com.finlogix.analytics.dto.CategoryValuationDto;
import com.finlogix.analytics.dto.CustomerCreditAuditDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.dto.SkuUnitEconomicsDto;
import com.finlogix.analytics.dto.VendorSpendDto;
import com.finlogix.analytics.repository.AnalyticsRepository;
import com.finlogix.analytics.service.AnalyticsService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.CsvUtils;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executive analytics and RFC-4180 CSV export service restricted to
 * {@code ROLE_SHOP_OWNER} and {@code ROLE_ACCOUNTANT}.
 */
@Service
@Transactional(readOnly = true)
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final List<String> SKU_CSV_HEADERS = List.of(
            "SKU",
            "Product Description",
            "Sport Category",
            "Available Units",
            "Landed Cost (INR)",
            "Catalog Price (INR)",
            "Unit Margin (%)",
            "Locked Capital (INR)");

    private final AnalyticsRepository analyticsRepository;

    public AnalyticsServiceImpl(AnalyticsRepository analyticsRepository) {
        this.analyticsRepository = Objects.requireNonNull(analyticsRepository,
                "analyticsRepository must not be null");
    }

    @Override
    public AnalyticsSummaryDto getAnalyticsSummary(ActorContext actor) {
        requireExecutiveAccess(actor);

        List<CategoryValuationDto> categories = analyticsRepository.findCategoryValuations();
        List<SkuUnitEconomicsDto> skus = analyticsRepository.findSkuUnitEconomics();
        List<VendorSpendDto> rawVendors = analyticsRepository.findVendorSpendBreakdown();
        List<CustomerCreditAuditDto> creditAudits = normalizeCreditAudits(
                analyticsRepository.findCustomerCreditAudits());

        BigDecimal totalLandedValue = MoneyUtils.ZERO;
        BigDecimal totalCatalogValue = MoneyUtils.ZERO;
        for (CategoryValuationDto category : categories) {
            totalLandedValue = totalLandedValue.add(MoneyUtils.orZero(category.landedValue()));
            totalCatalogValue = totalCatalogValue.add(MoneyUtils.orZero(category.catalogValue()));
        }
        totalLandedValue = MoneyUtils.scale(totalLandedValue);
        totalCatalogValue = MoneyUtils.scale(totalCatalogValue);

        BigDecimal embeddedProfit = MoneyUtils.max(MoneyUtils.ZERO,
                MoneyUtils.scale(totalCatalogValue.subtract(totalLandedValue)));
        BigDecimal portfolioMarginPct = MoneyUtils.isPositive(totalCatalogValue)
                ? MoneyUtils.divide(totalCatalogValue.subtract(totalLandedValue).multiply(MoneyUtils.ONE_HUNDRED),
                        totalCatalogValue)
                : MoneyUtils.ZERO;

        BigDecimal totalCommittedSpend = MoneyUtils.ZERO;
        BigDecimal totalDamageLossInr = MoneyUtils.ZERO;
        for (VendorSpendDto vendor : rawVendors) {
            totalCommittedSpend = totalCommittedSpend.add(MoneyUtils.orZero(vendor.committedSpend()));
            totalDamageLossInr = totalDamageLossInr.add(MoneyUtils.orZero(vendor.totalDamageLossInr()));
        }
        totalCommittedSpend = MoneyUtils.scale(totalCommittedSpend);
        totalDamageLossInr = MoneyUtils.scale(totalDamageLossInr);

        List<VendorSpendDto> vendorSpendBreakdown = normalizeSpendShares(rawVendors, totalCommittedSpend);

        BigDecimal totalOpenB2bExposure = MoneyUtils.ZERO;
        for (CustomerCreditAuditDto audit : creditAudits) {
            totalOpenB2bExposure = totalOpenB2bExposure.add(MoneyUtils.orZero(audit.openExposure()));
        }
        totalOpenB2bExposure = MoneyUtils.scale(totalOpenB2bExposure);

        BigDecimal discountLeakage = MoneyUtils.orZero(analyticsRepository.calculateDiscountLeakage());

        return new AnalyticsSummaryDto(
                totalLandedValue,
                totalCatalogValue,
                embeddedProfit,
                portfolioMarginPct,
                discountLeakage,
                totalCommittedSpend,
                totalDamageLossInr,
                totalOpenB2bExposure,
                analyticsRepository.countActiveProducts(),
                analyticsRepository.countLowStockProducts(),
                analyticsRepository.countOpenAlerts(),
                analyticsRepository.countPendingApprovals(),
                categories,
                vendorSpendBreakdown,
                creditAudits,
                skus);
    }

    @Override
    public List<CategoryValuationDto> getCategoryValuations(ActorContext actor) {
        requireExecutiveAccess(actor);
        return analyticsRepository.findCategoryValuations();
    }

    @Override
    public List<SkuUnitEconomicsDto> getSkuUnitEconomics(ActorContext actor) {
        requireExecutiveAccess(actor);
        return analyticsRepository.findSkuUnitEconomics();
    }

    @Override
    public List<VendorSpendDto> getVendorSpendBreakdown(ActorContext actor) {
        requireExecutiveAccess(actor);
        List<VendorSpendDto> rawVendors = analyticsRepository.findVendorSpendBreakdown();
        BigDecimal totalCommittedSpend = MoneyUtils.ZERO;
        for (VendorSpendDto vendor : rawVendors) {
            totalCommittedSpend = totalCommittedSpend.add(MoneyUtils.orZero(vendor.committedSpend()));
        }
        return normalizeSpendShares(rawVendors, MoneyUtils.scale(totalCommittedSpend));
    }

    @Override
    public List<CustomerCreditAuditDto> getCustomerCreditAudits(ActorContext actor) {
        requireExecutiveAccess(actor);
        return normalizeCreditAudits(analyticsRepository.findCustomerCreditAudits());
    }

    @Override
    public SkuTraceabilityDto getSkuTraceability(UUID productId, ActorContext actor) {
        ValidationUtils.requireNonNull(productId, "productId");
        requireExecutiveAccess(actor);
        return analyticsRepository.findSkuTraceability(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found for traceability: " + productId));
    }

    @Override
    public String exportSkuUnitEconomicsCsv(ActorContext actor) {
        requireExecutiveAccess(actor);
        List<SkuUnitEconomicsDto> skus = analyticsRepository.findSkuUnitEconomics();

        List<String> rows = new ArrayList<>(skus.size() + 1);
        rows.add(CsvUtils.formatRow(SKU_CSV_HEADERS));

        for (SkuUnitEconomicsDto sku : skus) {
            BigDecimal landedCost = MoneyUtils.orZero(sku.landedCost());
            BigDecimal sellingPrice = MoneyUtils.orZero(sku.sellingPrice());
            BigDecimal unitMarginPct = MoneyUtils.isPositive(sellingPrice)
                    ? MoneyUtils.divide(sellingPrice.subtract(landedCost).multiply(MoneyUtils.ONE_HUNDRED), sellingPrice)
                    : MoneyUtils.ZERO;
            BigDecimal lockedCapital = MoneyUtils.multiply(BigDecimal.valueOf(sku.availableQty()), landedCost);

            rows.add(CsvUtils.formatRow(List.of(
                    sku.skuCode(),
                    sku.productName(),
                    sku.sportCategory(),
                    Integer.toString(sku.availableQty()),
                    landedCost.toPlainString(),
                    sellingPrice.toPlainString(),
                    unitMarginPct.toPlainString(),
                    lockedCapital.toPlainString())));
        }
        return String.join("\r\n", rows);
    }

    private static void requireExecutiveAccess(ActorContext actor) {
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
    }

    private static List<VendorSpendDto> normalizeSpendShares(List<VendorSpendDto> rawVendors,
            BigDecimal totalCommittedSpend) {
        List<VendorSpendDto> result = new ArrayList<>(rawVendors.size());
        boolean hasSpend = MoneyUtils.isPositive(totalCommittedSpend);
        for (VendorSpendDto vendor : rawVendors) {
            BigDecimal committed = MoneyUtils.orZero(vendor.committedSpend());
            BigDecimal sharePct = hasSpend
                    ? MoneyUtils.divide(committed.multiply(MoneyUtils.ONE_HUNDRED), totalCommittedSpend)
                    : MoneyUtils.ZERO;
            result.add(new VendorSpendDto(
                    vendor.vendorId(),
                    vendor.legalName(),
                    vendor.active(),
                    vendor.poCount(),
                    committed,
                    sharePct,
                    vendor.deliveredOrders(),
                    MoneyUtils.orZero(vendor.onTimeRatePct()),
                    MoneyUtils.orZero(vendor.defectRatePct()),
                    MoneyUtils.orZero(vendor.totalDamageLossInr()),
                    vendor.reliabilityStatus()));
        }
        return result;
    }

    private static List<CustomerCreditAuditDto> normalizeCreditAudits(List<CustomerCreditAuditDto> rawAudits) {
        List<CustomerCreditAuditDto> result = new ArrayList<>(rawAudits.size());
        for (CustomerCreditAuditDto audit : rawAudits) {
            BigDecimal creditLimit = MoneyUtils.orZero(audit.creditLimit());
            BigDecimal openExposure = MoneyUtils.orZero(audit.openExposure());
            BigDecimal remainingHeadroom = MoneyUtils.scale(creditLimit.subtract(openExposure));
            BigDecimal utilizationPct = MoneyUtils.isPositive(creditLimit)
                    ? MoneyUtils.divide(openExposure.multiply(MoneyUtils.ONE_HUNDRED), creditLimit)
                    : MoneyUtils.ZERO;
            result.add(new CustomerCreditAuditDto(
                    audit.customerId(),
                    audit.companyName(),
                    audit.customerType(),
                    audit.status(),
                    creditLimit,
                    openExposure,
                    remainingHeadroom,
                    utilizationPct,
                    MoneyUtils.orZero(audit.cumulativeDiscountGranted()),
                    audit.openOrderCount()));
        }
        return result;
    }
}
