package com.finlogix.dao;

import com.finlogix.beans.Customer;
import com.finlogix.dao.impl.JdbcCustomerDao;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.support.TestDbSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomerDaoTest extends TestDbSupport {

    private Customer newB2bCustomer(String gstin, String phone) {
        Customer c = new Customer();
        c.setCustomerType(CustomerType.B2B);
        c.setCompanyName("Apex Cricket Academy");
        c.setContactPerson("Suresh Raina");
        c.setPhone(phone);
        c.setCity("Lucknow");
        c.setGstin(gstin);
        c.setCreditLimit(new BigDecimal("100000.00"));
        c.setStatus(CustomerStatus.ACTIVE);
        return c;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsUpdatesAndFiltersB2bAndWalkInCustomers() {
            CustomerDao customerDao = new JdbcCustomerDao(transactionManager());

            Customer b2b = customerDao.create(newB2bCustomer("09AABCA5555M1Z5", "9811033301"));
            assertNotNull(b2b.getCustomerId());
            assertTrue(customerDao.existsById(b2b.getCustomerId()));
            assertTrue(customerDao.findByGstin("09AABCA5555M1Z5").isPresent());

            Customer walkIn = new Customer();
            walkIn.setCustomerType(CustomerType.WALK_IN);
            walkIn.setCompanyName("Counter Walk-In Customer");
            walkIn.setCity("Local");
            walkIn.setCreditLimit(new BigDecimal("0.00"));
            walkIn.setStatus(CustomerStatus.ACTIVE);
            Customer createdWalkIn = customerDao.create(walkIn);
            assertNull(createdWalkIn.getGstin());

            b2b.setCreditLimit(new BigDecimal("150000.00"));
            b2b.setStatus(CustomerStatus.HOLD);
            Customer updated = customerDao.update(b2b);
            assertEquals(CustomerStatus.HOLD, updated.getStatus());
            assertEquals(new BigDecimal("150000.00"), updated.getCreditLimit());

            assertFalse(customerDao.findAll(true, CustomerType.WALK_IN).isEmpty());
            assertFalse(customerDao.findAll(true, CustomerType.B2B).stream()
                    .anyMatch(c -> c.getCustomerId().equals(b2b.getCustomerId())));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateGstinWithDuplicateResourceException() {
            CustomerDao customerDao = new JdbcCustomerDao(transactionManager());
            customerDao.create(newB2bCustomer("09AABCA6666M1Z5", "9811033302"));

            assertThrows(DuplicateResourceException.class,
                    () -> customerDao.create(newB2bCustomer("09AABCA6666M1Z5", "9811033303")));
        }

        @Test
        void rejectsNegativeCreditLimitCheckConstraint() {
            CustomerDao customerDao = new JdbcCustomerDao(transactionManager());
            Customer invalid = newB2bCustomer("09AABCA7777M1Z5", "9811033304");
            invalid.setCreditLimit(new BigDecimal("-10.00"));

            assertThrows(BusinessRuleException.class, () -> customerDao.create(invalid));
        }

        @Test
        void rejectsUpdatingMissingCustomer() {
            CustomerDao customerDao = new JdbcCustomerDao(transactionManager());
            Customer missing = newB2bCustomer("09AABCA8888M1Z5", "9811033305");
            missing.setCustomerId(UUID.randomUUID());

            assertThrows(ResourceNotFoundException.class, () -> customerDao.update(missing));
        }
    }
}
