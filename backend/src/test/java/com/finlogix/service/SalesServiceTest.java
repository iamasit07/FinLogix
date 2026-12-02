package com.finlogix.service;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.Customer;
import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.Product;
import com.finlogix.beans.Role;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.config.DatabaseConfig;
import com.finlogix.config.TransactionManager;
import com.finlogix.dto.CreateSalesOrderItemRequest;
import com.finlogix.dto.CreateSalesOrderRequest;
import com.finlogix.dto.SalesOrderResponse;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.CreditLimitExceededException;
import com.finlogix.exceptions.InsufficientStockException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.service.impl.SalesServiceImpl;
import com.finlogix.stub.InMemoryApprovalRequestDao;
import com.finlogix.stub.InMemoryCustomerDao;
import com.finlogix.stub.InMemoryFinancialAlertDao;
import com.finlogix.stub.InMemoryProductDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemorySalesOrderDao;
import com.finlogix.stub.InMemoryShopPolicyDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SalesServiceTest {

    private InMemorySalesOrderDao salesOrderDao;
    private InMemoryCustomerDao customerDao;
    private InMemoryProductDao productDao;
    private InMemoryShopPolicyDao policyDao;
    private InMemoryApprovalRequestDao approvalDao;
    private InMemoryFinancialAlertDao alertDao;
    private InMemoryUserDao userDao;
    private SalesService salesService;

    private UUID ownerId;
    private UUID accountantId;
    private UUID salesOfficerId;
    private UUID storekeeperId;
    private Customer b2bCustomer;
    private Customer walkInCustomer;
    private Product batProduct;
    private Product ballProduct;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        userDao = new InMemoryUserDao(roleDao);
        salesOrderDao = new InMemorySalesOrderDao();
        customerDao = new InMemoryCustomerDao();
        productDao = new InMemoryProductDao();
        policyDao = new InMemoryShopPolicyDao();
        approvalDao = new InMemoryApprovalRequestDao();
        alertDao = new InMemoryFinancialAlertDao();

        salesService = new SalesServiceImpl(
                salesOrderDao, customerDao, productDao, policyDao,
                approvalDao, alertDao, userDao, new NoOpTransactionManager());

        ownerId = createUser(roleDao, "owner@vse.in", "9811045201", RoleCode.ROLE_SHOP_OWNER);
        accountantId = createUser(roleDao, "acct@vse.in", "9811045202", RoleCode.ROLE_ACCOUNTANT);
        storekeeperId = createUser(roleDao, "store@vse.in", "9811045203", RoleCode.ROLE_STOREKEEPER);
        salesOfficerId = createUser(roleDao, "sales@vse.in", "9811045205", RoleCode.ROLE_SALES_OFFICER);

        policyDao.save(new ShopPolicy(
                UUID.randomUUID(), true, "Victory Sports Emporium", "09AABCV4821M1Z5", "Meerut", "INR",
                new BigDecimal("50000.00"), new BigDecimal("5.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"),
                ownerId, OffsetDateTime.now()
        ));

        b2bCustomer = customerDao.create(new Customer(
                null, CustomerType.B2B, "Apex Sports Academy", "Coach", "9811011101", "Delhi",
                "07AABCA1234K1Z5", new BigDecimal("25000.00"), CustomerStatus.ACTIVE, null));
        walkInCustomer = customerDao.create(new Customer(
                null, CustomerType.WALK_IN, "Counter Walk-In", null, null, "Local",
                null, new BigDecimal("0.00"), CustomerStatus.ACTIVE, null));

        batProduct = productDao.create(new Product(
                null, "SPT-BAT-KW01", "Kashmir Willow Bat", "SG", "Cricket", "SH", "PCS",
                25, 10, 20, new BigDecimal("1400.00"), new BigDecimal("2000.00"), 0L, true, null));
        ballProduct = productDao.create(new Product(
                null, "SPT-BALL-01", "Leather Ball", "SG", "Cricket", "156g", "PCS",
                30, 5, 10, new BigDecimal("300.00"), new BigDecimal("500.00"), 0L, true, null));
    }

    private UUID createUser(InMemoryRoleDao roleDao, String email, String phone, RoleCode code) {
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
        void normalizesWalkInDeliveryAndCompletesOrderWithLowStockAlert() {
            // Walk-In passes LOCAL_DELIVERY + 500.00 charge -> normalized to SHOP_PICKUP + 0.00, skips credit check
            // 10 * 2000 = 20000, 0% discount -> AUTO_APPROVED
            SalesOrderResponse order = salesService.createSalesOrder(new CreateSalesOrderRequest(
                    null,
                    walkInCustomer.getCustomerId(),
                    BigDecimal.ZERO,
                    DeliveryMode.LOCAL_DELIVERY,
                    new BigDecimal("500.00"),
                    List.of(new CreateSalesOrderItemRequest(batProduct.getProductId(), 10, null))
            ), salesOfficerId);

            assertTrue(order.getOrderNumber().startsWith("SO-"));
            assertEquals(DeliveryMode.SHOP_PICKUP, order.getDeliveryMode());
            assertEquals(new BigDecimal("0.00"), order.getDeliveryCharge());
            assertEquals(new BigDecimal("20000.00"), order.getNetPayable());
            assertEquals(SalesOrderStatus.AUTO_APPROVED, order.getStatus());
            assertEquals(new BigDecimal("1400.00"), order.getItems().get(0).getUnitCostSnapshot());

            // Complete order: 25 - 10 = 15 < reorder_point (20) -> triggers 1 OPEN LOW_STOCK_ALERT
            SalesOrderResponse completed = salesService.completeSalesOrder(order.getOrderId(), salesOfficerId);
            assertEquals(SalesOrderStatus.COMPLETED, completed.getStatus());
            Product reloadedBat = productDao.findById(batProduct.getProductId()).orElseThrow();
            assertEquals(15, reloadedBat.getAvailableQty());
            assertEquals(1L, reloadedBat.getVersion());

            List<FinancialAlert> alerts = alertDao.findByReferenceId(completed.getOrderId());
            assertEquals(1, alerts.size());
            assertEquals(AlertType.LOW_STOCK_ALERT, alerts.get(0).getAlertType());
            assertEquals(AlertStatus.OPEN, alerts.get(0).getStatus());
        }

        @Test
        void routesDiscountCapBreachToPendingApprovalAndCancelsCleanly() {
            // 10% discount > 5% max -> PENDING_APPROVAL + approval_requests row
            SalesOrderResponse order = salesService.createSalesOrder(new CreateSalesOrderRequest(
                    "SO-DISC-1",
                    b2bCustomer.getCustomerId(),
                    new BigDecimal("10.00"),
                    DeliveryMode.LOCAL_DELIVERY,
                    new BigDecimal("300.00"),
                    List.of(new CreateSalesOrderItemRequest(batProduct.getProductId(), 5, new BigDecimal("2000.00")))
            ), salesOfficerId);

            // 10000 - 1000 + 300 = 9300.00
            assertEquals(SalesOrderStatus.PENDING_APPROVAL, order.getStatus());
            assertEquals(new BigDecimal("9300.00"), order.getNetPayable());
            assertNull(order.getApprovedBy());

            List<ApprovalRequest> approvals = approvalDao.findByEntity(ApprovalEntityType.SALES_ORDER, order.getOrderId());
            assertEquals(1, approvals.size());
            assertEquals(ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED, approvals.get(0).getTriggerReason());

            SalesOrderResponse cancelled = salesService.cancelSalesOrder(order.getOrderId(), salesOfficerId);
            assertEquals(SalesOrderStatus.CANCELLED, cancelled.getStatus());
            assertEquals(ApprovalStatus.REJECTED,
                    approvalDao.findById(approvals.get(0).getApprovalId()).orElseThrow().getStatus());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsCreditLimitBreachInactiveCustomerAndUnauthorizedRoles() {
            // 25000.01 > 25000.00 credit limit -> CreditLimitExceededException
            assertThrows(CreditLimitExceededException.class, () -> salesService.createSalesOrder(
                    new CreateSalesOrderRequest(
                            "SO-OVER-CR", b2bCustomer.getCustomerId(), BigDecimal.ZERO, DeliveryMode.LOCAL_DELIVERY,
                            new BigDecimal("0.01"),
                            List.of(new CreateSalesOrderItemRequest(ballProduct.getProductId(), 50, new BigDecimal("500.00")))
                    ), salesOfficerId));

            b2bCustomer.setStatus(CustomerStatus.HOLD);
            customerDao.update(b2bCustomer);
            assertThrows(BusinessRuleException.class, () -> salesService.createSalesOrder(
                    new CreateSalesOrderRequest(
                            "SO-HOLD", b2bCustomer.getCustomerId(), BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP,
                            BigDecimal.ZERO,
                            List.of(new CreateSalesOrderItemRequest(ballProduct.getProductId(), 1, null))
                    ), salesOfficerId));

            // Storekeeper cannot create or complete SalesOrder; Accountant cannot complete SalesOrder
            assertThrows(BusinessRuleException.class, () -> salesService.createSalesOrder(
                    new CreateSalesOrderRequest(
                            "SO-RBAC", walkInCustomer.getCustomerId(), BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP,
                            BigDecimal.ZERO,
                            List.of(new CreateSalesOrderItemRequest(ballProduct.getProductId(), 1, null))
                    ), storekeeperId));
            SalesOrderResponse walkInOrder = salesService.createSalesOrder(new CreateSalesOrderRequest(
                    "SO-RBAC-2", walkInCustomer.getCustomerId(), BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP,
                    BigDecimal.ZERO,
                    List.of(new CreateSalesOrderItemRequest(ballProduct.getProductId(), 1, null))
            ), salesOfficerId);
            assertThrows(BusinessRuleException.class,
                    () -> salesService.completeSalesOrder(walkInOrder.getOrderId(), accountantId));
        }

        @Test
        void rejectsIllegalCompletionStateAndRollsBackOnInsufficientStock() {
            SalesOrderResponse pendingOrder = salesService.createSalesOrder(new CreateSalesOrderRequest(
                    "SO-PEND-1", walkInCustomer.getCustomerId(), new BigDecimal("8.00"), DeliveryMode.SHOP_PICKUP,
                    BigDecimal.ZERO,
                    List.of(new CreateSalesOrderItemRequest(ballProduct.getProductId(), 2, null))
            ), salesOfficerId);
            assertThrows(InvalidStateTransitionException.class,
                    () -> salesService.completeSalesOrder(pendingOrder.getOrderId(), salesOfficerId));

            // Multi-line order where first line has stock (10 <= 25) and second line exceeds stock (31 > 30)
            SalesOrderResponse shortOrder = salesService.createSalesOrder(new CreateSalesOrderRequest(
                    "SO-SHORT-1", walkInCustomer.getCustomerId(), BigDecimal.ZERO, DeliveryMode.SHOP_PICKUP,
                    BigDecimal.ZERO,
                    List.of(
                            new CreateSalesOrderItemRequest(batProduct.getProductId(), 10, null),
                            new CreateSalesOrderItemRequest(ballProduct.getProductId(), 31, null)
                    )
            ), salesOfficerId);

            AtomicInteger commitCount = new AtomicInteger();
            AtomicInteger rollbackCount = new AtomicInteger();
            AtomicBoolean autoCommit = new AtomicBoolean(true);
            DatabaseConfig recordingConfig = new DatabaseConfig("jdbc:postgresql://localhost:5432/unused", "u", "p") {
                @Override
                public Connection openConnection() {
                    return (Connection) Proxy.newProxyInstance(
                            Connection.class.getClassLoader(),
                            new Class<?>[]{Connection.class},
                            (proxy, method, args) -> switch (method.getName()) {
                                case "getAutoCommit" -> autoCommit.get();
                                case "setAutoCommit" -> {
                                    autoCommit.set((Boolean) args[0]);
                                    yield null;
                                }
                                case "commit" -> {
                                    commitCount.incrementAndGet();
                                    yield null;
                                }
                                case "rollback" -> {
                                    rollbackCount.incrementAndGet();
                                    yield null;
                                }
                                case "isClosed" -> false;
                                default -> null;
                            }
                    );
                }
            };

            SalesService txSalesService = new SalesServiceImpl(
                    salesOrderDao, customerDao, productDao, policyDao,
                    approvalDao, alertDao, userDao, new TransactionManager(recordingConfig));

            assertThrows(InsufficientStockException.class,
                    () -> txSalesService.completeSalesOrder(shortOrder.getOrderId(), salesOfficerId));

            assertEquals(0, commitCount.get());
            assertEquals(1, rollbackCount.get());
            assertEquals(25, productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty());
            assertEquals(30, productDao.findById(ballProduct.getProductId()).orElseThrow().getAvailableQty());
            assertEquals(SalesOrderStatus.AUTO_APPROVED,
                    salesOrderDao.findById(shortOrder.getOrderId()).orElseThrow().getStatus());
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void allowsExactCreditAndDiscountBoundariesAndSuppressesDuplicateLowStockAlert() {
            // Exact discount == 5.00% -> AUTO_APPROVED; netPayable = 20000 - 1000 + 5000? Let's make exact 25000.00!
            // 13 * 2000 = 26000; 5% = 1300 -> 24700 + 300 delivery = 25000.00 == credit_limit (25000.00)!
            SalesOrderResponse exactOrder = salesService.createSalesOrder(new CreateSalesOrderRequest(
                    "SO-EXACT-1",
                    b2bCustomer.getCustomerId(),
                    new BigDecimal("5.00"),
                    DeliveryMode.LOCAL_DELIVERY,
                    new BigDecimal("300.00"),
                    List.of(new CreateSalesOrderItemRequest(batProduct.getProductId(), 13, new BigDecimal("2000.00")))
            ), salesOfficerId);

            assertEquals(SalesOrderStatus.AUTO_APPROVED, exactOrder.getStatus());
            assertEquals(new BigDecimal("25000.00"), exactOrder.getNetPayable());

            // Complete exactOrder: 25 - 13 = 12 < 20 -> creates 1 OPEN LOW_STOCK_ALERT
            salesService.completeSalesOrder(exactOrder.getOrderId(), salesOfficerId);
            assertEquals(12, productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty());
            assertEquals(1, alertDao.findFiltered(AlertStatus.OPEN, AlertType.LOW_STOCK_ALERT,
                    batProduct.getProductId(), null).size());

            // Second order drains remaining 12 == available_qty to 0 -> must NOT insert duplicate OPEN LOW_STOCK_ALERT
            SalesOrderResponse drainOrder = salesService.createSalesOrder(new CreateSalesOrderRequest(
                    "SO-EXACT-2",
                    walkInCustomer.getCustomerId(),
                    BigDecimal.ZERO,
                    DeliveryMode.SHOP_PICKUP,
                    BigDecimal.ZERO,
                    List.of(new CreateSalesOrderItemRequest(batProduct.getProductId(), 12, null))
            ), salesOfficerId);
            salesService.completeSalesOrder(drainOrder.getOrderId(), salesOfficerId);

            assertEquals(0, productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty());
            assertEquals(1, alertDao.findFiltered(AlertStatus.OPEN, AlertType.LOW_STOCK_ALERT,
                    batProduct.getProductId(), null).size());
        }
    }
}
