package com.finlogix.service.impl;

import com.finlogix.beans.Product;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.VendorReliabilityDao;
import com.finlogix.dto.ShortfallItemDto;
import com.finlogix.dto.VendorComparisonOptionDto;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.InventoryShortfallService;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Constructor-injected shortfall comparison and vendor reliability service.
 */
public class InventoryShortfallServiceImpl implements InventoryShortfallService {

    private final ProductDao productDao;
    private final VendorReliabilityDao vendorReliabilityDao;

    public InventoryShortfallServiceImpl(ProductDao productDao, VendorReliabilityDao vendorReliabilityDao) {
        this.productDao = Objects.requireNonNull(productDao, "productDao must not be null");
        this.vendorReliabilityDao = Objects.requireNonNull(
                vendorReliabilityDao, "vendorReliabilityDao must not be null");
    }

    @Override
    public List<ShortfallItemDto> getShortfallsWithVendorComparison() {
        List<Product> shortfalls = productDao.findShortfalls();
        return shortfalls.stream()
                .map(product -> new ShortfallItemDto(
                        product.getProductId(),
                        product.getSkuCode(),
                        product.getProductName(),
                        product.getSportCategory(),
                        product.getAvailableQty(),
                        product.getSafetyBuffer(),
                        product.getReorderPoint(),
                        Math.max(0, product.getReorderPoint() - product.getAvailableQty()),
                        product.getLandedCost(),
                        vendorReliabilityDao.findComparisonOptionsForProduct(product.getProductId())
                ))
                .toList();
    }

    @Override
    public List<VendorComparisonOptionDto> getVendorComparisonForProduct(UUID productId) {
        ValidationUtils.requireNonNull(productId, "productId");
        if (!productDao.existsById(productId)) {
            throw new ResourceNotFoundException("Product not found: " + productId);
        }
        return vendorReliabilityDao.findComparisonOptionsForProduct(productId);
    }

    @Override
    public List<VendorReliabilityDto> getAllVendorReliabilityScorecards() {
        return vendorReliabilityDao.findAll();
    }

    @Override
    public VendorReliabilityDto getVendorReliabilityScorecard(UUID vendorId) {
        ValidationUtils.requireNonNull(vendorId, "vendorId");
        return vendorReliabilityDao.findByVendorId(vendorId)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor scorecard not found: " + vendorId));
    }

    /**
     * Computes quality-adjusted effective unit cost: {@code quotedUnitPrice / (1 - defectRatePct / 100)}.
     * Returns {@code null} when {@code defectRatePct >= 100%}.
     */
    public static BigDecimal calculateEffectiveUnitCost(BigDecimal quotedUnitPrice, BigDecimal defectRatePct) {
        ValidationUtils.requirePositive(quotedUnitPrice, "quotedUnitPrice");
        ValidationUtils.requireNonNegative(defectRatePct, "defectRatePct");
        BigDecimal defectFraction = MoneyUtils.divideIntermediate(defectRatePct, MoneyUtils.ONE_HUNDRED);
        BigDecimal divisor = BigDecimal.ONE.subtract(defectFraction);
        if (divisor.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return MoneyUtils.divide(quotedUnitPrice, divisor);
    }
}
