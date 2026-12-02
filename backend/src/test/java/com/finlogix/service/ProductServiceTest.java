package com.finlogix.service;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dto.AdjustStockRequest;
import com.finlogix.dto.CreateProductRequest;
import com.finlogix.dto.ProductResponse;
import com.finlogix.dto.UpdateProductRequest;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.InsufficientStockException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.ProductServiceImpl;
import com.finlogix.stub.InMemoryProductDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.BeforeEach;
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

class ProductServiceTest {

    private InMemoryProductDao productDao;
    private ProductService productService;
    private UUID ownerId;
    private UUID accountantId;
    private UUID storekeeperId;
    private UUID salesId;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        InMemoryUserDao userDao = new InMemoryUserDao(roleDao);
        productDao = new InMemoryProductDao();
        productService = new ProductServiceImpl(productDao, userDao, new NoOpTransactionManager());

        ownerId = createUser(userDao, roleDao, "owner@vse.in", "9811045201", RoleCode.ROLE_SHOP_OWNER);
        accountantId = createUser(userDao, roleDao, "acct@vse.in", "9811045202", RoleCode.ROLE_ACCOUNTANT);
        storekeeperId = createUser(userDao, roleDao, "store@vse.in", "9811045203", RoleCode.ROLE_STOREKEEPER);
        salesId = createUser(userDao, roleDao, "sales@vse.in", "9811045205", RoleCode.ROLE_SALES_OFFICER);
    }

    private UUID createUser(InMemoryUserDao userDao, InMemoryRoleDao roleDao, String email, String phone, RoleCode code) {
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
        void createsUpdatesAdjustsStockAndDeactivatesProduct() {
            ProductResponse created = productService.createProduct(new CreateProductRequest(
                    "SPT-BAT-KW01",
                    "Kashmir Willow Bat",
                    "SG",
                    "Cricket",
                    "Short Handle",
                    null,
                    12,
                    15,
                    30,
                    new BigDecimal("1450.00"),
                    new BigDecimal("2450.00")
            ), storekeeperId);

            assertNotNull(created.getProductId());
            assertEquals("PCS", created.getUnitOfMeasure());
            assertTrue(created.isLowStock());
            assertEquals(0L, created.getVersion());

            // Storekeeper adjusts stock up
            ProductResponse restocked = productService.adjustStock(created.getProductId(), new AdjustStockRequest(20), storekeeperId);
            assertEquals(32, restocked.getAvailableQty());
            assertFalse(restocked.isLowStock());
            assertEquals(1L, restocked.getVersion());

            // Storekeeper updates metadata without changing price
            ProductResponse metaUpdated = productService.updateProduct(created.getProductId(), new UpdateProductRequest(
                    "SPT-BAT-KW01",
                    "Grade-A Kashmir Willow Bat",
                    "SG",
                    "Cricket",
                    "Short Handle",
                    "PCS",
                    15,
                    30,
                    new BigDecimal("1450.00"),
                    new BigDecimal("2450.00"),
                    restocked.getVersion()
            ), storekeeperId);
            assertEquals(2L, metaUpdated.getVersion());

            // L1/L2 updates pricing
            ProductResponse repriced = productService.updateProduct(created.getProductId(), new UpdateProductRequest(
                    "SPT-BAT-KW01",
                    "Grade-A Kashmir Willow Bat",
                    "SG",
                    "Cricket",
                    "Short Handle",
                    "PCS",
                    15,
                    30,
                    new BigDecimal("1500.00"),
                    new BigDecimal("2600.00"),
                    metaUpdated.getVersion()
            ), accountantId);
            assertEquals(new BigDecimal("2600.00"), repriced.getSellingPrice());

            // L1 deactivates and reactivates
            ProductResponse deactivated = productService.deactivateProduct(created.getProductId(), ownerId);
            assertFalse(deactivated.isActive());
            assertTrue(productService.getLowStockProducts().isEmpty());

            ProductResponse reactivated = productService.reactivateProduct(created.getProductId(), ownerId);
            assertTrue(reactivated.isActive());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsInvalidInputsNegativeValuesAndDuplicateSku() {
            assertThrows(ValidationException.class, () -> productService.createProduct(new CreateProductRequest(
                    "   ", "Bat", "SG", "Cricket", null, "PCS", 1, 1, 1, BigDecimal.TEN, BigDecimal.TEN
            ), ownerId));

            assertThrows(ValidationException.class, () -> productService.createProduct(new CreateProductRequest(
                    "SKU-1", "Bat", "SG", "Cricket", null, "PCS", -1, 1, 1, BigDecimal.TEN, BigDecimal.TEN
            ), ownerId));

            assertThrows(ValidationException.class, () -> productService.createProduct(new CreateProductRequest(
                    "SKU-1", "Bat", "SG", "Cricket", null, "PCS", 1, 1, 1, new BigDecimal("-0.01"), BigDecimal.TEN
            ), ownerId));

            productService.createProduct(new CreateProductRequest(
                    "SKU-DUP", "Bat", "SG", "Cricket", null, "PCS", 10, 5, 10, BigDecimal.TEN, new BigDecimal("20.00")
            ), ownerId);

            assertThrows(DuplicateResourceException.class, () -> productService.createProduct(new CreateProductRequest(
                    "SKU-DUP", "Another Bat", "SG", "Cricket", null, "PCS", 5, 5, 10, BigDecimal.TEN, new BigDecimal("20.00")
            ), ownerId));
        }

        @Test
        void rejectsStaleVersionConflictInsufficientStockAndInvalidLifecycleTransitions() {
            ProductResponse created = productService.createProduct(new CreateProductRequest(
                    "SKU-LOCK", "Ball", "SG", "Cricket", null, "PCS", 5, 2, 10, new BigDecimal("100.00"), new BigDecimal("150.00")
            ), ownerId);

            productService.adjustStock(created.getProductId(), new AdjustStockRequest(5), ownerId);

            // Stale expectedVersion 0
            assertThrows(InvalidStateTransitionException.class, () -> productService.updateProduct(
                    created.getProductId(),
                    new UpdateProductRequest("SKU-LOCK", "Ball", "SG", "Cricket", null, "PCS",
                            2, 10, new BigDecimal("100.00"), new BigDecimal("150.00"), 0L),
                    ownerId
            ));

            // Over-deduction
            assertThrows(InsufficientStockException.class,
                    () -> productService.adjustStock(created.getProductId(), new AdjustStockRequest(-11), ownerId));

            // Deactivate then fail stock adjustment and duplicate deactivation
            productService.deactivateProduct(created.getProductId(), ownerId);
            assertThrows(BusinessRuleException.class,
                    () -> productService.adjustStock(created.getProductId(), new AdjustStockRequest(1), ownerId));
            assertThrows(InvalidStateTransitionException.class,
                    () -> productService.deactivateProduct(created.getProductId(), ownerId));
        }

        @Test
        void rejectsUnauthorizedRbacActions() {
            ProductResponse created = productService.createProduct(new CreateProductRequest(
                    "SKU-RBAC", "Gloves", "SG", "Cricket", null, "PAIR", 10, 5, 10, new BigDecimal("500.00"), new BigDecimal("800.00")
            ), ownerId);

            // Sales Officer cannot create/adjust products
            assertThrows(BusinessRuleException.class, () -> productService.createProduct(new CreateProductRequest(
                    "SKU-NO", "Pads", "SG", "Cricket", null, "PAIR", 10, 5, 10, new BigDecimal("500.00"), new BigDecimal("800.00")
            ), salesId));
            assertThrows(BusinessRuleException.class,
                    () -> productService.adjustStock(created.getProductId(), new AdjustStockRequest(1), salesId));

            // Storekeeper cannot change product pricing or deactivate product
            assertThrows(BusinessRuleException.class, () -> productService.updateProduct(
                    created.getProductId(),
                    new UpdateProductRequest("SKU-RBAC", "Gloves", "SG", "Cricket", null, "PAIR",
                            5, 10, new BigDecimal("550.00"), new BigDecimal("800.00"), 0L),
                    storekeeperId
            ));
            assertThrows(BusinessRuleException.class,
                    () -> productService.deactivateProduct(created.getProductId(), storekeeperId));
            assertThrows(BusinessRuleException.class,
                    () -> productService.deactivateProduct(created.getProductId(), accountantId));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void exactReorderPointBoundaryAndZeroPriceAndExactZeroStockDrain() {
            ProductResponse atReorder = productService.createProduct(new CreateProductRequest(
                    "SKU-BOUND", "Free Sample Grip", "Yonex", "Badminton", null, "PCS",
                    10, 0, 10, BigDecimal.ZERO, BigDecimal.ZERO
            ), ownerId);

            assertFalse(atReorder.isLowStock());
            assertTrue(productService.getLowStockProducts().isEmpty());
            assertEquals(new BigDecimal("0.00"), atReorder.getUnitMarginPct());

            // Drain exact available_qty == 10 -> 0 -> now triggers low stock (< reorder_point)
            ProductResponse zeroStock = productService.adjustStock(atReorder.getProductId(), new AdjustStockRequest(-10), storekeeperId);
            assertEquals(0, zeroStock.getAvailableQty());
            assertTrue(zeroStock.isLowStock());
            assertEquals(1, productService.getLowStockProducts().size());
            assertEquals(1, productService.getProducts(true, "badminton").size());
            assertTrue(productService.getProducts(true, "tennis").isEmpty());
            assertThrows(ResourceNotFoundException.class, () -> productService.getProductBySkuCode("MISSING"));
        }
    }
}
