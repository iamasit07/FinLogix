package com.finlogix.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finlogix.beans.Product;
import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.beans.Vendor;
import com.finlogix.dto.UpsertVendorQuoteRequest;
import com.finlogix.dto.VendorProductQuoteResponse;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.VendorProductQuoteServiceImpl;
import com.finlogix.stub.InMemoryProductDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.InMemoryVendorDao;
import com.finlogix.stub.InMemoryVendorProductQuoteDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class VendorProductQuoteServiceTest {

    private InMemoryVendorDao vendorDao;
    private InMemoryProductDao productDao;
    private VendorProductQuoteService quoteService;
    private UUID procurementId;
    private UUID salesId;
    private Vendor activeVendor;
    private Product activeProduct;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        InMemoryUserDao userDao = new InMemoryUserDao(roleDao);
        vendorDao = new InMemoryVendorDao();
        productDao = new InMemoryProductDao();
        InMemoryVendorProductQuoteDao quoteDao = new InMemoryVendorProductQuoteDao(vendorDao, productDao);
        quoteService = new VendorProductQuoteServiceImpl(quoteDao, vendorDao, productDao, userDao,
                new NoOpTransactionManager());

        procurementId = createUser(userDao, roleDao, "proc@vse.in", "9811045204", RoleCode.ROLE_PROCUREMENT_CLERK);
        salesId = createUser(userDao, roleDao, "sales@vse.in", "9811045205", RoleCode.ROLE_SALES_OFFICER);

        activeVendor = vendorDao.create(
                new Vendor(null, "SG India", "09AABCS1234K1Z5", "Amit", "9811055501", null, "Net 15 Days", true, null));
        activeProduct = productDao.create(new Product(null, "SPT-BAT-01", "SG Bat", "SG", "Cricket", null, "PCS", 10,
                15, 30, new BigDecimal("1400.00"), new BigDecimal("2400.00"), 0L, true, null));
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

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void upsertsAndQueriesQuotesForActiveVendorAndProduct() {
            VendorProductQuoteResponse first = quoteService
                    .upsertQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(), activeProduct.getProductId(),
                            new BigDecimal("1350.555"), 4), procurementId);
            assertEquals(new BigDecimal("1350.56"), first.getQuotedUnitPrice());

            VendorProductQuoteResponse updated = quoteService
                    .upsertQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(), activeProduct.getProductId(),
                            new BigDecimal("1320.00"), 0), procurementId);
            assertEquals(first.getQuoteId(), updated.getQuoteId());
            assertEquals(new BigDecimal("1320.00"), updated.getQuotedUnitPrice());
            assertEquals(0, updated.getLeadTimeDays());

            assertEquals(1, quoteService.getQuotesByProduct(activeProduct.getProductId()).size());
            assertEquals(1, quoteService.getQuotesByVendor(activeVendor.getVendorId()).size());
            assertEquals(first.getQuoteId(),
                    quoteService.getQuote(activeVendor.getVendorId(), activeProduct.getProductId()).getQuoteId());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsInactiveOrMissingVendorAndProductAndDuplicateCreate() {
            Vendor inactiveVendor = vendorDao.create(new Vendor(null, "Inactive V", "27AABCS1234K1Z5", null,
                    "9811055502", null, "Net 15 Days", false, null));
            Product inactiveProduct = productDao.create(new Product(null, "SPT-OLD", "Old Bat", "SG", "Cricket", null,
                    "PCS", 0, 5, 10, new BigDecimal("100.00"), new BigDecimal("200.00"), 0L, false, null));

            assertThrows(BusinessRuleException.class,
                    () -> quoteService.upsertQuote(new UpsertVendorQuoteRequest(inactiveVendor.getVendorId(),
                            activeProduct.getProductId(), BigDecimal.TEN, 2), procurementId));
            assertThrows(BusinessRuleException.class,
                    () -> quoteService.upsertQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(),
                            inactiveProduct.getProductId(), BigDecimal.TEN, 2), procurementId));
            assertThrows(ResourceNotFoundException.class, () -> quoteService.upsertQuote(
                    new UpsertVendorQuoteRequest(UUID.randomUUID(), activeProduct.getProductId(), BigDecimal.TEN, 2),
                    procurementId));

            quoteService.createQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(),
                    activeProduct.getProductId(), new BigDecimal("1300.00"), 3), procurementId);
            assertThrows(DuplicateResourceException.class,
                    () -> quoteService.createQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(),
                            activeProduct.getProductId(), new BigDecimal("1250.00"), 3), procurementId));
        }

        @Test
        void rejectsInvalidPriceLeadTimeAndUnauthorizedRole() {
            assertThrows(ValidationException.class,
                    () -> quoteService.upsertQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(),
                            activeProduct.getProductId(), BigDecimal.ZERO, 2), procurementId));
            assertThrows(ValidationException.class,
                    () -> quoteService.upsertQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(),
                            activeProduct.getProductId(), BigDecimal.TEN, -1), procurementId));
            assertThrows(BusinessRuleException.class,
                    () -> quoteService.upsertQuote(new UpsertVendorQuoteRequest(activeVendor.getVendorId(),
                            activeProduct.getProductId(), BigDecimal.TEN, 2), salesId));
        }
    }
}
