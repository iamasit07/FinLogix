package com.finlogix.service;

import com.finlogix.beans.Customer;
import com.finlogix.beans.Product;
import com.finlogix.beans.Role;
import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.SalesOrderItem;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.beans.Vendor;
import com.finlogix.dto.AnalyticsSummaryDto;
import com.finlogix.dto.SkuTraceabilityDto;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.AnalyticsServiceImpl;
import com.finlogix.stub.InMemoryAnalyticsDao;
import com.finlogix.stub.InMemoryApprovalRequestDao;
import com.finlogix.stub.InMemoryCustomerDao;
import com.finlogix.stub.InMemoryFinancialAlertDao;
import com.finlogix.stub.InMemoryGoodsReceiptDao;
import com.finlogix.stub.InMemoryProductDao;
import com.finlogix.stub.InMemoryPurchaseOrderDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemorySalesOrderDao;
import com.finlogix.stub.InMemoryShopPolicyDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.InMemoryVendorDao;
import com.finlogix.stub.InMemoryVendorProductQuoteDao;
import com.finlogix.stub.InMemoryVendorReliabilityDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalyticsServiceTest {

    private InMemoryRoleDao roleDao;
    private InMemoryUserDao userDao;
    private InMemoryProductDao productDao;
    private InMemoryVendorDao vendorDao;
    private InMemoryCustomerDao customerDao;
    private InMemorySalesOrderDao salesOrderDao;
    private AnalyticsService analyticsService;

    private UUID ownerId;
    private UUID accountantId;
    private UUID clerkId;
    private UUID inactiveOwnerId;

    @BeforeEach
    void setUp() {
        roleDao = new InMemoryRoleDao();
        userDao = new InMemoryUserDao(roleDao);
        productDao = new InMemoryProductDao();
        vendorDao = new InMemoryVendorDao();
        InMemoryShopPolicyDao policyDao = new InMemoryShopPolicyDao();
        InMemoryPurchaseOrderDao poDao = new InMemoryPurchaseOrderDao();
        InMemoryGoodsReceiptDao grDao = new InMemoryGoodsReceiptDao();
        InMemoryVendorProductQuoteDao quoteDao = new InMemoryVendorProductQuoteDao(vendorDao, productDao);
        InMemoryVendorReliabilityDao reliabilityDao = new InMemoryVendorReliabilityDao(
                vendorDao, policyDao, poDao, grDao, quoteDao, productDao);
        customerDao = new InMemoryCustomerDao();
        salesOrderDao = new InMemorySalesOrderDao();
        InMemoryApprovalRequestDao approvalDao = new InMemoryApprovalRequestDao();
        InMemoryFinancialAlertDao alertDao = new InMemoryFinancialAlertDao();

        InMemoryAnalyticsDao analyticsDao = new InMemoryAnalyticsDao(
                productDao, vendorDao, poDao, grDao, reliabilityDao,
                customerDao, salesOrderDao, approvalDao, alertDao);
        analyticsService = new AnalyticsServiceImpl(analyticsDao, userDao, new NoOpTransactionManager());

        Role ownerRole = roleDao.findByCode(RoleCode.ROLE_SHOP_OWNER).orElseThrow();
        Role accountantRole = roleDao.findByCode(RoleCode.ROLE_ACCOUNTANT).orElseThrow();
        Role clerkRole = roleDao.findByCode(RoleCode.ROLE_PROCUREMENT_CLERK).orElseThrow();

        ownerId = createUser("Owner", "owner@vse.in", "9811000001", UserStatus.ACTIVE, ownerRole.getRoleId());
        accountantId = createUser("Accountant", "acct@vse.in", "9811000002", UserStatus.ACTIVE, accountantRole.getRoleId());
        clerkId = createUser("Clerk", "clerk@vse.in", "9811000003", UserStatus.ACTIVE, clerkRole.getRoleId());
        inactiveOwnerId = createUser("Suspended", "susp@vse.in", "9811000004", UserStatus.SUSPENDED, ownerRole.getRoleId());

        ShopPolicy policy = new ShopPolicy();
        policy.setSingleton(true);
        policy.setShopName("Victory Sports Emporium");
        policy.setShopGstin("09AABCV4821M1Z5");
        policy.setCurrency("INR");
        policy.setPoApprovalLimit(new BigDecimal("50000.00"));
        policy.setMaxDiscountPct(new BigDecimal("5.00"));
        policy.setPriceSpikeAlertPct(new BigDecimal("10.00"));
        policy.setMinAcceptableMarginPct(new BigDecimal("15.00"));
        policy.setMaxVendorDefectPct(new BigDecimal("5.00"));
        policy.setMinVendorOntimePct(new BigDecimal("80.00"));
        policy.setUpdatedBy(ownerId);
        policy.setUpdatedAt(OffsetDateTime.now());
        policyDao.save(policy);
    }

    private UUID createUser(String name, String email, String phone, UserStatus status, UUID roleId) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(status);
        return userDao.create(u, List.of(roleId)).getUserId();
    }

    @Test
    @DisplayName("Empty catalog and zero denominators safely yield 0.00 without ArithmeticException")
    void zeroDivisionGuardsWorkAcrossAllMetrics() {
        customerDao.create(new Customer(
                null, CustomerType.B2B, "Zero Credit Club", "Amit", "9811090001",
                "Delhi", null, BigDecimal.ZERO, CustomerStatus.ACTIVE, null));
        vendorDao.create(new Vendor(
                null, "Zero Spend Vendor", "09AABCZ9999M1Z9", "Vijay", "9811090002",
                "z@vendor.in", "Net 15 Days", true, null));

        AnalyticsSummaryDto emptySummary = analyticsService.getAnalyticsSummary(accountantId);
        assertEquals(new BigDecimal("0.00"), emptySummary.getTotalLandedValue());
        assertEquals(new BigDecimal("0.00"), emptySummary.getTotalCatalogValue());
        assertEquals(new BigDecimal("0.00"), emptySummary.getEmbeddedProfit());
        assertEquals(new BigDecimal("0.00"), emptySummary.getPortfolioMarginPct());
        assertEquals(new BigDecimal("0.00"), emptySummary.getTotalCommittedVendorSpend());
        assertEquals(new BigDecimal("0.00"), emptySummary.getVendorSpendBreakdown().get(0).getSpendSharePct());
        assertEquals(new BigDecimal("0.00"), emptySummary.getCustomerCreditAudits().get(0).getUtilizationPct());

        productDao.create(new Product(
                null, "ZERO-SP-01", "Loss Leader Promo", "SG", "Cricket", "Std", "PCS",
                4, 2, 10, new BigDecimal("500.00"), new BigDecimal("0.00"), 0L, true, null));

        AnalyticsSummaryDto zeroSellingSummary = analyticsService.getAnalyticsSummary(ownerId);
        assertEquals(new BigDecimal("2000.00"), zeroSellingSummary.getTotalLandedValue());
        assertEquals(new BigDecimal("0.00"), zeroSellingSummary.getTotalCatalogValue());
        assertEquals(new BigDecimal("0.00"), zeroSellingSummary.getEmbeddedProfit());
        assertEquals(new BigDecimal("0.00"), zeroSellingSummary.getPortfolioMarginPct());
    }

    @Test
    @DisplayName("Restricts summary, traceability, and CSV export strictly to L1 Owner and L2 Accountant")
    void enforcesExecutiveRbacAndActiveActorChecks() {
        assertThrows(BusinessRuleException.class, () -> analyticsService.getAnalyticsSummary(clerkId));
        assertThrows(BusinessRuleException.class, () -> analyticsService.exportSkuUnitEconomicsCsv(clerkId));
        assertThrows(BusinessRuleException.class, () -> analyticsService.getSkuTraceability(UUID.randomUUID(), clerkId));
        assertThrows(BusinessRuleException.class, () -> analyticsService.getAnalyticsSummary(inactiveOwnerId));
        assertThrows(ValidationException.class, () -> analyticsService.getAnalyticsSummary(null));
        assertThrows(ResourceNotFoundException.class,
                () -> analyticsService.getSkuTraceability(UUID.randomUUID(), accountantId));
    }

    @Test
    @DisplayName("Exports RFC-4180 CSV with exact canonical headers and comma, quote, and newline escaping")
    void exportsRfc4180CsvWithExactHeadersAndProperEscaping() {
        String emptyCsv = analyticsService.exportSkuUnitEconomicsCsv(accountantId);
        assertEquals(
                "SKU,Product Description,Sport Category,Available Units,Landed Cost (INR),Catalog Price (INR),Unit Margin (%),Locked Capital (INR)",
                emptyCsv);

        productDao.create(new Product(
                null, "BAT-01", "English Willow, Grade \"A\"\nPro", "SG", "Cricket, Gear",
                "SH", "PCS", 10, 5, 20,
                new BigDecimal("1000.00"), new BigDecimal("1500.00"), 0L, true, null));
        productDao.create(new Product(
                null, "ZERO-02", "Free Kit Bag", "VSE", "Fitness",
                "L", "PCS", 3, 1, 5,
                new BigDecimal("250.00"), new BigDecimal("0.00"), 0L, true, null));

        String csv = analyticsService.exportSkuUnitEconomicsCsv(ownerId);
        String expected = String.join("\r\n",
                "SKU,Product Description,Sport Category,Available Units,Landed Cost (INR),Catalog Price (INR),Unit Margin (%),Locked Capital (INR)",
                "BAT-01,\"English Willow, Grade \"\"A\"\"\nPro\",\"Cricket, Gear\",10,1000.00,1500.00,33.33,10000.00",
                "ZERO-02,Free Kit Bag,Fitness,3,250.00,0.00,0.00,750.00");
        assertEquals(expected, csv);
    }

    @Test
    @DisplayName("Computes summary totals and traceability for existing SKU")
    void computesSummaryAndTraceabilityViaService() {
        Product bat = productDao.create(new Product(
                null, "SRV-BAT-01", "Kashmir Willow Bat", "SS", "Cricket", "SH", "PCS",
                12, 5, 10, new BigDecimal("800.00"), new BigDecimal("1200.00"), 0L, true, null));
        Customer club = customerDao.create(new Customer(
                null, CustomerType.B2B, "City Club", "Rahul", "9811088888",
                "Noida", "09AABCC1111M1Z1", new BigDecimal("25000.00"), CustomerStatus.ACTIVE, null));
        salesOrderDao.create(new SalesOrder(
                null, "SO-SRV-01", club.getCustomerId(), clerkId, ownerId,
                new BigDecimal("2400.00"), new BigDecimal("10.00"), new BigDecimal("240.00"),
                DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO, null,
                SalesOrderStatus.APPROVED, OffsetDateTime.now(),
                List.of(new SalesOrderItem(
                        null, null, bat.getProductId(), 2, new BigDecimal("1200.00"),
                        new BigDecimal("800.00"), null))));

        AnalyticsSummaryDto summary = analyticsService.getAnalyticsSummary(accountantId);
        assertEquals(new BigDecimal("9600.00"), summary.getTotalLandedValue());
        assertEquals(new BigDecimal("14400.00"), summary.getTotalCatalogValue());
        assertEquals(new BigDecimal("4800.00"), summary.getEmbeddedProfit());
        assertEquals(new BigDecimal("33.33"), summary.getPortfolioMarginPct());
        assertEquals(new BigDecimal("240.00"), summary.getDiscountLeakage());
        assertEquals(new BigDecimal("2160.00"), summary.getTotalOpenB2bExposure());

        SkuTraceabilityDto trace = analyticsService.getSkuTraceability(bat.getProductId(), ownerId);
        assertEquals("SRV-BAT-01", trace.getSkuCode());
        assertEquals(1, trace.getSalesHistory().size());
        assertTrue(trace.getPurchaseHistory().isEmpty());
    }
}
