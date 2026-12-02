package com.finlogix.dao;

import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.beans.Vendor;
import com.finlogix.dao.impl.JdbcGoodsReceiptDao;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.dao.impl.JdbcPurchaseOrderDao;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.dao.impl.JdbcVendorDao;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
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

class GoodsReceiptDaoTest extends TestDbSupport {

    private User seedUser(String email, RoleCode code) {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        Role role = roleDao.findByCode(code)
                .orElseGet(() -> roleDao.save(new Role(null, code, code.getDisplayName(), 3)));
        User u = new User();
        u.setFullName(code.getDisplayName());
        u.setEmail(email);
        u.setPhone("9811077801");
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId()));
    }

    private PurchaseOrder seedApprovedPo(UUID createdBy, String gstin) {
        VendorDao vendorDao = new JdbcVendorDao(transactionManager());
        Vendor v = new Vendor();
        v.setLegalName("GRN Test Vendor");
        v.setGstin(gstin);
        v.setPhone("9811077802");
        v.setPaymentTerms("Net 15 Days");
        v.setActive(true);
        Vendor vendor = vendorDao.create(v);

        ProductDao productDao = new JdbcProductDao(transactionManager());
        Product p = new Product();
        p.setSkuCode("GRN-SKU-" + UUID.randomUUID().toString().substring(0, 8));
        p.setProductName("GRN Bat");
        p.setBrand("SG");
        p.setSportCategory("Cricket");
        p.setUnitOfMeasure("PCS");
        p.setAvailableQty(5);
        p.setSafetyBuffer(15);
        p.setReorderPoint(30);
        p.setLandedCost(new BigDecimal("1400.00"));
        p.setSellingPrice(new BigDecimal("2400.00"));
        p.setActive(true);
        Product product = productDao.create(p);

        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setProductId(product.getProductId());
        item.setOrderedQty(20);
        item.setUnitPrice(new BigDecimal("1400.00"));
        item.setBaselinePrice(new BigDecimal("1400.00"));

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-2026-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        po.setVendorId(vendor.getVendorId());
        po.setCreatedBy(createdBy);
        po.setStatus(PurchaseOrderStatus.APPROVED);
        po.setTotalAmount(new BigDecimal("28000.00"));
        po.setExpectedDeliveryDate(LocalDate.now());
        po.setItems(List.of(item));
        return new JdbcPurchaseOrderDao(transactionManager()).create(po);
    }

    private GoodsReceipt buildReceipt(PurchaseOrder po, UUID receivedBy, int receivedQty, int damagedQty) {
        GoodsReceiptItem item = new GoodsReceiptItem();
        item.setPoItemId(po.getItems().get(0).getPoItemId());
        item.setReceivedQty(receivedQty);
        item.setDamagedQty(damagedQty);
        item.setIssueTag(damagedQty > 0 ? GoodsReceiptIssueTag.BROKEN_IN_TRANSIT : GoodsReceiptIssueTag.NONE);

        GoodsReceipt gr = new GoodsReceipt();
        gr.setPoId(po.getPoId());
        gr.setReceivedBy(receivedBy);
        gr.setReceiptRefNumber("GRN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        gr.setDocumentUrl("https://docs.vse.in/grn/sample.pdf");
        gr.setActualReceivedDate(LocalDate.now().plusDays(2));
        gr.setDelayDays(2);
        gr.setItems(List.of(item));
        return gr;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void createsGrnWithGeneratedUsableQtyAndQueriesByPoId() {
            GoodsReceiptDao grDao = new JdbcGoodsReceiptDao(transactionManager());
            User storekeeper = seedUser("grn-sk-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_STOREKEEPER);
            PurchaseOrder po = seedApprovedPo(storekeeper.getUserId(), "09AABCG1111K1Z5");

            GoodsReceipt created = grDao.create(buildReceipt(po, storekeeper.getUserId(), 20, 3));
            assertNotNull(created.getReceiptId());
            assertEquals(1, created.getItems().size());
            assertEquals(17, created.getItems().get(0).getUsableQty());
            assertEquals(GoodsReceiptIssueTag.BROKEN_IN_TRANSIT, created.getItems().get(0).getIssueTag());
            assertTrue(grDao.existsByPoId(po.getPoId()));
            assertTrue(grDao.findByPoId(po.getPoId()).isPresent());
            assertTrue(grDao.findById(created.getReceiptId()).isPresent());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsDuplicateGrnForSamePo() {
            GoodsReceiptDao grDao = new JdbcGoodsReceiptDao(transactionManager());
            User storekeeper = seedUser("grn-dup-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_STOREKEEPER);
            PurchaseOrder po = seedApprovedPo(storekeeper.getUserId(), "09AABCG2222K1Z5");

            grDao.create(buildReceipt(po, storekeeper.getUserId(), 10, 0));
            assertThrows(DuplicateResourceException.class,
                    () -> grDao.create(buildReceipt(po, storekeeper.getUserId(), 10, 0)));
        }

        @Test
        void rejectsDamagedGreaterThanReceivedCheckConstraint() {
            GoodsReceiptDao grDao = new JdbcGoodsReceiptDao(transactionManager());
            User storekeeper = seedUser("grn-chk-" + UUID.randomUUID() + "@vse.in", RoleCode.ROLE_STOREKEEPER);
            PurchaseOrder po = seedApprovedPo(storekeeper.getUserId(), "09AABCG3333K1Z5");

            assertThrows(BusinessRuleException.class,
                    () -> grDao.create(buildReceipt(po, storekeeper.getUserId(), 5, 6)));
        }
    }
}
