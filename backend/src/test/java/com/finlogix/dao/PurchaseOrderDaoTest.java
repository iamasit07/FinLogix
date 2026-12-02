package com.finlogix.dao;

import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.beans.Vendor;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.dao.impl.JdbcPurchaseOrderDao;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.dao.impl.JdbcVendorDao;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.RoleCode;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseOrderDaoTest extends TestDbSupport {

    private User seedUser(String email, RoleCode code) {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        Role role = roleDao.findByCode(code)
                .orElseGet(() -> roleDao.save(new Role(null, code, code.getDisplayName(),
                        code == RoleCode.ROLE_SHOP_OWNER ? 1 : 3)));
        User u = new User();
        u.setFullName(code.getDisplayName());
        u.setEmail(email);
        u.setPhone("9811099901");
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId()));
    }

    private Vendor seedVendor(String gstin) {
        VendorDao vendorDao = new JdbcVendorDao(transactionManager());
        Vendor v = new Vendor();
        v.setLegalName("PO Test Vendor");
        v.setGstin(gstin);
        v.setPhone("9811099902");
        v.setPaymentTerms("Net 15 Days");
        v.setActive(true);
        return vendorDao.create(v);
    }

    private Product seedProduct(String sku) {
        ProductDao productDao = new JdbcProductDao(transactionManager());
        Product p = new Product();
        p.setSkuCode(sku);
        p.setProductName("PO Test Bat");
        p.setBrand("SG");
        p.setSportCategory("Cricket");
        p.setUnitOfMeasure("PCS");
        p.setAvailableQty(10);
        p.setSafetyBuffer(15);
        p.setReorderPoint(30);
        p.setLandedCost(new BigDecimal("1400.00"));
        p.setSellingPrice(new BigDecimal("2400.00"));
        p.setActive(true);
        return productDao.create(p);
    }

    private PurchaseOrder buildPo(String poNumber, UUID vendorId, UUID createdBy, UUID productId) {
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setProductId(productId);
        item.setOrderedQty(10);
        item.setUnitPrice(new BigDecimal("1450.00"));
        item.setBaselinePrice(new BigDecimal("1400.00"));

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber(poNumber);
        po.setVendorId(vendorId);
        po.setCreatedBy(createdBy);
        po.setStatus(PurchaseOrderStatus.PENDING_APPROVAL);
        po.setTotalAmount(new BigDecimal("14500.00"));
        po.setExpectedDeliveryDate(LocalDate.now().plusDays(5));
        po.setItems(List.of(item));
        return po;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsWithGeneratedLineTotalLocksForUpdateAndUpdatesStatus() {
            PurchaseOrderDao poDao = new JdbcPurchaseOrderDao(transactionManager());
            User clerk = seedUser("po-clerk-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_PROCUREMENT_CLERK);
            User owner = seedUser("po-owner-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SHOP_OWNER);
            Vendor vendor = seedVendor("09AABCP1111K1Z5");
            Product product = seedProduct("PO-SKU-" + UUID.randomUUID().toString().substring(0, 8));

            String poNum = "PO-2026-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            PurchaseOrder created = poDao.create(buildPo(poNum, vendor.getVendorId(), clerk.getUserId(), product.getProductId()));

            assertNotNull(created.getPoId());
            assertEquals(1, created.getItems().size());
            assertEquals(new BigDecimal("14500.00"), created.getItems().get(0).getLineTotal());
            assertTrue(poDao.findByPoNumber(poNum).isPresent());
            assertTrue(poDao.findByIdForUpdate(created.getPoId()).isPresent());

            PurchaseOrder approved = poDao.updateStatus(
                    created.getPoId(), PurchaseOrderStatus.APPROVED, owner.getUserId(), null);
            assertEquals(PurchaseOrderStatus.APPROVED, approved.getStatus());
            assertEquals(owner.getUserId(), approved.getApprovedBy());
            assertTrue(poDao.findAll(PurchaseOrderStatus.APPROVED).stream()
                    .anyMatch(p -> p.getPoId().equals(created.getPoId())));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicatePoNumber() {
            PurchaseOrderDao poDao = new JdbcPurchaseOrderDao(transactionManager());
            User clerk = seedUser("po-dup-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_PROCUREMENT_CLERK);
            Vendor vendor = seedVendor("09AABCP2222K1Z5");
            Product product = seedProduct("PO-DUP-" + UUID.randomUUID().toString().substring(0, 8));

            String poNum = "PO-2026-DUP00001";
            poDao.create(buildPo(poNum, vendor.getVendorId(), clerk.getUserId(), product.getProductId()));

            assertThrows(DuplicateResourceException.class,
                    () -> poDao.create(buildPo(poNum, vendor.getVendorId(), clerk.getUserId(), product.getProductId())));
        }

        @Test
        void rejectsSelfApprovalCheckConstraintAtDatabaseLevel() {
            PurchaseOrderDao poDao = new JdbcPurchaseOrderDao(transactionManager());
            User owner = seedUser("po-self-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_SHOP_OWNER);
            Vendor vendor = seedVendor("09AABCP3333K1Z5");
            Product product = seedProduct("PO-SELF-" + UUID.randomUUID().toString().substring(0, 8));

            PurchaseOrder created = poDao.create(buildPo(
                    "PO-2026-SELF0001", vendor.getVendorId(), owner.getUserId(), product.getProductId()));

            assertThrows(BusinessRuleException.class, () -> poDao.updateStatus(
                    created.getPoId(), PurchaseOrderStatus.APPROVED, owner.getUserId(), null));
        }

        @Test
        void rejectsMissingVendorFk() {
            PurchaseOrderDao poDao = new JdbcPurchaseOrderDao(transactionManager());
            User clerk = seedUser("po-fk-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_PROCUREMENT_CLERK);
            Product product = seedProduct("PO-FK-" + UUID.randomUUID().toString().substring(0, 8));

            assertThrows(ValidationException.class, () -> poDao.create(
                    buildPo("PO-2026-FK000001", UUID.randomUUID(), clerk.getUserId(), product.getProductId())));
        }

        @Test
        void rejectsMissingPoStatusUpdate() {
            PurchaseOrderDao poDao = new JdbcPurchaseOrderDao(transactionManager());
            assertThrows(ResourceNotFoundException.class, () -> poDao.updateStatus(
                    UUID.randomUUID(), PurchaseOrderStatus.CANCELLED, null, "Missing"));
        }
    }
}
