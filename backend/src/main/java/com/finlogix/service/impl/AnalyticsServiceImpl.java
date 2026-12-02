package com.finlogix.service.impl;

import com.finlogix.config.TransactionManager;
import com.finlogix.dao.AnalyticsDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.AnalyticsSummaryDto;
import com.finlogix.dto.CategoryValuationDto;
import com.finlogix.dto.CustomerCreditAuditDto;
import com.finlogix.dto.SkuTraceabilityDto;
import com.finlogix.dto.SkuUnitEconomicsDto;
import com.finlogix.dto.VendorSpendDto;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.AnalyticsService;
import com.finlogix.util.CsvUtils;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Constructor-injected executive analytics and CSV reporting service.
 * Restricted to {@code ROLE_SHOP_OWNER} (L1) and {@code ROLE_ACCOUNTANT} (L2).
 */
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final List<String> SKU_CSV_HEADERS = List.of(
            "SKU",
            "Product Description",
            "Sport Category",
            "Available Units",
            "Landed Cost (INR)",
            "Catalog Price (INR)",
            "Unit Margin (%)",
            "Locked Capital (INR)"
    );

    private final AnalyticsDao analyticsDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public AnalyticsServiceImpl(AnalyticsDao analyticsDao,
                                UserDao userDao,
                                TransactionManager transactionManager) {
        this.analyticsDao = Objects.requireNonNull(analyticsDao, "analyticsDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public AnalyticsSummaryDto getAnalyticsSummary(UUID actingUserId) {
        return transactionManager.executeInTransaction(() -> {
            requireExecutiveAnalyticsAccess(actingUserId);

            List<CategoryValuationDto> categories = analyticsDao.findCategoryValuations();
            List<SkuUnitEconomicsDto> skus = analyticsDao.findSkuUnitEconomics();
            List<VendorSpendDto> rawVendors = analyticsDao.findVendorSpendBreakdown();
            List<CustomerCreditAuditDto> creditAudits = analyticsDao.findCustomerCreditAudits();

            BigDecimal totalLandedValue = MoneyUtils.ZERO;
            BigDecimal totalCatalogValue = MoneyUtils.ZERO;
            for (CategoryValuationDto category : categories) {
                totalLandedValue = totalLandedValue.add(MoneyUtils.orZero(category.getLandedValue()));
                totalCatalogValue = totalCatalogValue.add(MoneyUtils.orZero(category.getCatalogValue()));
            }
            totalLandedValue = MoneyUtils.scale(totalLandedValue);
            totalCatalogValue = MoneyUtils.scale(totalCatalogValue);

            BigDecimal embeddedProfit = MoneyUtils.max(
                    MoneyUtils.ZERO,
                    MoneyUtils.scale(totalCatalogValue.subtract(totalLandedValue)));
            BigDecimal portfolioMarginPct = MoneyUtils.isPositive(totalCatalogValue)
                    ? MoneyUtils.divide(
                            totalCatalogValue.subtract(totalLandedValue).multiply(MoneyUtils.ONE_HUNDRED),
                            totalCatalogValue)
                    : MoneyUtils.ZERO;

            BigDecimal totalCommittedSpend = MoneyUtils.ZERO;
            BigDecimal totalDamageLossInr = MoneyUtils.ZERO;
            for (VendorSpendDto vendor : rawVendors) {
                totalCommittedSpend = totalCommittedSpend.add(MoneyUtils.orZero(vendor.getCommittedSpend()));
                totalDamageLossInr = totalDamageLossInr.add(MoneyUtils.orZero(vendor.getTotalDamageLossInr()));
            }
            totalCommittedSpend = MoneyUtils.scale(totalCommittedSpend);
            totalDamageLossInr = MoneyUtils.scale(totalDamageLossInr);

            List<VendorSpendDto> vendorSpendBreakdown = normalizeSpendShares(rawVendors, totalCommittedSpend);

            BigDecimal totalOpenB2bExposure = MoneyUtils.ZERO;
            for (CustomerCreditAuditDto audit : creditAudits) {
                totalOpenB2bExposure = totalOpenB2bExposure.add(MoneyUtils.orZero(audit.getOpenExposure()));
            }
            totalOpenB2bExposure = MoneyUtils.scale(totalOpenB2bExposure);

            BigDecimal discountLeakage = MoneyUtils.orZero(analyticsDao.calculateDiscountLeakage());

            return new AnalyticsSummaryDto(
                    totalLandedValue,
                    totalCatalogValue,
                    embeddedProfit,
                    portfolioMarginPct,
                    discountLeakage,
                    totalCommittedSpend,
                    totalDamageLossInr,
                    totalOpenB2bExposure,
                    analyticsDao.countActiveProducts(),
                    analyticsDao.countLowStockProducts(),
                    analyticsDao.countOpenAlerts(),
                    analyticsDao.countPendingApprovals(),
                    categories,
                    vendorSpendBreakdown,
                    creditAudits,
                    skus
            );
        });
    }

    @Override
    public SkuTraceabilityDto getSkuTraceability(UUID productId, UUID actingUserId) {
        ValidationUtils.requireNonNull(productId, "productId");
        return transactionManager.executeInTransaction(() -> {
            requireExecutiveAnalyticsAccess(actingUserId);
            return analyticsDao.findSkuTraceability(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found for traceability: " + productId));
        });
    }

    @Override
    public String exportSkuUnitEconomicsCsv(UUID actingUserId) {
        return transactionManager.executeInTransaction(() -> {
            requireExecutiveAnalyticsAccess(actingUserId);
            List<SkuUnitEconomicsDto> skus = analyticsDao.findSkuUnitEconomics();

            List<String> rows = new ArrayList<>(skus.size() + 1);
            rows.add(CsvUtils.formatRow(SKU_CSV_HEADERS));

            for (SkuUnitEconomicsDto sku : skus) {
                BigDecimal landedCost = MoneyUtils.orZero(sku.getLandedCost());
                BigDecimal sellingPrice = MoneyUtils.orZero(sku.getSellingPrice());
                BigDecimal unitMarginPct = MoneyUtils.isPositive(sellingPrice)
                        ? MoneyUtils.divide(
                                sellingPrice.subtract(landedCost).multiply(MoneyUtils.ONE_HUNDRED),
                                sellingPrice)
                        : MoneyUtils.ZERO;
                BigDecimal lockedCapital = MoneyUtils.multiply(
                        BigDecimal.valueOf(sku.getAvailableQty()),
                        landedCost);

                rows.add(CsvUtils.formatRow(List.of(
                        sku.getSkuCode(),
                        sku.getProductName(),
                        sku.getSportCategory(),
                        Integer.toString(sku.getAvailableQty()),
                        landedCost.toPlainString(),
                        sellingPrice.toPlainString(),
                        unitMarginPct.toPlainString(),
                        lockedCapital.toPlainString()
                )));
            }
            return String.join("\r\n", rows);
        });
    }

    private void requireExecutiveAnalyticsAccess(UUID actingUserId) {
        AuthorizationSupport.requireActiveActorWithAnyRole(
                userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
    }

    private List<VendorSpendDto> normalizeSpendShares(List<VendorSpendDto> rawVendors, BigDecimal totalCommittedSpend) {
        List<VendorSpendDto> result = new ArrayList<>(rawVendors.size());
        boolean hasSpend = MoneyUtils.isPositive(totalCommittedSpend);
        for (VendorSpendDto vendor : rawVendors) {
            BigDecimal committed = MoneyUtils.orZero(vendor.getCommittedSpend());
            BigDecimal sharePct = hasSpend
                    ? MoneyUtils.divide(committed.multiply(MoneyUtils.ONE_HUNDRED), totalCommittedSpend)
                    : MoneyUtils.ZERO;
            result.add(new VendorSpendDto(
                    vendor.getVendorId(),
                    vendor.getLegalName(),
                    vendor.isActive(),
                    vendor.getPoCount(),
                    committed,
                    sharePct,
                    vendor.getDeliveredOrders(),
                    MoneyUtils.orZero(vendor.getOnTimeRatePct()),
                    MoneyUtils.orZero(vendor.getDefectRatePct()),
                    MoneyUtils.orZero(vendor.getTotalDamageLossInr()),
                    vendor.getReliabilityStatus()
            ));
        }
        return result;
    }
}
