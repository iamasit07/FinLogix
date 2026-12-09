package com.finlogix.inventory.dto;

import com.finlogix.common.util.MoneyUtils;
import com.finlogix.inventory.entity.ProductEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Public REST response DTO representing a catalog product, masking
 * {@code landedCost} (and derived {@code unitMarginPct}) for Sales-only
 * actors.
 */
public record ProductResponse(
        UUID productId,
        String skuCode,
        String productName,
        String brand,
        String sportCategory,
        String sizeSpec,
        String unitOfMeasure,
        int availableQty,
        int safetyBuffer,
        int reorderPoint,
        BigDecimal landedCost,
        BigDecimal sellingPrice,
        BigDecimal unitMarginPct,
        boolean lowStock,
        long version,
        boolean active,
        OffsetDateTime updatedAt) {

    public static ProductResponse from(ProductEntity product, boolean maskCost) {
        BigDecimal selling = MoneyUtils.orZero(product.getSellingPrice());
        BigDecimal cost = MoneyUtils.orZero(product.getLandedCost());
        BigDecimal marginPct = selling.compareTo(BigDecimal.ZERO) > 0
                ? MoneyUtils.divide(selling.subtract(cost).multiply(MoneyUtils.ONE_HUNDRED), selling)
                : MoneyUtils.ZERO;
        boolean isLowStock = product.isActive() && product.getAvailableQty() < product.getReorderPoint();

        return new ProductResponse(
                product.getProductId(),
                product.getSkuCode(),
                product.getProductName(),
                product.getBrand(),
                product.getSportCategory(),
                product.getSizeSpec(),
                product.getUnitOfMeasure(),
                product.getAvailableQty(),
                product.getSafetyBuffer(),
                product.getReorderPoint(),
                maskCost ? null : cost,
                selling,
                maskCost ? null : marginPct,
                isLowStock,
                product.getVersion(),
                product.isActive(),
                product.getUpdatedAt());
    }
}
