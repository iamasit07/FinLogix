package com.finlogix.dao;

import com.finlogix.beans.Vendor;
import com.finlogix.dao.impl.JdbcVendorDao;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.support.TestDbSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VendorDaoTest extends TestDbSupport {

    private static String randomGstin() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 4).toUpperCase();
        return "27ABCDE" + suffix + "A1Z5".substring(0, 4);
    }

    private Vendor newVendor(String gstin, String phone) {
        Vendor v = new Vendor();
        v.setLegalName("Meerut Sports Manufacturing Pvt Ltd");
        v.setGstin(gstin);
        v.setContactPerson("Ramesh Gupta");
        v.setPhone(phone);
        v.setEmail("sales@meerutsports.in");
        v.setPaymentTerms("Net 15 Days");
        v.setActive(true);
        return v;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsFindsAndUpdatesVendor() {
            VendorDao vendorDao = new JdbcVendorDao(transactionManager());
            String gstin = "09AABCM1234F1Z5";
            Vendor created = vendorDao.create(newVendor(gstin, "9811011101"));

            assertNotNull(created.getVendorId());
            assertNotNull(created.getCreatedAt());
            assertTrue(vendorDao.existsById(created.getVendorId()));
            assertTrue(vendorDao.findByGstin(gstin).isPresent());
            assertTrue(vendorDao.findByPhone("9811011101").isPresent());

            created.setPaymentTerms("Net 30 Days");
            created.setActive(false);
            Vendor updated = vendorDao.update(created);
            assertEquals("Net 30 Days", updated.getPaymentTerms());
            assertFalse(updated.isActive());

            assertFalse(vendorDao.findAll(false).isEmpty());
            assertFalse(vendorDao.findAll(true).stream()
                    .anyMatch(v -> v.getVendorId().equals(created.getVendorId())));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateGstinWithDuplicateResourceException() {
            VendorDao vendorDao = new JdbcVendorDao(transactionManager());
            String gstin = "27AABCV1111K1Z9";
            vendorDao.create(newVendor(gstin, "9811011102"));

            assertThrows(DuplicateResourceException.class, () -> vendorDao.create(newVendor(gstin, "9811011103")));
        }

        @Test
        void rejectsUpdatingNonExistentVendor() {
            VendorDao vendorDao = new JdbcVendorDao(transactionManager());
            Vendor missing = newVendor("07AABCV2222K1Z8", "9811011104");
            missing.setVendorId(UUID.randomUUID());

            assertThrows(ResourceNotFoundException.class, () -> vendorDao.update(missing));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void returnsEmptyForMissingLookups() {
            VendorDao vendorDao = new JdbcVendorDao(transactionManager());
            assertTrue(vendorDao.findById(UUID.randomUUID()).isEmpty());
            assertTrue(vendorDao.findByGstin(randomGstin()).isEmpty());
            assertFalse(vendorDao.existsById(UUID.randomUUID()));
        }
    }
}
