package com.finlogix.inventory.service.impl;

import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalProductBatchRequest;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
import com.finlogix.common.dto.internal.InternalUpdateSellingPriceRequest;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
import com.finlogix.inventory.dto.AdjustStockRequest;
import com.finlogix.inventory.dto.CreateProductRequest;
import com.finlogix.inventory.dto.ProductResponse;
import com.finlogix.inventory.dto.UpdateProductRequest;
import com.finlogix.inventory.entity.ProductEntity;
import com.finlogix.inventory.repository.ProductRepository;
import com.finlogix.inventory.service.ProductService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single-shop product catalog and stock ledger service enforcing RBAC,
 * {@code ROLE_SALES_OFFICER} landed-cost masking, JPA optimistic locking, and
 * deadlock-free pessimistic stock mutations.
 */
@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;

    public ProductServiceImpl(ProductRepository productRepository) {
        this.productRepository = Objects.requireNonNull(productRepository, "productRepository must not be null");
    }

    @Override
    @Transactional
    public ProductResponse createProduct(CreateProductRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "createProductRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER);

        String skuCode = ValidationUtils.requireNonBlank(request.skuCode(), "skuCode");
        String productName = ValidationUtils.requireNonBlank(request.productName(), "productName");
        String brand = ValidationUtils.requireNonBlank(request.brand(), "brand");
        String sportCategory = ValidationUtils.requireNonBlank(request.sportCategory(), "sportCategory");
        String sizeSpec = normalizeOptionalText(request.sizeSpec());
        String unitOfMeasure = request.unitOfMeasure() == null
                ? "PCS"
                : ValidationUtils.requireNonBlank(request.unitOfMeasure(), "unitOfMeasure");

        int availableQty = ValidationUtils.requireNonNegative(request.availableQty(), "availableQty");
        int safetyBuffer = ValidationUtils.requireNonNegative(request.safetyBuffer(), "safetyBuffer");
        int reorderPoint = ValidationUtils.requireNonNegative(request.reorderPoint(), "reorderPoint");
        BigDecimal landedCost = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(request.landedCost(), "landedCost"));
        BigDecimal sellingPrice = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(request.sellingPrice(), "sellingPrice"));

        if (productRepository.findBySkuCode(skuCode).isPresent()) {
            throw new DuplicateResourceException("A product already exists with SKU: " + skuCode);
        }

        ProductEntity entity = new ProductEntity();
        entity.setSkuCode(skuCode);
        entity.setProductName(productName);
        entity.setBrand(brand);
        entity.setSportCategory(sportCategory);
        entity.setSizeSpec(sizeSpec);
        entity.setUnitOfMeasure(unitOfMeasure);
        entity.setAvailableQty(availableQty);
        entity.setSafetyBuffer(safetyBuffer);
        entity.setReorderPoint(reorderPoint);
        entity.setLandedCost(landedCost);
        entity.setSellingPrice(sellingPrice);
        entity.setActive(true);
        entity.setUpdatedAt(OffsetDateTime.now());

        return ProductResponse.from(productRepository.saveAndFlush(entity), false);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(UUID productId, UpdateProductRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(request, "updateProductRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");

        String skuCode = ValidationUtils.requireNonBlank(request.skuCode(), "skuCode");
        String productName = ValidationUtils.requireNonBlank(request.productName(), "productName");
        String brand = ValidationUtils.requireNonBlank(request.brand(), "brand");
        String sportCategory = ValidationUtils.requireNonBlank(request.sportCategory(), "sportCategory");
        String sizeSpec = normalizeOptionalText(request.sizeSpec());
        String unitOfMeasure = request.unitOfMeasure() == null
                ? "PCS"
                : ValidationUtils.requireNonBlank(request.unitOfMeasure(), "unitOfMeasure");

        int safetyBuffer = ValidationUtils.requireNonNegative(request.safetyBuffer(), "safetyBuffer");
        int reorderPoint = ValidationUtils.requireNonNegative(request.reorderPoint(), "reorderPoint");
        BigDecimal landedCost = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(request.landedCost(), "landedCost"));
        BigDecimal sellingPrice = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(request.sellingPrice(), "sellingPrice"));

        ProductEntity existing = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        boolean priceChanged = existing.getLandedCost().compareTo(landedCost) != 0
                || existing.getSellingPrice().compareTo(sellingPrice) != 0;
        if (priceChanged) {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
        } else {
            actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER);
        }

        if (request.expectedVersion() != null && !Objects.equals(existing.getVersion(), request.expectedVersion())) {
            throw new ObjectOptimisticLockingFailureException(ProductEntity.class, productId);
        }

        Optional<ProductEntity> duplicateSku = productRepository.findBySkuCode(skuCode);
        if (duplicateSku.isPresent() && !duplicateSku.get().getProductId().equals(productId)) {
            throw new DuplicateResourceException("A product already exists with SKU: " + skuCode);
        }

        existing.setSkuCode(skuCode);
        existing.setProductName(productName);
        existing.setBrand(brand);
        existing.setSportCategory(sportCategory);
        existing.setSizeSpec(sizeSpec);
        existing.setUnitOfMeasure(unitOfMeasure);
        existing.setSafetyBuffer(safetyBuffer);
        existing.setReorderPoint(reorderPoint);
        existing.setLandedCost(landedCost);
        existing.setSellingPrice(sellingPrice);
        existing.setUpdatedAt(OffsetDateTime.now());

        return ProductResponse.from(productRepository.saveAndFlush(existing), false);
    }

    @Override
    @Transactional
    public ProductResponse adjustStock(UUID productId, AdjustStockRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(request, "adjustStockRequest");
        int delta = ValidationUtils.requireNonNull(request.delta(), "delta");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER);

        ProductEntity locked = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (!locked.isActive()) {
            throw new BusinessRuleException("Cannot adjust stock for an inactive product: " + productId);
        }

        long nextQty = (long) locked.getAvailableQty() + delta;
        if (nextQty < 0) {
            throw new InsufficientStockException("Insufficient stock for product " + locked.getSkuCode()
                    + ": available=" + locked.getAvailableQty() + ", delta=" + delta);
        }
        if (nextQty > Integer.MAX_VALUE) {
            throw new ValidationException("Adjusted stock quantity exceeds maximum supported limit.");
        }

        locked.setAvailableQty((int) nextQty);
        locked.setUpdatedAt(OffsetDateTime.now());
        return ProductResponse.from(productRepository.saveAndFlush(locked), false);
    }

    @Override
    @Transactional
    public ProductResponse deactivateProduct(UUID productId, ActorContext actor) {
        return toggleProductActive(productId, false, actor);
    }

    @Override
    @Transactional
    public ProductResponse reactivateProduct(UUID productId, ActorContext actor) {
        return toggleProductActive(productId, true, actor);
    }

    private ProductResponse toggleProductActive(UUID productId, boolean targetActive, ActorContext actor) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER);

        ProductEntity existing = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (existing.isActive() == targetActive) {
            throw new InvalidStateTransitionException(
                    "Product " + productId + " is already " + (targetActive ? "active." : "inactive."));
        }
        existing.setActive(targetActive);
        existing.setUpdatedAt(OffsetDateTime.now());
        return ProductResponse.from(productRepository.saveAndFlush(existing), false);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductById(UUID productId, ActorContext actor) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(actor, "actorContext");
        boolean maskCost = shouldMaskLandedCost(actor);
        return productRepository.findById(productId)
                .map(p -> ProductResponse.from(p, maskCost))
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductBySkuCode(String skuCode, ActorContext actor) {
        String trimmed = ValidationUtils.requireNonBlank(skuCode, "skuCode");
        ValidationUtils.requireNonNull(actor, "actorContext");
        boolean maskCost = shouldMaskLandedCost(actor);
        return productRepository.findBySkuCode(trimmed)
                .map(p -> ProductResponse.from(p, maskCost))
                .orElseThrow(() -> new ResourceNotFoundException("Product not found for SKU: " + trimmed));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getProducts(boolean activeOnly, String sportCategory, ActorContext actor) {
        ValidationUtils.requireNonNull(actor, "actorContext");
        boolean maskCost = shouldMaskLandedCost(actor);
        String trimmedCategory = normalizeOptionalText(sportCategory);

        List<ProductEntity> entities;
        if (activeOnly && trimmedCategory != null) {
            entities = productRepository.findAllByActiveTrueAndSportCategoryIgnoreCaseOrderBySkuCodeAsc(trimmedCategory);
        } else if (activeOnly) {
            entities = productRepository.findAllByActiveTrueOrderBySkuCodeAsc();
        } else if (trimmedCategory != null) {
            entities = productRepository.findAllBySportCategoryIgnoreCaseOrderBySkuCodeAsc(trimmedCategory);
        } else {
            entities = productRepository.findAllByOrderBySkuCodeAsc();
        }
        return entities.stream().map(p -> ProductResponse.from(p, maskCost)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getShortfalls(ActorContext actor) {
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
                RoleCode.ROLE_PROCUREMENT_CLERK);
        return productRepository.findShortfalls().stream()
                .map(p -> ProductResponse.from(p, false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InternalProductSummaryDto getInternalProduct(UUID productId) {
        ValidationUtils.requireNonNull(productId, "productId");
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        return toInternalSummary(product);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InternalProductSummaryDto> getInternalProductsBatch(InternalProductBatchRequest request) {
        ValidationUtils.requireNonNull(request, "productBatchRequest");
        if (request.productIds() == null || request.productIds().isEmpty()) {
            throw new ValidationException("productIds must not be empty.");
        }
        Set<UUID> distinctIds = new LinkedHashSet<>();
        for (UUID id : request.productIds()) {
            distinctIds.add(ValidationUtils.requireNonNull(id, "productId"));
        }
        return productRepository.findAllByProductIdIn(distinctIds).stream()
                .map(ProductServiceImpl::toInternalSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InternalProductSummaryDto> getInternalShortfalls() {
        return productRepository.findShortfalls().stream()
                .map(ProductServiceImpl::toInternalSummary)
                .toList();
    }

    @Override
    @Transactional
    public InternalStockMutationResponse receiveStock(InternalReceiveStockRequest request) {
        ValidationUtils.requireNonNull(request, "receiveStockRequest");
        ValidationUtils.requireNonNull(request.poId(), "poId");
        ValidationUtils.requireNonNull(request.actorId(), "actorId");
        Map<UUID, Integer> qtyByProduct = aggregateMutationQuantities(request.items());

        List<ProductEntity> lockedProducts = lockAndVerifyAllPresent(qtyByProduct);
        OffsetDateTime now = OffsetDateTime.now();
        Map<UUID, Integer> previousQtyByProduct = new LinkedHashMap<>();

        for (ProductEntity product : lockedProducts) {
            int previousQty = product.getAvailableQty();
            int incrementQty = qtyByProduct.get(product.getProductId());
            long newQty = (long) previousQty + incrementQty;
            if (newQty > Integer.MAX_VALUE) {
                throw new ValidationException("Received stock quantity exceeds maximum supported limit.");
            }
            previousQtyByProduct.put(product.getProductId(), previousQty);
            product.setAvailableQty((int) newQty);
            product.setUpdatedAt(now);
        }

        List<ProductEntity> saved = productRepository.saveAllAndFlush(lockedProducts);
        return buildMutationResponse(request.poId(), saved, previousQtyByProduct);
    }

    @Override
    @Transactional
    public InternalStockMutationResponse deductStock(InternalDeductStockRequest request) {
        ValidationUtils.requireNonNull(request, "deductStockRequest");
        ValidationUtils.requireNonNull(request.orderId(), "orderId");
        ValidationUtils.requireNonNull(request.actorId(), "actorId");
        Map<UUID, Integer> qtyByProduct = aggregateMutationQuantities(request.items());

        List<ProductEntity> lockedProducts = lockAndVerifyAllPresent(qtyByProduct);

        for (ProductEntity product : lockedProducts) {
            int requestedQty = qtyByProduct.get(product.getProductId());
            if (product.getAvailableQty() < requestedQty) {
                throw new InsufficientStockException("Insufficient stock for SKU " + product.getSkuCode()
                        + ": available=" + product.getAvailableQty() + ", requested=" + requestedQty);
            }
        }

        OffsetDateTime now = OffsetDateTime.now();
        Map<UUID, Integer> previousQtyByProduct = new LinkedHashMap<>();

        for (ProductEntity product : lockedProducts) {
            int previousQty = product.getAvailableQty();
            int requestedQty = qtyByProduct.get(product.getProductId());
            previousQtyByProduct.put(product.getProductId(), previousQty);
            product.setAvailableQty(previousQty - requestedQty);
            product.setUpdatedAt(now);
        }

        List<ProductEntity> saved = productRepository.saveAllAndFlush(lockedProducts);
        return buildMutationResponse(request.orderId(), saved, previousQtyByProduct);
    }

    @Override
    @Transactional
    public InternalProductSummaryDto updateSellingPrice(UUID productId, InternalUpdateSellingPriceRequest request) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(request, "updateSellingPriceRequest");
        ValidationUtils.requireNonNull(request.actorId(), "actorId");

        BigDecimal scaledPrice = MoneyUtils
                .scale(ValidationUtils.requirePositive(request.newSellingPrice(), "newSellingPrice"));
        ValidationUtils.requirePositive(scaledPrice, "newSellingPrice");

        ProductEntity locked = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        locked.setSellingPrice(scaledPrice);
        locked.setUpdatedAt(OffsetDateTime.now());

        return toInternalSummary(productRepository.saveAndFlush(locked));
    }

    private Map<UUID, Integer> aggregateMutationQuantities(List<InternalStockMutationItemDto> items) {
        if (items == null || items.isEmpty()) {
            throw new ValidationException("Stock mutation items must not be empty.");
        }
        Map<UUID, Integer> qtyByProduct = new TreeMap<>();
        for (InternalStockMutationItemDto item : items) {
            ValidationUtils.requireNonNull(item, "stockMutationItem");
            UUID productId = ValidationUtils.requireNonNull(item.productId(), "productId");
            int qty = ValidationUtils.requirePositive(item.quantity(), "quantity");
            qtyByProduct.merge(productId, qty, (existing, added) -> {
                long sum = (long) existing + added;
                if (sum > Integer.MAX_VALUE) {
                    throw new ValidationException("Aggregated stock quantity exceeds maximum supported limit.");
                }
                return (int) sum;
            });
        }
        return qtyByProduct;
    }

    private List<ProductEntity> lockAndVerifyAllPresent(Map<UUID, Integer> qtyByProduct) {
        List<ProductEntity> lockedProducts = productRepository.findAllByIdInForUpdate(qtyByProduct.keySet());
        if (lockedProducts.size() != qtyByProduct.size()) {
            Set<UUID> foundIds = lockedProducts.stream()
                    .map(ProductEntity::getProductId)
                    .collect(Collectors.toSet());
            for (UUID requestedId : qtyByProduct.keySet()) {
                if (!foundIds.contains(requestedId)) {
                    throw new ResourceNotFoundException("Product not found: " + requestedId);
                }
            }
        }
        return lockedProducts;
    }

    private static InternalStockMutationResponse buildMutationResponse(UUID referenceId,
            List<ProductEntity> savedProducts, Map<UUID, Integer> previousQtyByProduct) {
        List<InternalStockMutationResultItemDto> results = new ArrayList<>(savedProducts.size());
        for (ProductEntity product : savedProducts) {
            int prev = previousQtyByProduct.get(product.getProductId());
            int current = product.getAvailableQty();
            boolean belowReorder = product.isActive() && current < product.getReorderPoint();
            results.add(new InternalStockMutationResultItemDto(
                    product.getProductId(),
                    product.getSkuCode(),
                    product.getProductName(),
                    prev,
                    current,
                    product.getReorderPoint(),
                    belowReorder));
        }
        return new InternalStockMutationResponse(referenceId, results);
    }

    private static InternalProductSummaryDto toInternalSummary(ProductEntity product) {
        return new InternalProductSummaryDto(
                product.getProductId(),
                product.getSkuCode(),
                product.getProductName(),
                product.getSportCategory(),
                product.getUnitOfMeasure(),
                product.getAvailableQty(),
                product.getSafetyBuffer(),
                product.getReorderPoint(),
                MoneyUtils.orZero(product.getLandedCost()),
                MoneyUtils.orZero(product.getSellingPrice()),
                product.getVersion(),
                product.isActive());
    }

    private static boolean shouldMaskLandedCost(ActorContext actor) {
        return actor.hasRole(RoleCode.ROLE_SALES_OFFICER)
                && !actor.hasRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT,
                        RoleCode.ROLE_STOREKEEPER, RoleCode.ROLE_PROCUREMENT_CLERK);
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
