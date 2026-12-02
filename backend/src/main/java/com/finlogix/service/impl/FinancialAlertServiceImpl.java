package com.finlogix.service.impl;

import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.Product;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.FinancialAlertDao;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.FinancialAlertResponse;
import com.finlogix.dto.RepriceProductRequest;
import com.finlogix.dto.SupplyChainShockRequest;
import com.finlogix.dto.SupplyChainShockResponse;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.FinancialAlertService;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Constructor-injected financial alert management, margin-preserving reprice calculation,
 * and supply-chain shock simulation service.
 */
public class FinancialAlertServiceImpl implements FinancialAlertService {

    private static final BigDecimal DEFAULT_MARGIN_RATIO = new BigDecimal("0.250000");

    private final FinancialAlertDao financialAlertDao;
    private final ProductDao productDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public FinancialAlertServiceImpl(FinancialAlertDao financialAlertDao,
                                     ProductDao productDao,
                                     UserDao userDao,
                                     TransactionManager transactionManager) {
        this.financialAlertDao = Objects.requireNonNull(financialAlertDao, "financialAlertDao must not be null");
        this.productDao = Objects.requireNonNull(productDao, "productDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public List<FinancialAlertResponse> getOpenAlerts() {
        return financialAlertDao.findByStatus(AlertStatus.OPEN).stream()
                .map(FinancialAlertResponse::from)
                .toList();
    }

    @Override
    public List<FinancialAlertResponse> getAlerts(AlertStatus status,
                                                  AlertType alertType,
                                                  UUID productId,
                                                  UUID vendorId) {
        return financialAlertDao.findFiltered(status, alertType, productId, vendorId).stream()
                .map(FinancialAlertResponse::from)
                .toList();
    }

    @Override
    public FinancialAlertResponse resolveAlert(UUID alertId, UUID actingUserId) {
        return transitionAlertStatus(alertId, AlertStatus.RESOLVED, actingUserId);
    }

    @Override
    public FinancialAlertResponse acknowledgeAlert(UUID alertId, UUID actingUserId) {
        return transitionAlertStatus(alertId, AlertStatus.ACKNOWLEDGED, actingUserId);
    }

    private FinancialAlertResponse transitionAlertStatus(UUID alertId,
                                                         AlertStatus targetStatus,
                                                         UUID actingUserId) {
        ValidationUtils.requireNonNull(alertId, "alertId");
        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

            FinancialAlert alert = financialAlertDao.findByIdForUpdate(alertId)
                    .orElseThrow(() -> new ResourceNotFoundException("FinancialAlert not found: " + alertId));
            if (alert.getStatus() != AlertStatus.OPEN) {
                throw new InvalidStateTransitionException(
                        "Alert " + alertId + " is already in status " + alert.getStatus());
            }

            return FinancialAlertResponse.from(
                    financialAlertDao.updateStatus(alertId, targetStatus, actingUserId));
        });
    }

    @Override
    public FinancialAlertResponse resolveAlertWithPriceRevision(UUID alertId,
                                                                RepriceProductRequest request,
                                                                UUID actingUserId) {
        ValidationUtils.requireNonNull(alertId, "alertId");
        ValidationUtils.requireNonNull(request, "repriceProductRequest");
        BigDecimal scaledPrice = MoneyUtils.scale(
                ValidationUtils.requirePositive(request.getNewSellingPrice(), "newSellingPrice"));

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

            FinancialAlert alert = financialAlertDao.findByIdForUpdate(alertId)
                    .orElseThrow(() -> new ResourceNotFoundException("FinancialAlert not found: " + alertId));
            if (alert.getStatus() != AlertStatus.OPEN) {
                throw new InvalidStateTransitionException(
                        "Alert " + alertId + " is already in status " + alert.getStatus());
            }
            if (alert.getProductId() == null) {
                throw new BusinessRuleException("Alert " + alertId + " is not linked to a product.");
            }

            Product product = productDao.findByIdForUpdate(alert.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + alert.getProductId()));
            product.setSellingPrice(scaledPrice);
            productDao.update(product);

            FinancialAlert updated = financialAlertDao.updateResolution(
                    alertId, AlertStatus.RESOLVED, actingUserId, scaledPrice);
            return FinancialAlertResponse.from(updated);
        });
    }

    @Override
    public BigDecimal resolvePriceSpikeAndReprice(UUID productId, BigDecimal newSellingPrice, UUID actingUserId) {
        ValidationUtils.requireNonNull(productId, "productId");
        BigDecimal scaledPrice = MoneyUtils.scale(
                ValidationUtils.requirePositive(newSellingPrice, "newSellingPrice"));

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

            Product product = productDao.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

            product.setSellingPrice(scaledPrice);
            Product updated = productDao.update(product);

            financialAlertDao.resolveOpenAlertsForProduct(productId, AlertType.PRICE_SPIKE_ALERT, actingUserId);
            return updated.getSellingPrice();
        });
    }

    @Override
    public SupplyChainShockResponse simulateSupplyChainShock(SupplyChainShockRequest request) {
        ValidationUtils.requireNonNull(request, "supplyChainShockRequest");
        UUID productId = ValidationUtils.requireNonNull(request.getProductId(), "productId");
        BigDecimal inflationPct = ValidationUtils.requireNonNegative(
                request.getSupplierInflationPct(), "supplierInflationPct");
        BigDecimal defectPct = ValidationUtils.requireNonNegative(
                request.getVendorDefectPct(), "vendorDefectPct");
        if (defectPct.compareTo(MoneyUtils.ONE_HUNDRED) >= 0) {
            throw new ValidationException("vendorDefectPct must be < 100.");
        }

        Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        BigDecimal currentCost = MoneyUtils.scale(product.getLandedCost());
        BigDecimal currentPrice = MoneyUtils.scale(product.getSellingPrice());

        BigDecimal inflationMultiplier = BigDecimal.ONE.add(
                MoneyUtils.divideIntermediate(inflationPct, MoneyUtils.ONE_HUNDRED));
        BigDecimal inflatedCostIntermediate = currentCost.multiply(inflationMultiplier);
        BigDecimal inflatedCost = MoneyUtils.scale(inflatedCostIntermediate);

        BigDecimal defectDivisor = BigDecimal.ONE.subtract(
                MoneyUtils.divideIntermediate(defectPct, MoneyUtils.ONE_HUNDRED));
        BigDecimal effectiveUnitCostIntermediate = MoneyUtils.divideIntermediate(
                inflatedCostIntermediate, defectDivisor);
        BigDecimal effectiveUnitCost = MoneyUtils.scale(effectiveUnitCostIntermediate);

        BigDecimal erodedMarginPct = currentPrice.compareTo(BigDecimal.ZERO) > 0
                ? MoneyUtils.divide(
                        currentPrice.subtract(effectiveUnitCostIntermediate).multiply(MoneyUtils.ONE_HUNDRED),
                        currentPrice)
                : MoneyUtils.ZERO;

        BigDecimal baseMarginRatio = computeBaseMarginRatio(currentPrice, currentCost);
        BigDecimal recommendedPrice = MoneyUtils.max(
                currentPrice,
                MoneyUtils.divide(effectiveUnitCostIntermediate, BigDecimal.ONE.subtract(baseMarginRatio)));

        return new SupplyChainShockResponse(
                product.getProductId(),
                product.getSkuCode(),
                currentCost,
                currentPrice,
                inflatedCost,
                effectiveUnitCost,
                erodedMarginPct,
                recommendedPrice
        );
    }

    /**
     * Margin-preserving recommended reprice formula from {@code docs/business-logic.md}:
     * {@code MAX(currentSellingPrice, ROUND(spikeCost / (1 - baseMarginRatio), 2, HALF_UP))},
     * using {@code 0.25} fallback when {@code baseMarginRatio <= 0}.
     */
    public static BigDecimal calculateRecommendedReprice(BigDecimal currentSellingPrice,
                                                         BigDecimal baseCost,
                                                         BigDecimal spikeCost) {
        ValidationUtils.requireNonNegative(currentSellingPrice, "currentSellingPrice");
        ValidationUtils.requireNonNegative(baseCost, "baseCost");
        ValidationUtils.requirePositive(spikeCost, "spikeCost");

        BigDecimal baseMarginRatio = computeBaseMarginRatio(currentSellingPrice, baseCost);
        BigDecimal target = MoneyUtils.divide(spikeCost, BigDecimal.ONE.subtract(baseMarginRatio));
        return MoneyUtils.max(currentSellingPrice, target);
    }

    private static BigDecimal computeBaseMarginRatio(BigDecimal currentSellingPrice, BigDecimal baseCost) {
        if (currentSellingPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return DEFAULT_MARGIN_RATIO;
        }
        BigDecimal ratio = MoneyUtils.divideIntermediate(
                currentSellingPrice.subtract(baseCost), currentSellingPrice);
        return ratio.compareTo(BigDecimal.ZERO) <= 0 ? DEFAULT_MARGIN_RATIO : ratio;
    }
}
