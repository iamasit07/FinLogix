package com.finlogix.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.Product;
import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dto.FinancialAlertResponse;
import com.finlogix.dto.RepriceProductRequest;
import com.finlogix.dto.SupplyChainShockRequest;
import com.finlogix.dto.SupplyChainShockResponse;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.FinancialAlertServiceImpl;
import com.finlogix.stub.InMemoryFinancialAlertDao;
import com.finlogix.stub.InMemoryProductDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class FinancialAlertServiceTest {

    private InMemoryFinancialAlertDao alertDao;
    private InMemoryProductDao productDao;
    private FinancialAlertService alertService;

    private UUID ownerId;
    private UUID accountantId;
    private UUID salesOfficerId;
    private Product batProduct;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        InMemoryUserDao userDao = new InMemoryUserDao(roleDao);
        alertDao = new InMemoryFinancialAlertDao();
        productDao = new InMemoryProductDao();
        alertService = new FinancialAlertServiceImpl(alertDao, productDao, userDao, new NoOpTransactionManager());

        ownerId = createUser(userDao, roleDao, "owner@vse.in", "9811045201", RoleCode.ROLE_SHOP_OWNER);
        accountantId = createUser(userDao, roleDao, "acct@vse.in", "9811045202", RoleCode.ROLE_ACCOUNTANT);
        salesOfficerId = createUser(userDao, roleDao, "sales@vse.in", "9811045205", RoleCode.ROLE_SALES_OFFICER);

        batProduct = productDao.create(new Product(null, "SPT-BAT-01", "Kashmir Willow Bat", "SG", "Cricket", "SH",
                "PCS", 12, 15, 30, new BigDecimal("1000.00"), new BigDecimal("2000.00"), 0L, true, null));
    }

    private UUID createUser(InMemoryUserDao userDao, InMemoryRoleDao roleDao, String email, String phone,
            RoleCode code) {
        Role role = roleDao.findByCode(code).orElseThrow();
        User u = new User();
        u.setFullName(code.getDisplayName());
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId())).getUserId();
    }

    private FinancialAlert seedOpenAlert(AlertType type, UUID productId) {
        FinancialAlert alert = new FinancialAlert();
        alert.setAlertType(type);
        alert.setProductId(productId);
        alert.setTitle("Alert: " + type);
        alert.setMessage("Threshold breached");
        alert.setOldValue(new BigDecimal("1000.00"));
        alert.setNewValue(new BigDecimal("1250.00"));
        alert.setStatus(AlertStatus.OPEN);
        return alertDao.create(alert);
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void resolvesAcknowledgesRepricesAndSimulatesSupplyChainShock() {
            FinancialAlert spikeAlert = seedOpenAlert(AlertType.PRICE_SPIKE_ALERT, batProduct.getProductId());
            FinancialAlert qualityAlert = seedOpenAlert(AlertType.VENDOR_QUALITY_ALERT, null);

            assertEquals(2, alertService.getOpenAlerts().size());
            assertEquals(1, alertService
                    .getAlerts(AlertStatus.OPEN, AlertType.PRICE_SPIKE_ALERT, batProduct.getProductId(), null).size());

            // Acknowledge quality alert
            FinancialAlertResponse acked = alertService.acknowledgeAlert(qualityAlert.getAlertId(), accountantId);
            assertEquals(AlertStatus.ACKNOWLEDGED, acked.getStatus());
            assertEquals(accountantId, acked.getResolvedBy());

            // Resolve spike alert with price revision -> updates products.selling_price &
            // marks alert RESOLVED
            FinancialAlertResponse revised = alertService.resolveAlertWithPriceRevision(spikeAlert.getAlertId(),
                    new RepriceProductRequest(new BigDecimal("2499.555")), ownerId);
            assertEquals(AlertStatus.RESOLVED, revised.getStatus());
            assertEquals(new BigDecimal("2499.56"), revised.getNewValue());
            assertEquals(ownerId, revised.getResolvedBy());
            assertEquals(new BigDecimal("2499.56"),
                    productDao.findById(batProduct.getProductId()).orElseThrow().getSellingPrice());

            // Batch resolvePriceSpikeAndReprice
            seedOpenAlert(AlertType.PRICE_SPIKE_ALERT, batProduct.getProductId());
            seedOpenAlert(AlertType.PRICE_SPIKE_ALERT, batProduct.getProductId());
            BigDecimal repriced = alertService.resolvePriceSpikeAndReprice(batProduct.getProductId(),
                    new BigDecimal("2600.00"), accountantId);
            assertEquals(new BigDecimal("2600.00"), repriced);
            assertEquals(0, alertService
                    .getAlerts(AlertStatus.OPEN, AlertType.PRICE_SPIKE_ALERT, batProduct.getProductId(), null).size());

            // Shock simulator: cost 1000, +20% inflation = 1200, 20% defect -> 1200/0.8 =
            // 1500.00
            SupplyChainShockResponse shock = alertService.simulateSupplyChainShock(new SupplyChainShockRequest(
                    batProduct.getProductId(), new BigDecimal("20.00"), new BigDecimal("20.00")));
            assertEquals(new BigDecimal("1200.00"), shock.getInflatedCost());
            assertEquals(new BigDecimal("1500.00"), shock.getEffectiveUnitCost());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsReResolvingClosedAlertInvalidPriceRbacAndInvalidShockDefectPct() {
            FinancialAlert alert = seedOpenAlert(AlertType.LOW_STOCK_ALERT, batProduct.getProductId());

            assertThrows(BusinessRuleException.class,
                    () -> alertService.resolveAlert(alert.getAlertId(), salesOfficerId));
            assertThrows(ValidationException.class, () -> alertService
                    .resolvePriceSpikeAndReprice(batProduct.getProductId(), BigDecimal.ZERO, ownerId));
            assertThrows(ValidationException.class, () -> alertService.simulateSupplyChainShock(
                    new SupplyChainShockRequest(batProduct.getProductId(), BigDecimal.TEN, new BigDecimal("100.00"))));
            assertThrows(ResourceNotFoundException.class, () -> alertService.resolveAlert(UUID.randomUUID(), ownerId));

            alertService.resolveAlert(alert.getAlertId(), ownerId);
            assertThrows(InvalidStateTransitionException.class,
                    () -> alertService.acknowledgeAlert(alert.getAlertId(), accountantId));
            assertThrows(InvalidStateTransitionException.class,
                    () -> alertService.resolveAlert(alert.getAlertId(), ownerId));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void usesQuarterMarginFallbackWhenBaseMarginIsZeroOrNegativeAndFloorsAtCurrentPrice() {
            // baseCost 1000 >= sellingPrice 1000 -> fallback 0.25 -> spikeCost 1200 / 0.75
            // = 1600.00
            assertEquals(new BigDecimal("1600.00"), FinancialAlertServiceImpl.calculateRecommendedReprice(
                    new BigDecimal("1000.00"), new BigDecimal("1000.00"), new BigDecimal("1200.00")));

            // sellingPrice 2000, baseCost 1000 (50% margin); spikeCost 900 -> 900/0.5 =
            // 1800 < 2000 -> floored at
            // 2000.00
            assertEquals(new BigDecimal("2000.00"), FinancialAlertServiceImpl.calculateRecommendedReprice(
                    new BigDecimal("2000.00"), new BigDecimal("1000.00"), new BigDecimal("900.00")));
        }
    }
}
