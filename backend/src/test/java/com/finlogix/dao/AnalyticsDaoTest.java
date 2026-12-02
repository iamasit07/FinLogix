package com.finlogix.dao;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.Customer;
import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.Role;
import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.SalesOrderItem;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.beans.Vendor;
import com.finlogix.dao.impl.JdbcAnalyticsDao;
import com.finlogix.dao.impl.JdbcApprovalRequestDao;
import com.finlogix.dao.impl.JdbcCustomerDao;
import com.finlogix.dao.impl.JdbcFinancialAlertDao;
import com.finlogix.dao.impl.JdbcGoodsReceiptDao;
import com.finlogix.dao.impl.JdbcProductDao;
import com.finlogix.dao.impl.JdbcPurchaseOrderDao;
import com.finlogix.dao.impl.JdbcRoleDao;
import com.finlogix.dao.impl.JdbcSalesOrderDao;
import com.finlogix.dao.impl.JdbcShopPolicyDao;
import com.finlogix.dao.impl.JdbcUserDao;
import com.finlogix.dao.impl.JdbcVendorDao;
import com.finlogix.dto.CategoryValuationDto;
import com.finlogix.dto.CustomerCreditAuditDto;
import com.finlogix.dto.SkuTraceabilityDto;
import com.finlogix.dto.SkuUnitEconomicsDto;
import com.finlogix.dto.VendorSpendDto;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.enums.UserStatus;
import com.finlogix.support.TestDbSupport;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalyticsDaoTest extends TestDbSupport {

    private AnalyticsDao analyticsDao() {
        return new JdbcAnalyticsDao(transactionManager());
    }

    private User createActor(RoleCode code, String tag) {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        Role role = roleDao.findByCode(code)
                .orElseGet(() -> roleDao.save(new Role(null, code, code.getDisplayName(), code.getAuthorityLevel())));
        User user = new User();
        user.setFullName("Analytics " + tag);
        user.setEmail("analytics-" + tag + "-" + UUID.randomUUID() + "@vse.in");
        user.setPhone("98110777" + tag.substring(0, 2));
        user.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        user.setStatus(UserStatus.ACTIVE);
        return userDao.create(user, List.of(role.getRoleId()));
    }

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
    @DisplayName("Returns safe COALESCE zeroes and empty lists when database tables are empty")
    void returnsCoalescedZeroesOnEmptyDatabase() {
        AnalyticsDao dao = analyticsDao();

        assertEquals(new BigDecimal("0.00"), dao.calculateDiscountLeakage());
        assertEquals(0L, dao.countActiveProducts());
        assertEquals(0L, dao.countLowStockProducts());
        assertEquals(0L, dao.countOpenAlerts());
        assertEquals(0L, dao.countPendingApprovals());
        assertTrue(dao.findCategoryValuations().isEmpty());
        assertTrue(dao.findSkuUnitEconomics().isEmpty());
        assertTrue(dao.findVendorSpendBreakdown().isEmpty());
        assertTrue(dao.findCustomerCreditAudits().isEmpty());
        assertTrue(dao.findSkuTraceability(UUID.randomUUID()).isEmpty());
    }

    @Test
    @DisplayName("Computes category valuation, vendor spend, B2B credit exposure, counts, and SKU traceability")
    void computesCrossDomainAnalyticsAndTraceability() {
        User owner = createActor(RoleCode.ROLE_SHOP_OWNER, "01");
        User clerk = createActor(RoleCode.ROLE_PROCUREMENT_CLERK, "02");
        ensureSingletonPolicy(owner.getUserId());

        ProductDao productDao = new JdbcProductDao(transactionManager());
        Product bat = productDao.create(new Product(
                null, "AN-BAT-01", "English Willow Bat", "SG", "Cricket", "SH", "PCS",
                10, 5, 20, new BigDecimal("1000.00"), new BigDecimal("1500.00"), 0L, true, null));
        Product promoBall = productDao.create(new Product(
                null, "AN-BALL-01", "Promo Sample Ball", "Cosco", "Football", "Size 5", "PCS",
                5, 2, 5, new BigDecimal("200.00"), new BigDecimal("0.00"), 0L, true, null));
        productDao.create(new Product(
                null, "AN-OLD-01", "Discontinued Net", "Nivia", "Badminton", "Std", "PCS",
                2, 1, 10, new BigDecimal("500.00"), new BigDecimal("800.00"), 0L, false, null));

        VendorDao vendorDao = new JdbcVendorDao(transactionManager());
        Vendor vendorA = vendorDao.create(new Vendor(
                null, "Alpha Sports Supply", "09AABCA1111M1Z1", "Ramesh", "9811011111",
                "alpha@vendor.in", "Net 15 Days", true, null));
        Vendor vendorB = vendorDao.create(new Vendor(
                null, "Beta Gear Co", "09AABCB2222M1Z2", "Suresh", "9811022222",
                "beta@vendor.in", "Net 30 Days", true, null));

        PurchaseOrderDao poDao = new JdbcPurchaseOrderDao(transactionManager());
        PurchaseOrder approvedPo = poDao.create(new PurchaseOrder(
                null, "PO-AN-001", vendorA.getVendorId(), clerk.getUserId(), owner.getUserId(),
                PurchaseOrderStatus.RECEIVED, new BigDecimal("30000.00"), LocalDate.now().minusDays(2),
                false, null, OffsetDateTime.now(),
                List.of(new PurchaseOrderItem(
                        null, null, bat.getProductId(), 30, new BigDecimal("1000.00"),
                        new BigDecimal("1000.00"), null))));
        poDao.create(new PurchaseOrder(
                null, "PO-AN-002", vendorB.getVendorId(), clerk.getUserId(), null,
                PurchaseOrderStatus.CANCELLED, new BigDecimal("99000.00"), LocalDate.now().plusDays(3),
                false, "Cancelled order", OffsetDateTime.now(),
                List.of(new PurchaseOrderItem(
                        null, null, bat.getProductId(), 99, new BigDecimal("1000.00"),
                        new BigDecimal("1000.00"), null))));

        GoodsReceiptDao grnDao = new JdbcGoodsReceiptDao(transactionManager());
        UUID poItemId = approvedPo.getItems().get(0).getPoItemId();
        grnDao.create(new GoodsReceipt(
                null, approvedPo.getPoId(), owner.getUserId(), "GRN-AN-001", "https://vse.in/docs/grn-an-001.pdf",
                LocalDate.now(), 2, "2 damaged", OffsetDateTime.now(),
                List.of(new GoodsReceiptItem(
                        null, null, poItemId, 30, 2, 0, GoodsReceiptIssueTag.BROKEN_IN_TRANSIT))));

        CustomerDao customerDao = new JdbcCustomerDao(transactionManager());
        Customer b2bClub = customerDao.create(new Customer(
                null, CustomerType.B2B, "Metro Cricket Academy", "Coach Vikram", "9811033333",
                "Delhi", "07AABCM1234L1Z9", new BigDecimal("50000.00"), CustomerStatus.ACTIVE, null));
        Customer walkIn = customerDao.create(new Customer(
                null, CustomerType.WALK_IN, "Walk-In Counter", "Cash", "9811044444",
                "Local", null, BigDecimal.ZERO, CustomerStatus.ACTIVE, null));

        SalesOrderDao salesOrderDao = new JdbcSalesOrderDao(transactionManager());
        salesOrderDao.create(new SalesOrder(
                null, "SO-AN-001", b2bClub.getCustomerId(), clerk.getUserId(), owner.getUserId(),
                new BigDecimal("15000.00"), new BigDecimal("10.00"), new BigDecimal("1500.00"),
                DeliveryMode.LOCAL_DELIVERY, new BigDecimal("200.00"), null,
                SalesOrderStatus.APPROVED, OffsetDateTime.now(),
                List.of(new SalesOrderItem(
                        null, null, bat.getProductId(), 10, new BigDecimal("1500.00"),
                        new BigDecimal("1000.00"), null))));
        salesOrderDao.create(new SalesOrder(
                null, "SO-AN-002", b2bClub.getCustomerId(), clerk.getUserId(), owner.getUserId(),
                new BigDecimal("3000.00"), new BigDecimal("0.00"), BigDecimal.ZERO,
                DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO, null,
                SalesOrderStatus.COMPLETED, OffsetDateTime.now(),
                List.of(new SalesOrderItem(
                        null, null, bat.getProductId(), 2, new BigDecimal("1500.00"),
                        new BigDecimal("1000.00"), null))));
        salesOrderDao.create(new SalesOrder(
                null, "SO-AN-003", walkIn.getCustomerId(), clerk.getUserId(), null,
                new BigDecimal("4500.00"), new BigDecimal("10.00"), new BigDecimal("450.00"),
                DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO, null,
                SalesOrderStatus.CANCELLED, OffsetDateTime.now(),
                List.of(new SalesOrderItem(
                        null, null, bat.getProductId(), 3, new BigDecimal("1500.00"),
                        new BigDecimal("1000.00"), null))));

        ApprovalRequestDao approvalDao = new JdbcApprovalRequestDao(transactionManager());
        approvalDao.create(new ApprovalRequest(
                null, ApprovalEntityType.SALES_ORDER, UUID.randomUUID(), "SO-AN-REQ",
                ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED, "Discount > 5%", new BigDecimal("13700.00"),
                clerk.getUserId(), null, ApprovalStatus.PENDING, null, OffsetDateTime.now(), null));

        FinancialAlertDao alertDao = new JdbcFinancialAlertDao(transactionManager());
        alertDao.create(new FinancialAlert(
                null, AlertType.LOW_STOCK_ALERT, bat.getProductId(), null, approvedPo.getPoId(),
                "Low Stock Alert", "Low stock alert", new BigDecimal("10.00"), new BigDecimal("20.00"),
                AlertStatus.OPEN, null, OffsetDateTime.now()));

        AnalyticsDao dao = analyticsDao();

        List<CategoryValuationDto> categories = dao.findCategoryValuations();
        assertEquals(3, categories.size());
        CategoryValuationDto cricket = categories.get(0);
        assertEquals("Cricket", cricket.getSportCategory());
        assertEquals(new BigDecimal("10000.00"), cricket.getLandedValue());
        assertEquals(new BigDecimal("15000.00"), cricket.getCatalogValue());
        assertEquals(new BigDecimal("5000.00"), cricket.getEmbeddedProfit());
        assertEquals(new BigDecimal("33.33"), cricket.getCategoryMarginPct());

        List<SkuUnitEconomicsDto> skus = dao.findSkuUnitEconomics();
        assertEquals(3, skus.size());
        SkuUnitEconomicsDto ballEconomics = skus.stream()
                .filter(s -> s.getSkuCode().equals("AN-BALL-01"))
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("0.00"), ballEconomics.getUnitMarginPct());
        assertFalse(ballEconomics.isLowStock());

        assertEquals(2L, dao.countActiveProducts());
        assertEquals(1L, dao.countLowStockProducts());
        assertEquals(1L, dao.countOpenAlerts());
        assertEquals(1L, dao.countPendingApprovals());
        assertEquals(new BigDecimal("1500.00"), dao.calculateDiscountLeakage());

        List<VendorSpendDto> vendorSpends = dao.findVendorSpendBreakdown();
        assertEquals(2, vendorSpends.size());
        assertEquals("Alpha Sports Supply", vendorSpends.get(0).getLegalName());
        assertEquals(new BigDecimal("30000.00"), vendorSpends.get(0).getCommittedSpend());
        assertEquals(new BigDecimal("100.00"), vendorSpends.get(0).getSpendSharePct());
        assertEquals(new BigDecimal("2000.00"), vendorSpends.get(0).getTotalDamageLossInr());
        assertEquals(new BigDecimal("0.00"), vendorSpends.get(1).getCommittedSpend());

        List<CustomerCreditAuditDto> creditAudits = dao.findCustomerCreditAudits();
        assertEquals(1, creditAudits.size());
        CustomerCreditAuditDto audit = creditAudits.get(0);
        assertEquals("Metro Cricket Academy", audit.getCompanyName());
        assertEquals(new BigDecimal("13700.00"), audit.getOpenExposure());
        assertEquals(new BigDecimal("36300.00"), audit.getRemainingHeadroom());
        assertEquals(new BigDecimal("27.40"), audit.getUtilizationPct());
        assertEquals(new BigDecimal("1500.00"), audit.getCumulativeDiscountGranted());
        assertEquals(1L, audit.getOpenOrderCount());

        Optional<SkuTraceabilityDto> traceOpt = dao.findSkuTraceability(bat.getProductId());
        assertTrue(traceOpt.isPresent());
        SkuTraceabilityDto trace = traceOpt.get();
        assertEquals(2, trace.getPurchaseHistory().size());
        assertEquals(1, trace.getGoodsReceiptHistory().size());
        assertEquals(28, trace.getGoodsReceiptHistory().get(0).getUsableQty());
        assertEquals(3, trace.getSalesHistory().size());
    }
}
