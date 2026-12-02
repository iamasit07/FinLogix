package com.finlogix.service;

import com.finlogix.beans.Role;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.dto.ShopPolicyResponse;
import com.finlogix.dto.UpdateShopPolicyRequest;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.ShopPolicyServiceImpl;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryShopPolicyDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShopPolicyServiceTest {

    private InMemoryRoleDao roleDao;
    private InMemoryShopPolicyDao policyDao;
    private InMemoryUserDao userDao;
    private ShopPolicyService policyService;
    private UUID ownerId;

    @BeforeEach
    void setUp() {
        roleDao = new InMemoryRoleDao();
        userDao = new InMemoryUserDao(roleDao);
        policyDao = new InMemoryShopPolicyDao();
        policyService = new ShopPolicyServiceImpl(policyDao, userDao, new NoOpTransactionManager());

        Role ownerRole = roleDao.findByCode(RoleCode.ROLE_SHOP_OWNER).orElseThrow();
        User owner = new User();
        owner.setUserId(UUID.fromString("20000000-0000-4000-8000-000000000001"));
        owner.setFullName("Vikram Malhotra");
        owner.setEmail("vikram@victorysports.in");
        owner.setPhone("9811045201");
        owner.setPasswordHash(PasswordHashUtils.hashSha256("Owner@123"));
        owner.setStatus(UserStatus.ACTIVE);
        ownerId = userDao.create(owner, List.of(ownerRole.getRoleId())).getUserId();

        policyDao.save(new ShopPolicy(
                UUID.fromString("30000000-0000-4000-8000-000000000001"),
                true,
                "Victory Sports Emporium",
                "09AABCV4821M1Z5",
                "Plot 14, Sports Complex Road, Meerut",
                "INR",
                new BigDecimal("50000.00"),
                new BigDecimal("5.00"),
                new BigDecimal("10.00"),
                new BigDecimal("15.00"),
                new BigDecimal("5.00"),
                new BigDecimal("80.00"),
                ownerId,
                OffsetDateTime.now()
        ));
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void readsAndUpdatesSingletonPolicyWithRoundingAndAudit() {
            ShopPolicyResponse current = policyService.getPolicy();
            assertEquals("Victory Sports Emporium", current.getShopName());

            UpdateShopPolicyRequest req = new UpdateShopPolicyRequest(
                    "  Victory Sports Emporium  ",
                    "09AABCV4821M1Z5",
                    "  New Address  ",
                    "INR",
                    new BigDecimal("65000.125"),
                    new BigDecimal("7.555"),
                    new BigDecimal("12.344"),
                    new BigDecimal("18.00"),
                    new BigDecimal("4.50"),
                    new BigDecimal("85.00")
            );

            ShopPolicyResponse updated = policyService.updatePolicy(req, ownerId);

            assertEquals("Victory Sports Emporium", updated.getShopName());
            assertEquals("New Address", updated.getShopAddress());
            assertEquals(new BigDecimal("65000.13"), updated.getPoApprovalLimit());
            assertEquals(new BigDecimal("7.56"), updated.getMaxDiscountPct());
            assertEquals(new BigDecimal("12.34"), updated.getPriceSpikeAlertPct());
            assertEquals(ownerId, updated.getUpdatedBy());
            assertNotNull(updated.getUpdatedAt());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsMissingPolicyOrUnknownActingUser() {
            assertThrows(ResourceNotFoundException.class, () -> policyService.updatePolicy(validRequest(), UUID.randomUUID()));

            policyDao.clear();
            assertThrows(ResourceNotFoundException.class, () -> policyService.getPolicy());
            assertThrows(ResourceNotFoundException.class, () -> policyService.updatePolicy(validRequest(), ownerId));
        }

        @Test
        void rejectsInvalidGstinBlankStringsAndOutOfBoundsThresholds() {
            UpdateShopPolicyRequest badGstin = validRequest();
            badGstin.setShopGstin("INVALID");
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(badGstin, ownerId));

            UpdateShopPolicyRequest blankName = validRequest();
            blankName.setShopName("   ");
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(blankName, ownerId));

            UpdateShopPolicyRequest negativeLimit = validRequest();
            negativeLimit.setPoApprovalLimit(new BigDecimal("-0.01"));
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(negativeLimit, ownerId));

            UpdateShopPolicyRequest overDiscount = validRequest();
            overDiscount.setMaxDiscountPct(new BigDecimal("100.01"));
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(overDiscount, ownerId));

            UpdateShopPolicyRequest negativeSpike = validRequest();
            negativeSpike.setPriceSpikeAlertPct(new BigDecimal("-1"));
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(negativeSpike, ownerId));

            UpdateShopPolicyRequest overMargin = validRequest();
            overMargin.setMinAcceptableMarginPct(new BigDecimal("101"));
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(overMargin, ownerId));

            UpdateShopPolicyRequest overDefect = validRequest();
            overDefect.setMaxVendorDefectPct(new BigDecimal("120"));
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(overDefect, ownerId));

            UpdateShopPolicyRequest negativeOntime = validRequest();
            negativeOntime.setMinVendorOntimePct(new BigDecimal("-0.01"));
            assertThrows(ValidationException.class, () -> policyService.updatePolicy(negativeOntime, ownerId));
        }

        @Test
        void rejectsL2AccountantL3StaffAndInactiveOwner() {
            UUID accountantRoleId = roleDao.findByCode(RoleCode.ROLE_ACCOUNTANT).orElseThrow().getRoleId();
            UUID salesRoleId = roleDao.findByCode(RoleCode.ROLE_SALES_OFFICER).orElseThrow().getRoleId();
            UUID ownerRoleId = roleDao.findByCode(RoleCode.ROLE_SHOP_OWNER).orElseThrow().getRoleId();

            User accountant = new User(null, "Sunita Rao", "sunita@victorysports.in", "9811045202",
                    PasswordHashUtils.hashSha256("Acct@123"), UserStatus.ACTIVE, ownerId, OffsetDateTime.now(), List.of());
            UUID accountantId = userDao.create(accountant, List.of(accountantRoleId)).getUserId();

            User sales = new User(null, "Priya Sharma", "priya@victorysports.in", "9811045205",
                    PasswordHashUtils.hashSha256("Sales@123"), UserStatus.ACTIVE, ownerId, OffsetDateTime.now(), List.of());
            UUID salesId = userDao.create(sales, List.of(salesRoleId)).getUserId();

            User suspendedOwner = new User(null, "Suspended Owner", "susp@victorysports.in", "9811045209",
                    PasswordHashUtils.hashSha256("Owner@123"), UserStatus.SUSPENDED, ownerId, OffsetDateTime.now(), List.of());
            UUID suspendedOwnerId = userDao.create(suspendedOwner, List.of(ownerRoleId)).getUserId();

            assertThrows(BusinessRuleException.class, () -> policyService.updatePolicy(validRequest(), accountantId));
            assertThrows(BusinessRuleException.class, () -> policyService.updatePolicy(validRequest(), salesId));
            assertThrows(BusinessRuleException.class, () -> policyService.updatePolicy(validRequest(), suspendedOwnerId));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void preservesExactZeroAndHundredBoundariesAndAllowsNullAddress() {
            UpdateShopPolicyRequest zeroReq = new UpdateShopPolicyRequest(
                    "Victory Sports Emporium",
                    "09AABCV4821M1Z5",
                    null,
                    "INR",
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    new BigDecimal("100"),
                    BigDecimal.ZERO,
                    new BigDecimal("100")
            );

            ShopPolicyResponse updated = policyService.updatePolicy(zeroReq, ownerId);

            assertNull(updated.getShopAddress());
            assertEquals(new BigDecimal("0.00"), updated.getPoApprovalLimit());
            assertEquals(new BigDecimal("0.00"), updated.getMaxDiscountPct());
            assertEquals(new BigDecimal("0.00"), updated.getPriceSpikeAlertPct());
            assertEquals(new BigDecimal("100.00"), updated.getMinAcceptableMarginPct());
            assertEquals(new BigDecimal("0.00"), updated.getMaxVendorDefectPct());
            assertEquals(new BigDecimal("100.00"), updated.getMinVendorOntimePct());
        }
    }

    private static UpdateShopPolicyRequest validRequest() {
        return new UpdateShopPolicyRequest(
                "Victory Sports Emporium",
                "09AABCV4821M1Z5",
                "Meerut, UP",
                "INR",
                new BigDecimal("50000.00"),
                new BigDecimal("5.00"),
                new BigDecimal("10.00"),
                new BigDecimal("15.00"),
                new BigDecimal("5.00"),
                new BigDecimal("80.00")
        );
    }
}
