package com.finlogix.dao;

import com.finlogix.beans.Product;
import com.finlogix.beans.Vendor;
import com.finlogix.beans.VendorProductQuote;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.dao.impl.JdbcVendorDao;
import com.finlogix.dao.impl.JdbcVendorProductQuoteDao;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.support.TestDbSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VendorProductQuoteDaoTest extends TestDbSupport {

    private Product seedProduct(ProductDao productDao) {
        Product p = new Product();
        p.setSkuCode("Q-SKU-" + UUID.randomUUID().toString().substring(0, 8));
        p.setProductName("Leather Ball");
        p.setBrand("SG");
        p.setSportCategory("Cricket");
        p.setUnitOfMeasure("PCS");
        p.setAvailableQty(20);
        p.setSafetyBuffer(10);
        p.setReorderPoint(25);
        p.setLandedCost(new BigDecimal("350.00"));
        p.setSellingPrice(new BigDecimal("550.00"));
        p.setActive(true);
        return productDao.create(p);
    }

    private Vendor seedVendor(VendorDao vendorDao, String gstin) {
        Vendor v = new Vendor();
        v.setLegalName("Sports Supplier " + gstin);
        v.setGstin(gstin);
        v.setPhone("9811022201");
        v.setPaymentTerms("Net 15 Days");
        v.setActive(true);
        return vendorDao.create(v);
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void upsertsAndQueriesQuotesByVendorAndProduct() {
            ProductDao productDao = new JdbcProductDao(transactionManager());
            VendorDao vendorDao = new JdbcVendorDao(transactionManager());
            VendorProductQuoteDao quoteDao = new JdbcVendorProductQuoteDao(transactionManager());

            Product product = seedProduct(productDao);
            Vendor vendor = seedVendor(vendorDao, "09AABCV9001K1Z5");

            VendorProductQuote first = quoteDao.upsert(new VendorProductQuote(
                    null, vendor.getVendorId(), product.getProductId(), new BigDecimal("340.00"), 4, null));
            assertNotNull(first.getQuoteId());

            VendorProductQuote updated = quoteDao.upsert(new VendorProductQuote(
                    null, vendor.getVendorId(), product.getProductId(), new BigDecimal("325.00"), 2, null));
            assertEquals(first.getQuoteId(), updated.getQuoteId());
            assertEquals(new BigDecimal("325.00"), updated.getQuotedUnitPrice());
            assertEquals(2, updated.getLeadTimeDays());

            assertTrue(quoteDao.findById(first.getQuoteId()).isPresent());
            assertTrue(quoteDao.findByVendorAndProduct(vendor.getVendorId(), product.getProductId()).isPresent());
            List<VendorProductQuote> byProduct = quoteDao.findByProductId(product.getProductId());
            assertEquals(1, byProduct.size());
            List<VendorProductQuote> byVendor = quoteDao.findByVendorId(vendor.getVendorId());
            assertEquals(1, byVendor.size());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateVendorProductOnCreate() {
            ProductDao productDao = new JdbcProductDao(transactionManager());
            VendorDao vendorDao = new JdbcVendorDao(transactionManager());
            VendorProductQuoteDao quoteDao = new JdbcVendorProductQuoteDao(transactionManager());

            Product product = seedProduct(productDao);
            Vendor vendor = seedVendor(vendorDao, "09AABCV9002K1Z5");

            quoteDao.create(new VendorProductQuote(
                    null, vendor.getVendorId(), product.getProductId(), new BigDecimal("310.00"), 3, null));

            assertThrows(DuplicateResourceException.class, () -> quoteDao.create(new VendorProductQuote(
                    null, vendor.getVendorId(), product.getProductId(), new BigDecimal("300.00"), 2, null)));
        }

        @Test
        void rejectsMissingVendorOrProductForeignKey() {
            VendorProductQuoteDao quoteDao = new JdbcVendorProductQuoteDao(transactionManager());

            assertThrows(ValidationException.class, () -> quoteDao.upsert(new VendorProductQuote(
                    null, UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("100.00"), 3, null)));
        }

        @Test
        void rejectsZeroQuotedUnitPriceCheckConstraint() {
            ProductDao productDao = new JdbcProductDao(transactionManager());
            VendorDao vendorDao = new JdbcVendorDao(transactionManager());
            VendorProductQuoteDao quoteDao = new JdbcVendorProductQuoteDao(transactionManager());

            Product product = seedProduct(productDao);
            Vendor vendor = seedVendor(vendorDao, "09AABCV9003K1Z5");

            assertThrows(BusinessRuleException.class, () -> quoteDao.upsert(new VendorProductQuote(
                    null, vendor.getVendorId(), product.getProductId(), BigDecimal.ZERO, 3, null)));
        }
    }
}
