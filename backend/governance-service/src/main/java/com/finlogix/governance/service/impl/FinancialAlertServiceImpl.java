package com.finlogix.governance.service.impl;

import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import com.finlogix.governance.client.InventoryClient;
import com.finlogix.governance.dto.FinancialAlertResponse;
import com.finlogix.governance.dto.RepriceProductRequest;
import com.finlogix.governance.dto.RepriceProductResponse;
import com.finlogix.governance.dto.SupplyChainShockRequest;
import com.finlogix.governance.dto.SupplyChainShockResponse;
import com.finlogix.governance.entity.FinancialAlertEntity;
import com.finlogix.governance.repository.FinancialAlertRepository;
import com.finlogix.governance.service.FinancialAlertService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Financial alert management, margin-preserving SKU reprice coordination, and
 * supply-chain shock simulation service.
 */
@Service
public class FinancialAlertServiceImpl implements FinancialAlertService {

    private static final BigDecimal DEFAULT_MARGIN_RATIO = new BigDecimal("0.250000");

    private final FinancialAlertRepository financialAlertRepository;
    private final InventoryClient inventoryClient;

    public FinancialAlertServiceImpl(FinancialAlertRepository financialAlertRepository,
            InventoryClient inventoryClient) {
        this.financialAlertRepository = Objects.requireNonNull(financialAlertRepository,
                "financialAlertRepository must not be null");
        this.inventoryClient = Objects.requireNonNull(inventoryClient, "inventoryClient must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialAlertResponse> getOpenAlerts() {
        return financialAlertRepository.findByStatusOrderByCreatedAtDesc(AlertStatus.OPEN).stream()
                .map(FinancialAlertResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialAlertResponse> getAlerts(AlertStatus status, AlertType alertType, UUID productId,
            UUID vendorId) {
        Specification<FinancialAlertEntity> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (alertType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("alertType"), alertType));
        }
        if (productId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("productId"), productId));
        }
        if (vendorId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("vendorId"), vendorId));
        }
        return financialAlertRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(FinancialAlertResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public FinancialAlertResponse resolveAlert(UUID alertId, ActorContext actor) {
        return transitionAlertStatus(alertId, AlertStatus.RESOLVED, actor);
    }

    @Override
    @Transactional
    public FinancialAlertResponse acknowledgeAlert(UUID alertId, ActorContext actor) {
        return transitionAlertStatus(alertId, AlertStatus.ACKNOWLEDGED, actor);
    }

    private FinancialAlertResponse transitionAlertStatus(UUID alertId, AlertStatus targetStatus, ActorContext actor) {
        ValidationUtils.requireNonNull(alertId, "alertId");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

        FinancialAlertEntity alert = financialAlertRepository.findByIdForUpdate(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("FinancialAlert not found: " + alertId));
        if (alert.getStatus() != AlertStatus.OPEN) {
            throw new InvalidStateTransitionException(
                    "Alert " + alertId + " is already in status " + alert.getStatus());
        }

        alert.setStatus(targetStatus);
        alert.setResolvedBy(actor.getActorId());
        return FinancialAlertResponse.from(financialAlertRepository.saveAndFlush(alert));
    }

    @Override
    @Transactional
    public FinancialAlertResponse resolveAlertWithPriceRevision(UUID alertId, RepriceProductRequest request,
            ActorContext actor) {
        ValidationUtils.requireNonNull(alertId, "alertId");
        ValidationUtils.requireNonNull(request, "repriceProductRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

        BigDecimal scaledPrice = requirePositiveScaledPrice(request.newSellingPrice());

        FinancialAlertEntity alert = financialAlertRepository.findByIdForUpdate(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("FinancialAlert not found: " + alertId));
        if (alert.getStatus() != AlertStatus.OPEN) {
            throw new InvalidStateTransitionException(
                    "Alert " + alertId + " is already in status " + alert.getStatus());
        }
        if (alert.getProductId() == null) {
            throw new BusinessRuleException("Alert " + alertId + " is not linked to a product.");
        }

        inventoryClient.updateSellingPrice(alert.getProductId(),
                new InternalUpdateSellingPriceRequest(scaledPrice, actor.getActorId()));

        alert.setStatus(AlertStatus.RESOLVED);
        alert.setResolvedBy(actor.getActorId());
        alert.setNewValue(scaledPrice);
        return FinancialAlertResponse.from(financialAlertRepository.saveAndFlush(alert));
    }

    @Override
    @Transactional
    public RepriceProductResponse resolvePriceSpikeAndReprice(UUID productId, RepriceProductRequest request,
            ActorContext actor) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(request, "repriceProductRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

        BigDecimal scaledPrice = requirePositiveScaledPrice(request.newSellingPrice());

        InternalProductSummaryDto updatedProduct = inventoryClient.updateSellingPrice(productId,
                new InternalUpdateSellingPriceRequest(scaledPrice, actor.getActorId()));

        List<FinancialAlertEntity> openSpikeAlerts = financialAlertRepository
                .findByProductIdAndAlertTypeAndStatus(productId, AlertType.PRICE_SPIKE_ALERT, AlertStatus.OPEN);
        if (!openSpikeAlerts.isEmpty()) {
            for (FinancialAlertEntity alert : openSpikeAlerts) {
                alert.setStatus(AlertStatus.RESOLVED);
                alert.setResolvedBy(actor.getActorId());
            }
            financialAlertRepository.saveAllAndFlush(openSpikeAlerts);
        }

        return new RepriceProductResponse(productId, updatedProduct.skuCode(), updatedProduct.sellingPrice(),
                openSpikeAlerts.size());
    }

    @Override
    @Transactional(readOnly = true)
    public SupplyChainShockResponse simulateSupplyChainShock(SupplyChainShockRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "supplyChainShockRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

        BigDecimal inflationPct = ValidationUtils.requireNonNegative(request.supplierInflationPct(),
                "supplierInflationPct");
        BigDecimal defectPct = ValidationUtils.requireNonNegative(request.vendorDefectPct(), "vendorDefectPct");
        if (defectPct.compareTo(MoneyUtils.ONE_HUNDRED) >= 0) {
            throw new ValidationException("vendorDefectPct must be < 100.");
        }

        UUID productId = request.productId();
        String skuCode;
        BigDecimal currentCost;
        BigDecimal currentPrice;
        if (productId != null) {
            InternalProductSummaryDto product = inventoryClient.getProduct(productId);
            skuCode = product.skuCode();
            currentCost = MoneyUtils.scale(product.landedCost());
            currentPrice = MoneyUtils.scale(product.sellingPrice());
        } else {
            if (request.currentLandedCost() == null || request.currentSellingPrice() == null) {
                throw new ValidationException("productId is required when baseline cost/price are omitted.");
            }
            skuCode = "SIMULATED-SKU";
            currentCost = MoneyUtils
                    .scale(ValidationUtils.requireNonNegative(request.currentLandedCost(), "currentLandedCost"));
            currentPrice = MoneyUtils
                    .scale(ValidationUtils.requireNonNegative(request.currentSellingPrice(), "currentSellingPrice"));
        }

        BigDecimal inflationMultiplier = BigDecimal.ONE
                .add(MoneyUtils.divideIntermediate(inflationPct, MoneyUtils.ONE_HUNDRED));
        BigDecimal inflatedCostIntermediate = currentCost.multiply(inflationMultiplier);
        BigDecimal inflatedCost = MoneyUtils.scale(inflatedCostIntermediate);

        BigDecimal defectDivisor = BigDecimal.ONE
                .subtract(MoneyUtils.divideIntermediate(defectPct, MoneyUtils.ONE_HUNDRED));
        BigDecimal effectiveUnitCostIntermediate = MoneyUtils.divideIntermediate(inflatedCostIntermediate,
                defectDivisor);
        BigDecimal effectiveUnitCost = MoneyUtils.scale(effectiveUnitCostIntermediate);

        BigDecimal erodedMarginPct = currentPrice.compareTo(BigDecimal.ZERO) > 0
                ? MoneyUtils.divide(
                        currentPrice.subtract(effectiveUnitCostIntermediate).multiply(MoneyUtils.ONE_HUNDRED),
                        currentPrice)
                : MoneyUtils.ZERO;

        BigDecimal baseMarginRatio = computeBaseMarginRatio(currentPrice, currentCost);
        BigDecimal recommendedPrice = MoneyUtils.max(currentPrice,
                MoneyUtils.divide(effectiveUnitCostIntermediate, BigDecimal.ONE.subtract(baseMarginRatio)));

        return new SupplyChainShockResponse(productId, skuCode, currentCost, currentPrice, inflatedCost,
                effectiveUnitCost, erodedMarginPct, recommendedPrice);
    }

    @Override
    @Transactional
    public InternalAlertResponse createAlert(InternalCreateAlertRequest request) {
        ValidationUtils.requireNonNull(request, "createAlertRequest");
        AlertType alertType = ValidationUtils.requireNonNull(request.alertType(), "alertType");
        String title = ValidationUtils.requireNonBlank(request.title(), "title");
        String message = ValidationUtils.requireNonBlank(request.message(), "message");

        if (alertType == AlertType.LOW_STOCK_ALERT && request.productId() != null) {
            Optional<FinancialAlertEntity> existingOpen = financialAlertRepository
                    .findFirstByProductIdAndAlertTypeAndStatusOrderByCreatedAtDesc(request.productId(),
                            AlertType.LOW_STOCK_ALERT, AlertStatus.OPEN);
            if (existingOpen.isPresent()) {
                return toInternalResponse(existingOpen.get());
            }
        }

        FinancialAlertEntity entity = new FinancialAlertEntity();
        entity.setAlertType(alertType);
        entity.setProductId(request.productId());
        entity.setVendorId(request.vendorId());
        entity.setReferenceId(request.referenceId());
        entity.setTitle(title);
        entity.setMessage(message);
        entity.setOldValue(MoneyUtils.scale(request.oldValue()));
        entity.setNewValue(MoneyUtils.scale(request.newValue()));
        entity.setStatus(AlertStatus.OPEN);

        return toInternalResponse(financialAlertRepository.saveAndFlush(entity));
    }

    /**
     * Margin-preserving recommended reprice formula from
     * {@code docs/business-logic.md}:
     * {@code MAX(currentSellingPrice, ROUND(spikeCost / (1 - baseMarginRatio), 2, HALF_UP))},
     * using {@code 0.25} fallback when {@code baseMarginRatio <= 0}.
     */
    public static BigDecimal calculateRecommendedReprice(BigDecimal currentSellingPrice, BigDecimal baseCost,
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
        BigDecimal ratio = MoneyUtils.divideIntermediate(currentSellingPrice.subtract(baseCost), currentSellingPrice);
        return ratio.compareTo(BigDecimal.ZERO) <= 0 ? DEFAULT_MARGIN_RATIO : ratio;
    }

    private static BigDecimal requirePositiveScaledPrice(BigDecimal rawPrice) {
        BigDecimal scaled = MoneyUtils.scale(ValidationUtils.requirePositive(rawPrice, "newSellingPrice"));
        ValidationUtils.requirePositive(scaled, "newSellingPrice");
        return scaled;
    }

    private static InternalAlertResponse toInternalResponse(FinancialAlertEntity entity) {
        return new InternalAlertResponse(
                entity.getAlertId(),
                entity.getAlertType(),
                entity.getProductId(),
                entity.getVendorId(),
                entity.getReferenceId(),
                entity.getTitle(),
                entity.getMessage(),
                entity.getOldValue(),
                entity.getNewValue(),
                entity.getStatus(),
                entity.getResolvedBy(),
                entity.getCreatedAt());
    }
}
