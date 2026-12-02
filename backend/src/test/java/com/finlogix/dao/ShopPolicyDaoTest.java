package com.finlogix.dao;

import com.finlogix.beans.Role;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcShopPolicyDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.support.TestDbSupport;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopPolicyDaoTest extends TestDbSupport {

    private User createActingOwner(RoleDao roleDao, UserDao userDao) {
        Role ownerRole = roleDao.findByCode(RoleCode.ROLE_SHOP_OWNER)
                .orElseGet(() -> roleDao.save(new Role(null, RoleCode.ROLE_SHOP_OWNER, "Shop Owner", 1)));
        User owner = new User();
        owner.setFullName("Policy Owner");
        owner.setEmail("policy-owner-" + UUID.randomUUID() + "@victorysports.in");
        owner.setPhone("9811045201");
        owner.setPasswordHash(PasswordHashUtils.hashSha256("Owner@123"));
        owner.setStatus(UserStatus.ACTIVE);
        return userDao.create(owner, List.of(ownerRole.getRoleId()));
    }

    private ShopPolicy ensureSingletonPolicy(ShopPolicyDao policyDao, UUID actingUserId) {
        return policyDao.findSingleton().orElseGet(() -> {
            ShopPolicy p = new ShopPolicy();
            p.setSingleton(true);
            p.setShopName("Victory Sports Emporium");
            p.setShopGstin("09AABCV4821M1Z5");
            p.setShopAddress("Meerut, UP");
            p.setCurrency("INR");
            p.setPoApprovalLimit(new BigDecimal("50000.00"));
            p.setMaxDiscountPct(new BigDecimal("5.00"));
            p.setPriceSpikeAlertPct(new BigDecimal("10.00"));
            p.setMinAcceptableMarginPct(new BigDecimal("15.00"));
            p.setMaxVendorDefectPct(new BigDecimal("5.00"));
            p.setMinVendorOntimePct(new BigDecimal("80.00"));
            p.setUpdatedBy(actingUserId);
            p.setUpdatedAt(OffsetDateTime.now());
            return policyDao.save(p);
        });
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void readsAndUpdatesSingletonPolicy() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());
            ShopPolicyDao policyDao = new JdbcShopPolicyDao(transactionManager());

            User owner = createActingOwner(roleDao, userDao);
            ShopPolicy existing = ensureSingletonPolicy(policyDao, owner.getUserId());

            existing.setShopName("Victory Sports Emporium Updated");
            existing.setPoApprovalLimit(new BigDecimal("75000.00"));
            existing.setMaxDiscountPct(new BigDecimal("8.50"));
            existing.setUpdatedBy(owner.getUserId());
            existing.setUpdatedAt(OffsetDateTime.now());

            ShopPolicy updated = policyDao.updateSingleton(existing);
            assertEquals("Victory Sports Emporium Updated", updated.getShopName());
            assertEquals(new BigDecimal("75000.00"), updated.getPoApprovalLimit());
            assertEquals(new BigDecimal("8.50"), updated.getMaxDiscountPct());
            assertEquals(owner.getUserId(), updated.getUpdatedBy());
            assertNotNull(updated.getUpdatedAt());
            assertTrue(updated.isSingleton());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsSecondSingletonRow() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());
            ShopPolicyDao policyDao = new JdbcShopPolicyDao(transactionManager());

            User owner = createActingOwner(roleDao, userDao);
            ensureSingletonPolicy(policyDao, owner.getUserId());

            ShopPolicy duplicate = new ShopPolicy(
                    null, true, "Dup Shop", "09AABCV4821M1Z5", null, "INR",
                    BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN,
                    owner.getUserId(), OffsetDateTime.now()
            );
            assertThrows(DuplicateResourceException.class, () -> policyDao.save(duplicate));
        }

        @Test
        void rejectsNegativeThresholdCheckConstraint() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());
            ShopPolicyDao policyDao = new JdbcShopPolicyDao(transactionManager());

            User owner = createActingOwner(roleDao, userDao);
            ShopPolicy existing = ensureSingletonPolicy(policyDao, owner.getUserId());

            existing.setPoApprovalLimit(new BigDecimal("-1.00"));
            assertThrows(BusinessRuleException.class, () -> policyDao.updateSingleton(existing));
        }

        @Test
        void rejectsUnknownUpdatedByForeignKey() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());
            ShopPolicyDao policyDao = new JdbcShopPolicyDao(transactionManager());

            User owner = createActingOwner(roleDao, userDao);
            ShopPolicy existing = ensureSingletonPolicy(policyDao, owner.getUserId());
            existing.setUpdatedBy(UUID.randomUUID());

            assertThrows(ValidationException.class, () -> policyDao.updateSingleton(existing));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void persistsExactZeroAndHundredBoundaryValues() {
            RoleDao roleDao = new JdbcRoleDao(transactionManager());
            UserDao userDao = new JdbcUserDao(transactionManager());
            ShopPolicyDao policyDao = new JdbcShopPolicyDao(transactionManager());

            User owner = createActingOwner(roleDao, userDao);
            ShopPolicy existing = ensureSingletonPolicy(policyDao, owner.getUserId());

            existing.setPoApprovalLimit(new BigDecimal("0.00"));
            existing.setMaxDiscountPct(new BigDecimal("0.00"));
            existing.setPriceSpikeAlertPct(new BigDecimal("0.00"));
            existing.setMinAcceptableMarginPct(new BigDecimal("100.00"));
            existing.setMaxVendorDefectPct(new BigDecimal("0.00"));
            existing.setMinVendorOntimePct(new BigDecimal("100.00"));
            existing.setUpdatedBy(owner.getUserId());

            ShopPolicy updated = policyDao.updateSingleton(existing);
            assertEquals(new BigDecimal("0.00"), updated.getPoApprovalLimit());
            assertEquals(new BigDecimal("0.00"), updated.getMaxDiscountPct());
            assertEquals(new BigDecimal("0.00"), updated.getPriceSpikeAlertPct());
            assertEquals(new BigDecimal("100.00"), updated.getMinAcceptableMarginPct());
            assertEquals(new BigDecimal("0.00"), updated.getMaxVendorDefectPct());
            assertEquals(new BigDecimal("100.00"), updated.getMinVendorOntimePct());
        }
    }
}
