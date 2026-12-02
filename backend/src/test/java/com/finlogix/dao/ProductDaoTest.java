package com.finlogix.dao;

import com.finlogix.beans.Product;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InsufficientStockException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.support.TestDbSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductDaoTest extends TestDbSupport {

    private Product newProduct(String sku, int availableQty, int reorderPoint) {
        Product p = new Product();
        p.setSkuCode(sku);
        p.setProductName("Grade-A Kashmir Willow Bat");
        p.setBrand("SG");
        p.setSportCategory("Cricket");
        p.setSizeSpec("Short Handle");
        p.setUnitOfMeasure("PCS");
        p.setAvailableQty(availableQty);
        p.setSafetyBuffer(15);
        p.setReorderPoint(reorderPoint);
        p.setLandedCost(new BigDecimal("1450.00"));
        p.setSellingPrice(new BigDecimal("2450.00"));
        p.setVersion(0L);
        p.setActive(true);
        return p;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsUpdatesLocksAndFiltersProducts() {
            ProductDao productDao = new JdbcProductDao(transactionManager());

            String sku = "SPT-BAT-" + UUID.randomUUID().toString().substring(0, 8);
            Product created = productDao.create(newProduct(sku, 12, 30));
            assertNotNull(created.getProductId());
            assertEquals(0L, created.getVersion());

            Optional<Product> locked = productDao.findByIdForUpdate(created.getProductId());
            assertTrue(locked.isPresent());
            assertEquals(sku, locked.get().getSkuCode());

            created.setSellingPrice(new BigDecimal("2600.00"));
            Product updated = productDao.update(created);
            assertEquals(1L, updated.getVersion());
            assertEquals(new BigDecimal("2600.00"), updated.getSellingPrice());

            Product restocked = productDao.adjustStock(updated.getProductId(), 10);
            assertEquals(22, restocked.getAvailableQty());
            assertEquals(2L, restocked.getVersion());

            assertTrue(productDao.findBySkuCode(sku).isPresent());
            assertFalse(productDao.findAll(true, "cricket").isEmpty());
            assertTrue(productDao.findShortfalls().stream()
                    .anyMatch(p -> p.getProductId().equals(created.getProductId())));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateSkuCodeWithDuplicateResourceException() {
            ProductDao productDao = new JdbcProductDao(transactionManager());
            String sku = "DUP-SKU-" + UUID.randomUUID().toString().substring(0, 8);
            productDao.create(newProduct(sku, 10, 20));

            assertThrows(DuplicateResourceException.class, () -> productDao.create(newProduct(sku, 5, 20)));
        }

        @Test
        void rejectsNegativeStockCheckConstraintOnCreate() {
            ProductDao productDao = new JdbcProductDao(transactionManager());
            String sku = "NEG-QTY-" + UUID.randomUUID().toString().substring(0, 8);

            assertThrows(BusinessRuleException.class, () -> productDao.create(newProduct(sku, -1, 10)));
        }

        @Test
        void rejectsStaleOptimisticLockVersionOnUpdate() {
            ProductDao productDao = new JdbcProductDao(transactionManager());
            String sku = "LOCK-SKU-" + UUID.randomUUID().toString().substring(0, 8);
            Product created = productDao.create(newProduct(sku, 20, 10));

            Product updated = productDao.update(created);
            assertEquals(1L, updated.getVersion());

            // Stale version 0 must throw conflict exception
            created.setProductName("Stale Update");
            assertThrows(InvalidStateTransitionException.class, () -> productDao.update(created));
        }

        @Test
        void rejectsOverDeductionAndMissingProduct() {
            ProductDao productDao = new JdbcProductDao(transactionManager());
            String sku = "STK-SKU-" + UUID.randomUUID().toString().substring(0, 8);
            Product created = productDao.create(newProduct(sku, 5, 10));

            assertThrows(InsufficientStockException.class, () -> productDao.adjustStock(created.getProductId(), -6));
            assertThrows(ResourceNotFoundException.class, () -> productDao.adjustStock(UUID.randomUUID(), 1));

            Product missing = newProduct("MISS-" + UUID.randomUUID().toString().substring(0, 8), 1, 1);
            missing.setProductId(UUID.randomUUID());
            assertThrows(ResourceNotFoundException.class, () -> productDao.update(missing));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void exactReorderPointAndInactiveProductsAreExcludedFromShortfallsAndExactZeroDeductionSucceeds() {
            ProductDao productDao = new JdbcProductDao(transactionManager());

            String exactSku = "EXACT-" + UUID.randomUUID().toString().substring(0, 8);
            Product atReorder = productDao.create(newProduct(exactSku, 30, 30));

            String inactiveSku = "INACT-" + UUID.randomUUID().toString().substring(0, 8);
            Product inactiveLow = newProduct(inactiveSku, 2, 30);
            inactiveLow.setActive(false);
            Product createdInactive = productDao.create(inactiveLow);

            List<Product> shortfalls = productDao.findShortfalls();
            assertFalse(shortfalls.stream().anyMatch(p -> p.getProductId().equals(atReorder.getProductId())));
            assertFalse(shortfalls.stream().anyMatch(p -> p.getProductId().equals(createdInactive.getProductId())));

            Product zeroed = productDao.adjustStock(atReorder.getProductId(), -30);
            assertEquals(0, zeroed.getAvailableQty());
            assertTrue(productDao.findShortfalls().stream()
                    .anyMatch(p -> p.getProductId().equals(atReorder.getProductId())));
        }
    }
}
