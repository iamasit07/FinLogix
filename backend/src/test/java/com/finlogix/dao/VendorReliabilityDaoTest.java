package com.finlogix.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.Role;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.beans.Vendor;
import com.finlogix.beans.VendorProductQuote;
import com.finlogix.dao.impl.JdbcGoodsReceiptDao;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.dao.impl.JdbcPurchaseOrderDao;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcShopPolicyDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.dao.impl.JdbcVendorDao;
import com.finlogix.dao.impl.JdbcVendorProductQuoteDao;
import com.finlogix.dao.impl.JdbcVendorReliabilityDao;
import com.finlogix.dto.VendorComparisonOptionDto;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.ReliabilityStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.support.TestDbSupport;
import com.finlogix.util.PasswordHashUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VendorReliabilityDaoTest extends TestDbSupport {

    private void ensureSingletonPolicy(UUID ownerId) {
        ShopPolicyDao policyDao = new JdbcShopPolicyDao(transactionManager());
        if (policyDao.findSingleton().isEmpty()) {
            ShopPolicy p = new ShopPolicy();
            p.setSingleton(true);
            p.setShopName("Victory Sports Emporium");
            p.setShopGstin("09AABCV4821M1Z5");
            p.setCurrency("INR");
            p.setPoApprovalLimit(new BigDecimal("50000.00"));
            p.setMaxDiscountPct(new BigDecimal("5.00"));
            p.setPriceSpikeAlertPct(new BigDecimal("10.00"));
            p.setMinAcceptableMarginPct(new BigDecimal("15.00"));
            p.setMaxVendorDefectPct(new BigDecimal("5.00"));
            p.setMinVendorOntimePct(new BigDecimal("80.00"));
            p.setUpdatedBy(ownerId);
            p.setUpdatedAt(OffsetDateTime.now());
            policyDao.save(p);
        }
    }

    @Test
    @DisplayName("Computes live v_vendor_reliability scorecard and effective unit cost comparison")
    void computesScorecardsAndRankedComparisonFromLiveGrns() {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        Role ownerRole = roleDao.findByCode(RoleCode.ROLE_SHOP_OWNER)
                .orElseGet(() -> roleDao.save(new Role(null, RoleCode.ROLE_SHOP_OWNER, "Shop Owner", 1)));
        User owner = new User();
        owner.setFullName("VR Owner");
        owner.setEmail("vr-owner-" + UUID.randomUUID() + "@vse.in");
        owner.setPhone("9811066601");
        owner.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        owner.setStatus(UserStatus.ACTIVE);
        owner = userDao.create(owner, List.of(ownerRole.getRoleId()));

        ensureSingletonPolicy(owner.getUserId());

        ProductDao productDao = new JdbcProductDao(transactionManager());
        Product bat = new Product();
        bat.setSkuCode("VR-BAT-" + UUID.randomUUID().toString().substring(0, 8));
        bat.setProductName("VR Cricket Bat");
        bat.setBrand("SG");
        bat.setSportCategory("Cricket");
        bat.setUnitOfMeasure("PCS");
        bat.setAvailableQty(5);
        bat.setSafetyBuffer(15);
        bat.setReorderPoint(30);
        bat.setLandedCost(new BigDecimal("1400.00"));
        bat.setSellingPrice(new BigDecimal("2400.00"));
        bat.setActive(true);
        bat = productDao.create(bat);

        VendorDao vendorDao = new JdbcVendorDao(transactionManager());
        Vendor reliableVendor = vendorDao.create(new Vendor(null, "Reliable Sports", "09AABCV1001K1Z5", null,
                "9811066602", null, "Net 15 Days", true, null));
        Vendor riskyVendor = vendorDao.create(new Vendor(null, "Risky Sports", "09AABCV1002K1Z5", null, "9811066603",
                null, "Net 15 Days", true, null));
        Vendor newVendor = vendorDao.create(
                new Vendor(null, "New Sports", "09AABCV1003K1Z5", null, "9811066604", null, "Net 15 Days", true, null));

        // Risky vendor: 1 delivered order, 3 days late, 20/100 damaged (20% defect, 0%
        // on-time)
        PurchaseOrderDao poDao = new JdbcPurchaseOrderDao(transactionManager());
        GoodsReceiptDao grDao = new JdbcGoodsReceiptDao(transactionManager());

        PurchaseOrderItem riskyPoItem = new PurchaseOrderItem();
        riskyPoItem.setProductId(bat.getProductId());
        riskyPoItem.setOrderedQty(100);
        riskyPoItem.setUnitPrice(new BigDecimal("1000.00"));
        riskyPoItem.setBaselinePrice(new BigDecimal("1000.00"));
        PurchaseOrder riskyPo = new PurchaseOrder();
        riskyPo.setPoNumber("PO-VR-RISK-" + UUID.randomUUID().toString().substring(0, 6));
        riskyPo.setVendorId(riskyVendor.getVendorId());
        riskyPo.setCreatedBy(owner.getUserId());
        riskyPo.setStatus(PurchaseOrderStatus.RECEIVED);
        riskyPo.setTotalAmount(new BigDecimal("100000.00"));
        riskyPo.setExpectedDeliveryDate(LocalDate.now().minusDays(3));
        riskyPo.setItems(List.of(riskyPoItem));
        riskyPo = poDao.create(riskyPo);

        GoodsReceiptItem riskyGrItem = new GoodsReceiptItem();
        riskyGrItem.setPoItemId(riskyPo.getItems().get(0).getPoItemId());
        riskyGrItem.setReceivedQty(100);
        riskyGrItem.setDamagedQty(20);
        riskyGrItem.setIssueTag(GoodsReceiptIssueTag.DEFECTIVE);
        GoodsReceipt riskyGr = new GoodsReceipt();
        riskyGr.setPoId(riskyPo.getPoId());
        riskyGr.setReceivedBy(owner.getUserId());
        riskyGr.setReceiptRefNumber("GRN-VR-RISK");
        riskyGr.setDocumentUrl("https://docs.vse.in/grn/risk.pdf");
        riskyGr.setActualReceivedDate(LocalDate.now());
        riskyGr.setDelayDays(3);
        riskyGr.setItems(List.of(riskyGrItem));
        grDao.create(riskyGr);

        // Reliable vendor: 1 on-time undamaged order
        PurchaseOrderItem relPoItem = new PurchaseOrderItem();
        relPoItem.setProductId(bat.getProductId());
        relPoItem.setOrderedQty(50);
        relPoItem.setUnitPrice(new BigDecimal("1100.00"));
        relPoItem.setBaselinePrice(new BigDecimal("1100.00"));
        PurchaseOrder relPo = new PurchaseOrder();
        relPo.setPoNumber("PO-VR-REL-" + UUID.randomUUID().toString().substring(0, 6));
        relPo.setVendorId(reliableVendor.getVendorId());
        relPo.setCreatedBy(owner.getUserId());
        relPo.setStatus(PurchaseOrderStatus.RECEIVED);
        relPo.setTotalAmount(new BigDecimal("55000.00"));
        relPo.setExpectedDeliveryDate(LocalDate.now());
        relPo.setItems(List.of(relPoItem));
        relPo = poDao.create(relPo);

        GoodsReceiptItem relGrItem = new GoodsReceiptItem();
        relGrItem.setPoItemId(relPo.getItems().get(0).getPoItemId());
        relGrItem.setReceivedQty(50);
        relGrItem.setDamagedQty(0);
        relGrItem.setIssueTag(GoodsReceiptIssueTag.NONE);
        GoodsReceipt relGr = new GoodsReceipt();
        relGr.setPoId(relPo.getPoId());
        relGr.setReceivedBy(owner.getUserId());
        relGr.setReceiptRefNumber("GRN-VR-REL");
        relGr.setDocumentUrl("https://docs.vse.in/grn/rel.pdf");
        relGr.setActualReceivedDate(LocalDate.now());
        relGr.setDelayDays(0);
        relGr.setItems(List.of(relGrItem));
        grDao.create(relGr);

        // Quotes: risky quotes 1000 (effective = 1000 / 0.8 = 1250.00), reliable quotes
        // 1100 (effective = 1100.00)
        VendorProductQuoteDao quoteDao = new JdbcVendorProductQuoteDao(transactionManager());
        quoteDao.upsert(new VendorProductQuote(null, riskyVendor.getVendorId(), bat.getProductId(),
                new BigDecimal("1000.00"), 3, null));
        quoteDao.upsert(new VendorProductQuote(null, reliableVendor.getVendorId(), bat.getProductId(),
                new BigDecimal("1100.00"), 3, null));

        VendorReliabilityDao reliabilityDao = new JdbcVendorReliabilityDao(transactionManager());

        VendorReliabilityDto riskyCard = reliabilityDao.findByVendorId(riskyVendor.getVendorId()).orElseThrow();
        assertEquals(ReliabilityStatus.HIGH_RISK, riskyCard.getReliabilityStatus());
        assertEquals(new BigDecimal("20.00"), riskyCard.getDefectRatePct());
        assertEquals(new BigDecimal("0.00"), riskyCard.getOnTimeRatePct());
        assertEquals(new BigDecimal("20000.00"), riskyCard.getTotalDamageLossInr());

        VendorReliabilityDto relCard = reliabilityDao.findByVendorId(reliableVendor.getVendorId()).orElseThrow();
        assertEquals(ReliabilityStatus.RELIABLE, relCard.getReliabilityStatus());

        VendorReliabilityDto newCard = reliabilityDao.findByVendorId(newVendor.getVendorId()).orElseThrow();
        assertEquals(ReliabilityStatus.NEW_VENDOR, newCard.getReliabilityStatus());
        assertEquals(new BigDecimal("100.00"), newCard.getOnTimeRatePct());

        List<VendorComparisonOptionDto> options = reliabilityDao.findComparisonOptionsForProduct(bat.getProductId());
        assertEquals(2, options.size());
        assertEquals(reliableVendor.getVendorId(), options.get(0).getVendorId());
        assertEquals(new BigDecimal("1100.00"), options.get(0).getEffectiveUnitCost());
        assertTrue(options.get(0).isRecommended());
        assertFalse(options.get(0).isRequiresOwnerApproval());

        assertEquals(riskyVendor.getVendorId(), options.get(1).getVendorId());
        assertEquals(new BigDecimal("1250.00"), options.get(1).getEffectiveUnitCost());
        assertFalse(options.get(1).isRecommended());
        assertTrue(options.get(1).isRequiresOwnerApproval());
    }
}
