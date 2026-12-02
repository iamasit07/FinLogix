package com.finlogix.stub;

import com.finlogix.beans.Product;
import com.finlogix.dao.ProductDao;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InsufficientStockException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link ProductDao}.
 */
public class InMemoryProductDao implements ProductDao {

    private final Map<UUID, Product> productsById = new LinkedHashMap<>();

    public void clear() {
        productsById.clear();
    }

    @Override
    public Product create(Product product) {
        assertUniqueSku(product.getSkuCode(), null);
        validateCheckConstraints(product);

        UUID id = product.getProductId() != null ? product.getProductId() : UUID.randomUUID();
        OffsetDateTime updatedAt = product.getUpdatedAt() != null ? product.getUpdatedAt() : OffsetDateTime.now();
        Product stored = new Product(
                id,
                product.getSkuCode(),
                product.getProductName(),
                product.getBrand(),
                product.getSportCategory(),
                product.getSizeSpec(),
                product.getUnitOfMeasure(),
                product.getAvailableQty(),
                product.getSafetyBuffer(),
                product.getReorderPoint(),
                product.getLandedCost(),
                product.getSellingPrice(),
                product.getVersion(),
                product.isActive(),
                updatedAt
        );
        productsById.put(id, stored);
        return copy(stored);
    }

    @Override
    public Product update(Product product) {
        Product existing = productsById.get(product.getProductId());
        if (existing == null) {
            throw new ResourceNotFoundException("Product not found: " + product.getProductId());
        }
        if (existing.getVersion() != product.getVersion()) {
            throw new InvalidStateTransitionException(
                    "Optimistic lock conflict updating product " + product.getProductId()
                            + " at version " + product.getVersion() + ".");
        }
        assertUniqueSku(product.getSkuCode(), product.getProductId());
        validateCheckConstraints(product);

        Product updated = new Product(
                existing.getProductId(),
                product.getSkuCode(),
                product.getProductName(),
                product.getBrand(),
                product.getSportCategory(),
                product.getSizeSpec(),
                product.getUnitOfMeasure(),
                existing.getAvailableQty(),
                product.getSafetyBuffer(),
                product.getReorderPoint(),
                product.getLandedCost(),
                product.getSellingPrice(),
                existing.getVersion() + 1,
                product.isActive(),
                OffsetDateTime.now()
        );
        productsById.put(existing.getProductId(), updated);
        return copy(updated);
    }

    @Override
    public Product adjustStock(UUID productId, int delta) {
        Product existing = productsById.get(productId);
        if (existing == null) {
            throw new ResourceNotFoundException("Product not found: " + productId);
        }
        int nextQty = existing.getAvailableQty() + delta;
        if (nextQty < 0) {
            throw new InsufficientStockException(
                    "Insufficient stock to apply delta " + delta + " for product: " + productId);
        }
        Product updated = new Product(
                existing.getProductId(),
                existing.getSkuCode(),
                existing.getProductName(),
                existing.getBrand(),
                existing.getSportCategory(),
                existing.getSizeSpec(),
                existing.getUnitOfMeasure(),
                nextQty,
                existing.getSafetyBuffer(),
                existing.getReorderPoint(),
                existing.getLandedCost(),
                existing.getSellingPrice(),
                existing.getVersion() + 1,
                existing.isActive(),
                OffsetDateTime.now()
        );
        productsById.put(productId, updated);
        return copy(updated);
    }

    @Override
    public Optional<Product> findById(UUID productId) {
        Product p = productsById.get(productId);
        return p == null ? Optional.empty() : Optional.of(copy(p));
    }

    @Override
    public Optional<Product> findByIdForUpdate(UUID productId) {
        return findById(productId);
    }

    @Override
    public Optional<Product> findBySkuCode(String skuCode) {
        if (skuCode == null) {
            return Optional.empty();
        }
        return productsById.values().stream()
                .filter(p -> skuCode.equals(p.getSkuCode()))
                .findFirst()
                .map(InMemoryProductDao::copy);
    }

    @Override
    public List<Product> findAll(boolean activeOnly, String sportCategory) {
        return productsById.values().stream()
                .filter(p -> !activeOnly || p.isActive())
                .filter(p -> sportCategory == null || sportCategory.isBlank()
                        || p.getSportCategory().equalsIgnoreCase(sportCategory.trim()))
                .sorted(Comparator.comparing(Product::getSkuCode))
                .map(InMemoryProductDao::copy)
                .toList();
    }

    @Override
    public List<Product> findShortfalls() {
        return productsById.values().stream()
                .filter(p -> p.isActive() && p.getAvailableQty() < p.getReorderPoint())
                .sorted(Comparator.comparingInt(Product::getAvailableQty).thenComparing(Product::getSkuCode))
                .map(InMemoryProductDao::copy)
                .toList();
    }

    @Override
    public boolean existsById(UUID productId) {
        return productId != null && productsById.containsKey(productId);
    }

    private void assertUniqueSku(String skuCode, UUID excludeId) {
        boolean duplicate = productsById.values().stream()
                .anyMatch(p -> !p.getProductId().equals(excludeId) && skuCode.equals(p.getSkuCode()));
        if (duplicate) {
            throw new DuplicateResourceException("Duplicate sku_code: " + skuCode);
        }
    }

    private static void validateCheckConstraints(Product p) {
        if (p.getAvailableQty() < 0
                || p.getSafetyBuffer() < 0
                || p.getReorderPoint() < 0
                || p.getLandedCost().compareTo(BigDecimal.ZERO) < 0
                || p.getSellingPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("Product violates non-negative CHECK constraints.");
        }
    }

    private static Product copy(Product p) {
        return new Product(
                p.getProductId(),
                p.getSkuCode(),
                p.getProductName(),
                p.getBrand(),
                p.getSportCategory(),
                p.getSizeSpec(),
                p.getUnitOfMeasure(),
                p.getAvailableQty(),
                p.getSafetyBuffer(),
                p.getReorderPoint(),
                p.getLandedCost(),
                p.getSellingPrice(),
                p.getVersion(),
                p.isActive(),
                p.getUpdatedAt()
        );
    }
}
