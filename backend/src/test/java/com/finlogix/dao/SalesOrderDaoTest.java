package com.finlogix.dao;

import com.finlogix.beans.Customer;
import com.finlogix.beans.Product;
import com.finlogix.beans.Role;
import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.SalesOrderItem;
import com.finlogix.beans.User;
import com.finlogix.dao.impl.JdbcCustomerDao;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcSalesOrderDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SalesOrderDaoTest extends TestDbSupport {

    private User seedUser(String email, RoleCode code) {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        Role role = roleDao.findByCode(code)
                .orElseGet(() -> roleDao.save(new Role(null, code, code.getDisplayName(),
                        code == RoleCode.ROLE_SHOP_OWNER ? 1 : 3)));
        User u = new User();
        u.setFullName(code.getDisplayName());
        u.setEmail(email);
        u.setPhone("9811044401");
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId()));
    }

    private Customer seedCustomer(String gstin) {
        CustomerDao customerDao = new JdbcCustomerDao(transactionManager());
        Customer c = new Customer();
        c.setCustomerType(CustomerType.B2B);
        c.setCompanyName("SO Test Club");
        c.setPhone("9811044402");
        c.setCity("Meerut");
        c.setGstin(gstin);
        c.setCreditLimit(new BigDecimal("100000.00"));
        c.setStatus(CustomerStatus.ACTIVE);
        return customerDao.create(c);
    }

    private Product seedProduct(String sku) {
        ProductDao productDao = new JdbcProductDao(transactionManager());
        Product p = new Product();
        p.setSkuCode(sku);
        p.setProductName("SO Test Bat");
        p.setBrand("SG");
        p.setSportCategory("Cricket");
        p.setUnitOfMeasure("PCS");
        p.setAvailableQty(50);
        p.setSafetyBuffer(15);
        p.setReorderPoint(30);
        p.setLandedCost(new BigDecimal("1400.00"));
        p.setSellingPrice(new BigDecimal("2500.00"));
        p.setActive(true);
        return productDao.create(p);
    }

    private SalesOrder buildOrder(String orderNumber, UUID customerId, UUID createdBy, UUID productId, SalesOrderStatus status) {
        SalesOrderItem item = new SalesOrderItem();
        item.setProductId(productId);
        item.setQuantity(4);
        item.setUnitSellingPrice(new BigDecimal("2500.00"));
        item.setUnitCostSnapshot(new BigDecimal("1400.00"));

        SalesOrder order = new SalesOrder();
        order.setOrderNumber(orderNumber);
        order.setCustomerId(customerId);
        order.setCreatedBy(createdBy);
        order.setMaterialSubtotal(new BigDecimal("10000.00"));
        order.setDiscountPct(new BigDecimal("5.00"));
        order.setDiscountAmount(new BigDecimal("500.00"));
        order.setDeliveryMode(DeliveryMode.LOCAL_DELIVERY);
        order.setDeliveryCharge(new BigDecimal("250.00"));
        order.setStatus(status);
        order.setItems(List.of(item));
        return order;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsWithGeneratedColumnsLocksAndCalculatesOpenCustomerExposure() {
            SalesOrderDao soDao = new JdbcSalesOrderDao(transactionManager());
            User salesOfficer = seedUser("so-officer-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SALES_OFFICER);
            User owner = seedUser("so-owner-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SHOP_OWNER);
            Customer customer = seedCustomer("09AABCS1111K1Z5");
            Product product = seedProduct("SO-SKU-" + UUID.randomUUID().toString().substring(0, 8));

            String orderNum = "SO-2026-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            SalesOrder openOrder = soDao.create(buildOrder(
                    orderNum, customer.getCustomerId(), salesOfficer.getUserId(), product.getProductId(),
                    SalesOrderStatus.AUTO_APPROVED));

            assertNotNull(openOrder.getOrderId());
            // net_payable = 10000 - 500 + 250 = 9750.00 (computed by PostgreSQL GENERATED column)
            assertEquals(new BigDecimal("9750.00"), openOrder.getNetPayable());
            assertEquals(1, openOrder.getItems().size());
            assertEquals(new BigDecimal("10000.00"), openOrder.getItems().get(0).getLineTotal());
            assertTrue(soDao.findByOrderNumber(orderNum).isPresent());
            assertTrue(soDao.findByIdForUpdate(openOrder.getOrderId()).isPresent());
            assertEquals(new BigDecimal("9750.00"), soDao.calculateOpenCustomerExposure(customer.getCustomerId()));

            // Completed, Rejected, Cancelled orders do NOT count toward open exposure
            soDao.create(buildOrder("SO-2026-COMP-" + UUID.randomUUID().toString().substring(0, 4),
                    customer.getCustomerId(), salesOfficer.getUserId(), product.getProductId(), SalesOrderStatus.COMPLETED));
            soDao.create(buildOrder("SO-2026-REJ-" + UUID.randomUUID().toString().substring(0, 4),
                    customer.getCustomerId(), salesOfficer.getUserId(), product.getProductId(), SalesOrderStatus.REJECTED));
            assertEquals(new BigDecimal("9750.00"), soDao.calculateOpenCustomerExposure(customer.getCustomerId()));

            SalesOrder approved = soDao.updateStatus(openOrder.getOrderId(), SalesOrderStatus.APPROVED, owner.getUserId());
            assertEquals(SalesOrderStatus.APPROVED, approved.getStatus());
            assertEquals(owner.getUserId(), approved.getApprovedBy());
            assertTrue(soDao.findAll(SalesOrderStatus.APPROVED).stream()
                    .anyMatch(o -> o.getOrderId().equals(openOrder.getOrderId())));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateOrderNumber() {
            SalesOrderDao soDao = new JdbcSalesOrderDao(transactionManager());
            User sales = seedUser("so-dup-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SALES_OFFICER);
            Customer customer = seedCustomer("09AABCS2222K1Z5");
            Product product = seedProduct("SO-DUP-" + UUID.randomUUID().toString().substring(0, 8));

            String num = "SO-2026-DUP00001";
            soDao.create(buildOrder(num, customer.getCustomerId(), sales.getUserId(), product.getProductId(),
                    SalesOrderStatus.AUTO_APPROVED));

            assertThrows(DuplicateResourceException.class, () -> soDao.create(buildOrder(
                    num, customer.getCustomerId(), sales.getUserId(), product.getProductId(),
                    SalesOrderStatus.AUTO_APPROVED)));
        }

        @Test
        void rejectsSelfApprovalCheckConstraintAtDatabaseLevel() {
            SalesOrderDao soDao = new JdbcSalesOrderDao(transactionManager());
            User owner = seedUser("so-self-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SHOP_OWNER);
            Customer customer = seedCustomer("09AABCS3333K1Z5");
            Product product = seedProduct("SO-SELF-" + UUID.randomUUID().toString().substring(0, 8));

            SalesOrder created = soDao.create(buildOrder(
                    "SO-2026-SELF0001", customer.getCustomerId(), owner.getUserId(), product.getProductId(),
                    SalesOrderStatus.PENDING_APPROVAL));

            assertThrows(BusinessRuleException.class, () -> soDao.updateStatus(
                    created.getOrderId(), SalesOrderStatus.APPROVED, owner.getUserId()));
        }

        @Test
        void rejectsMissingCustomerFk() {
            SalesOrderDao soDao = new JdbcSalesOrderDao(transactionManager());
            User sales = seedUser("so-fk-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SALES_OFFICER);
            Product product = seedProduct("SO-FK-" + UUID.randomUUID().toString().substring(0, 8));

            assertThrows(ValidationException.class, () -> soDao.create(buildOrder(
                    "SO-2026-FK000001", UUID.randomUUID(), sales.getUserId(), product.getProductId(),
                    SalesOrderStatus.AUTO_APPROVED)));
        }

        @Test
        void rejectsMissingOrderStatusUpdate() {
            SalesOrderDao soDao = new JdbcSalesOrderDao(transactionManager());
            assertThrows(ResourceNotFoundException.class, () -> soDao.updateStatus(
                    UUID.randomUUID(), SalesOrderStatus.COMPLETED, null));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void zeroOpenExposureReturnsZeroScaleTwo() {
            SalesOrderDao soDao = new JdbcSalesOrderDao(transactionManager());
            assertEquals(new BigDecimal("0.00"), soDao.calculateOpenCustomerExposure(UUID.randomUUID()));
        }
    }
}
