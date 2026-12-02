package com.finlogix.dao;

import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.Product;
import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dao.impl.JdbcFinancialAlertDao;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.support.TestDbSupport;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinancialAlertDaoTest extends TestDbSupport {

    private Product seedProduct() {
        ProductDao productDao = new JdbcProductDao(transactionManager());
        Product p = new Product();
        p.setSkuCode("ALERT-" + UUID.randomUUID().toString().substring(0, 8));
        p.setProductName("Alert Test Bat");
        p.setBrand("SG");
        p.setSportCategory("Cricket");
        p.setUnitOfMeasure("PCS");
        p.setAvailableQty(5);
        p.setSafetyBuffer(10);
        p.setReorderPoint(20);
        p.setLandedCost(new BigDecimal("1000.00"));
        p.setSellingPrice(new BigDecimal("1500.00"));
        p.setActive(true);
        return productDao.create(p);
    }

    private User seedOwner() {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        Role role = roleDao.findByCode(RoleCode.ROLE_SHOP_OWNER)
                .orElseGet(() -> roleDao.save(new Role(null, RoleCode.ROLE_SHOP_OWNER, "Shop Owner", 1)));
        User u = new User();
        u.setFullName("Owner");
        u.setEmail("alert-owner-" + UUID.randomUUID() + "@vse.in");
        u.setPhone("9811088802");
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId()));
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsQueriesChecksOpenAndResolvesAlerts() {
            FinancialAlertDao alertDao = new JdbcFinancialAlertDao(transactionManager());
            Product product = seedProduct();
            User owner = seedOwner();
            UUID refId = UUID.randomUUID();

            FinancialAlert alert = new FinancialAlert();
            alert.setAlertType(AlertType.PRICE_SPIKE_ALERT);
            alert.setProductId(product.getProductId());
            alert.setReferenceId(refId);
            alert.setTitle("Price Spike");
            alert.setMessage("Spike detected");
            alert.setOldValue(new BigDecimal("1000.00"));
            alert.setNewValue(new BigDecimal("1250.00"));
            alert.setStatus(AlertStatus.OPEN);

            FinancialAlert created = alertDao.create(alert);
            assertNotNull(created.getAlertId());
            assertTrue(alertDao.findByIdForUpdate(created.getAlertId()).isPresent());
            assertTrue(alertDao.existsOpenAlert(product.getProductId(), AlertType.PRICE_SPIKE_ALERT));
            assertEquals(1, alertDao.findByReferenceId(refId).size());
            assertEquals(1, alertDao.findFiltered(
                    AlertStatus.OPEN, AlertType.PRICE_SPIKE_ALERT, product.getProductId(), null).size());
            assertTrue(alertDao.findByStatus(AlertStatus.OPEN).stream()
                    .anyMatch(a -> a.getAlertId().equals(created.getAlertId())));

            FinancialAlert revised = alertDao.updateResolution(
                    created.getAlertId(), AlertStatus.RESOLVED, owner.getUserId(), new BigDecimal("1800.00"));
            assertEquals(AlertStatus.RESOLVED, revised.getStatus());
            assertEquals(new BigDecimal("1800.00"), revised.getNewValue());
            assertFalse(alertDao.existsOpenAlert(product.getProductId(), AlertType.PRICE_SPIKE_ALERT));

            FinancialAlert secondAlert = new FinancialAlert();
            secondAlert.setAlertType(AlertType.PRICE_SPIKE_ALERT);
            secondAlert.setProductId(product.getProductId());
            secondAlert.setTitle("Second Spike");
            secondAlert.setMessage("Batch resolve test");
            secondAlert.setStatus(AlertStatus.OPEN);
            alertDao.create(secondAlert);

            int resolvedCount = alertDao.resolveOpenAlertsForProduct(
                    product.getProductId(), AlertType.PRICE_SPIKE_ALERT, owner.getUserId());
            assertEquals(1, resolvedCount);
            assertFalse(alertDao.existsOpenAlert(product.getProductId(), AlertType.PRICE_SPIKE_ALERT));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsMissingProductFk() {
            FinancialAlertDao alertDao = new JdbcFinancialAlertDao(transactionManager());
            FinancialAlert badFk = new FinancialAlert();
            badFk.setAlertType(AlertType.LOW_STOCK_ALERT);
            badFk.setProductId(UUID.randomUUID());
            badFk.setTitle("Missing FK");
            badFk.setMessage("Missing product");
            badFk.setStatus(AlertStatus.OPEN);

            assertThrows(ValidationException.class, () -> alertDao.create(badFk));
        }

        @Test
        void rejectsMissingAlertUpdate() {
            FinancialAlertDao alertDao = new JdbcFinancialAlertDao(transactionManager());
            assertThrows(ResourceNotFoundException.class,
                    () -> alertDao.updateStatus(UUID.randomUUID(), AlertStatus.RESOLVED, null));
        }
    }
}
