package com.finlogix.service.impl;

import com.finlogix.beans.Product;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.AdjustStockRequest;
import com.finlogix.dto.CreateProductRequest;
import com.finlogix.dto.ProductResponse;
import com.finlogix.dto.UpdateProductRequest;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InsufficientStockException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.ProductService;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Constructor-injected catalog and single-shop stock service.
 */
public class ProductServiceImpl implements ProductService {

    private final ProductDao productDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public ProductServiceImpl(ProductDao productDao,
                              UserDao userDao,
                              TransactionManager transactionManager) {
        this.productDao = Objects.requireNonNull(productDao, "productDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public ProductResponse createProduct(CreateProductRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(request, "createProductRequest");

        String skuCode = ValidationUtils.requireNonBlank(request.getSkuCode(), "skuCode");
        String productName = ValidationUtils.requireNonBlank(request.getProductName(), "productName");
        String brand = ValidationUtils.requireNonBlank(request.getBrand(), "brand");
        String sportCategory = ValidationUtils.requireNonBlank(request.getSportCategory(), "sportCategory");
        String sizeSpec = normalizeOptionalText(request.getSizeSpec());
        String unitOfMeasure = request.getUnitOfMeasure() == null
                ? "PCS"
                : ValidationUtils.requireNonBlank(request.getUnitOfMeasure(), "unitOfMeasure");

        int availableQty = ValidationUtils.requireNonNegative(request.getAvailableQty(), "availableQty");
        int safetyBuffer = ValidationUtils.requireNonNegative(request.getSafetyBuffer(), "safetyBuffer");
        int reorderPoint = ValidationUtils.requireNonNegative(request.getReorderPoint(), "reorderPoint");
        BigDecimal landedCost = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(request.getLandedCost(), "landedCost"));
        BigDecimal sellingPrice = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(request.getSellingPrice(), "sellingPrice"));

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER);

            if (productDao.findBySkuCode(skuCode).isPresent()) {
                throw new DuplicateResourceException("A product already exists with SKU: " + skuCode);
            }

            Product product = new Product();
            product.setSkuCode(skuCode);
            product.setProductName(productName);
            product.setBrand(brand);
            product.setSportCategory(sportCategory);
            product.setSizeSpec(sizeSpec);
            product.setUnitOfMeasure(unitOfMeasure);
            product.setAvailableQty(availableQty);
            product.setSafetyBuffer(safetyBuffer);
            product.setReorderPoint(reorderPoint);
            product.setLandedCost(landedCost);
            product.setSellingPrice(sellingPrice);
            product.setVersion(0L);
            product.setActive(true);

            return ProductResponse.from(productDao.create(product));
        });
    }

    @Override
    public ProductResponse updateProduct(UUID productId, UpdateProductRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(request, "updateProductRequest");

        String skuCode = ValidationUtils.requireNonBlank(request.getSkuCode(), "skuCode");
        String productName = ValidationUtils.requireNonBlank(request.getProductName(), "productName");
        String brand = ValidationUtils.requireNonBlank(request.getBrand(), "brand");
        String sportCategory = ValidationUtils.requireNonBlank(request.getSportCategory(), "sportCategory");
        String sizeSpec = normalizeOptionalText(request.getSizeSpec());
        String unitOfMeasure = request.getUnitOfMeasure() == null
                ? "PCS"
                : ValidationUtils.requireNonBlank(request.getUnitOfMeasure(), "unitOfMeasure");

        int safetyBuffer = ValidationUtils.requireNonNegative(request.getSafetyBuffer(), "safetyBuffer");
        int reorderPoint = ValidationUtils.requireNonNegative(request.getReorderPoint(), "reorderPoint");
        BigDecimal landedCost = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(request.getLandedCost(), "landedCost"));
        BigDecimal sellingPrice = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(request.getSellingPrice(), "sellingPrice"));

        return transactionManager.executeInTransaction(() -> {
            Product existing = productDao.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

            boolean priceChanged = existing.getLandedCost().compareTo(landedCost) != 0
                    || existing.getSellingPrice().compareTo(sellingPrice) != 0;
            if (priceChanged) {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);
            } else {
                AuthorizationSupport.requireActiveActorWithAnyRole(
                        userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER);
            }

            Optional<Product> duplicateSku = productDao.findBySkuCode(skuCode);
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
            existing.setVersion(request.getExpectedVersion());

            return ProductResponse.from(productDao.update(existing));
        });
    }

    @Override
    public ProductResponse adjustStock(UUID productId, AdjustStockRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(productId, "productId");
        ValidationUtils.requireNonNull(request, "adjustStockRequest");

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_STOREKEEPER);

            Product locked = productDao.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
            if (!locked.isActive()) {
                throw new BusinessRuleException("Cannot adjust stock for an inactive product: " + productId);
            }
            if (locked.getAvailableQty() + request.getDelta() < 0) {
                throw new InsufficientStockException(
                        "Insufficient stock for product " + locked.getSkuCode()
                                + ": available=" + locked.getAvailableQty() + ", delta=" + request.getDelta());
            }

            return ProductResponse.from(productDao.adjustStock(productId, request.getDelta()));
        });
    }

    @Override
    public ProductResponse deactivateProduct(UUID productId, UUID actingUserId) {
        return toggleProductActive(productId, false, actingUserId);
    }

    @Override
    public ProductResponse reactivateProduct(UUID productId, UUID actingUserId) {
        return toggleProductActive(productId, true, actingUserId);
    }

    private ProductResponse toggleProductActive(UUID productId, boolean targetActive, UUID actingUserId) {
        ValidationUtils.requireNonNull(productId, "productId");
        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER);
            Product existing = productDao.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
            if (existing.isActive() == targetActive) {
                throw new InvalidStateTransitionException(
                        "Product " + productId + " is already " + (targetActive ? "active." : "inactive."));
            }
            existing.setActive(targetActive);
            return ProductResponse.from(productDao.update(existing));
        });
    }

    @Override
    public ProductResponse getProductById(UUID productId) {
        ValidationUtils.requireNonNull(productId, "productId");
        return productDao.findById(productId)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    @Override
    public ProductResponse getProductBySkuCode(String skuCode) {
        String trimmed = ValidationUtils.requireNonBlank(skuCode, "skuCode");
        return productDao.findBySkuCode(trimmed)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found for SKU: " + trimmed));
    }

    @Override
    public List<ProductResponse> getProducts(boolean activeOnly, String sportCategory) {
        return productDao.findAll(activeOnly, sportCategory).stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Override
    public List<ProductResponse> getLowStockProducts() {
        return productDao.findShortfalls().stream()
                .map(ProductResponse::from)
                .toList();
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
