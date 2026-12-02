package com.finlogix.integration;

import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.Role;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.dao.AnalyticsDao;
import com.finlogix.dao.ApprovalRequestDao;
import com.finlogix.dao.CustomerDao;
import com.finlogix.dao.FinancialAlertDao;
import com.finlogix.dao.GoodsReceiptDao;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.PurchaseOrderDao;
import com.finlogix.dao.RoleDao;
import com.finlogix.dao.SalesOrderDao;
import com.finlogix.dao.ShopPolicyDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.dao.VendorProductQuoteDao;
import com.finlogix.dao.VendorReliabilityDao;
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
import com.finlogix.dao.impl.JdbcVendorProductQuoteDao;
import com.finlogix.dao.impl.JdbcVendorReliabilityDao;
import com.finlogix.dto.AnalyticsSummaryDto;
import com.finlogix.dto.ApprovalDecisionRequest;
import com.finlogix.dto.ApprovalRequestResponse;
import com.finlogix.dto.CreateCustomerRequest;
import com.finlogix.dto.CreateProductRequest;
import com.finlogix.dto.CreatePurchaseOrderItemRequest;
import com.finlogix.dto.CreatePurchaseOrderRequest;
import com.finlogix.dto.CreateSalesOrderItemRequest;
import com.finlogix.dto.CreateSalesOrderRequest;
import com.finlogix.dto.CreateVendorRequest;
import com.finlogix.dto.CustomerResponse;
import com.finlogix.dto.FinancialAlertResponse;
import com.finlogix.dto.GoodsReceiptResponse;
import com.finlogix.dto.ProductResponse;
import com.finlogix.dto.PurchaseOrderResponse;
import com.finlogix.dto.ReceivePurchaseOrderItemRequest;
import com.finlogix.dto.ReceivePurchaseOrderRequest;
import com.finlogix.dto.RepriceProductRequest;
import com.finlogix.dto.SalesOrderResponse;
import com.finlogix.dto.ShortfallItemDto;
import com.finlogix.dto.SkuTraceabilityDto;
import com.finlogix.dto.UpsertVendorQuoteRequest;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.dto.VendorResponse;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.ReliabilityStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.CreditLimitExceededException;
import com.finlogix.exceptions.SelfApprovalForbiddenException;
import com.finlogix.service.AnalyticsService;
import com.finlogix.service.ApprovalService;
import com.finlogix.service.CustomerService;
import com.finlogix.service.FinancialAlertService;
import com.finlogix.service.InventoryShortfallService;
import com.finlogix.service.ProcurementService;
import com.finlogix.service.ProductService;
import com.finlogix.service.SalesService;
import com.finlogix.service.VendorProductQuoteService;
import com.finlogix.service.VendorService;
import com.finlogix.service.impl.AnalyticsServiceImpl;
import com.finlogix.service.impl.ApprovalServiceImpl;
import com.finlogix.service.impl.CustomerServiceImpl;
import com.finlogix.service.impl.FinancialAlertServiceImpl;
import com.finlogix.service.impl.InventoryShortfallServiceImpl;
import com.finlogix.service.impl.ProcurementServiceImpl;
import com.finlogix.service.impl.ProductServiceImpl;
import com.finlogix.service.impl.SalesServiceImpl;
import com.finlogix.service.impl.VendorProductQuoteServiceImpl;
import com.finlogix.service.impl.VendorServiceImpl;
import com.finlogix.support.TestDbSupport;
import com.finlogix.util.PasswordHashUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end integration tests exercising real PostgreSQL persistence via {@code Jdbc*Dao}
 * and {@code *ServiceImpl} orchestration inside rolled-back {@link TestDbSupport} transactions.
 */
class FinLogixEndToEndTest extends TestDbSupport {

    private ProductService productService;
    private VendorService vendorService;
    private VendorProductQuoteService quoteService;
    private CustomerService customerService;
    private InventoryShortfallService shortfallService;
    private ProcurementService procurementService;
    private SalesService salesService;
    private ApprovalService approvalService;
    private FinancialAlertService alertService;
    private AnalyticsService analyticsService;

    private PurchaseOrderDao purchaseOrderDao;

    private UUID ownerId;
    private UUID accountantId;
    private UUID clerkId;
    private UUID storekeeperId;
    private UUID salesOfficerId;

    @BeforeEach
    void wireRealPostgreSqlServices() {
        RoleDao roleDao = new JdbcRoleDao(transactionManager());
        UserDao userDao = new JdbcUserDao(transactionManager());
        ShopPolicyDao shopPolicyDao = new JdbcShopPolicyDao(transactionManager());
        ProductDao productDao = new JdbcProductDao(transactionManager());
        VendorDao vendorDao = new JdbcVendorDao(transactionManager());
        VendorProductQuoteDao quoteDao = new JdbcVendorProductQuoteDao(transactionManager());
        CustomerDao customerDao = new JdbcCustomerDao(transactionManager());
        purchaseOrderDao = new JdbcPurchaseOrderDao(transactionManager());
        GoodsReceiptDao goodsReceiptDao = new JdbcGoodsReceiptDao(transactionManager());
        VendorReliabilityDao reliabilityDao = new JdbcVendorReliabilityDao(transactionManager());
        SalesOrderDao salesOrderDao = new JdbcSalesOrderDao(transactionManager());
        ApprovalRequestDao approvalRequestDao = new JdbcApprovalRequestDao(transactionManager());
        FinancialAlertDao financialAlertDao = new JdbcFinancialAlertDao(transactionManager());
        AnalyticsDao analyticsDao = new JdbcAnalyticsDao(transactionManager());

        productService = new ProductServiceImpl(productDao, userDao, transactionManager());
        vendorService = new VendorServiceImpl(vendorDao, userDao, transactionManager());
        quoteService = new VendorProductQuoteServiceImpl(quoteDao, vendorDao, productDao, userDao, transactionManager());
        customerService = new CustomerServiceImpl(customerDao, userDao, transactionManager());
        shortfallService = new InventoryShortfallServiceImpl(productDao, reliabilityDao);
        procurementService = new ProcurementServiceImpl(
                purchaseOrderDao, goodsReceiptDao, vendorDao, productDao, shopPolicyDao,
                reliabilityDao, approvalRequestDao, financialAlertDao, userDao, transactionManager());
        salesService = new SalesServiceImpl(
                salesOrderDao, customerDao, productDao, shopPolicyDao,
                approvalRequestDao, financialAlertDao, userDao, transactionManager());
        approvalService = new ApprovalServiceImpl(
                approvalRequestDao, purchaseOrderDao, salesOrderDao, userDao, transactionManager());
        alertService = new FinancialAlertServiceImpl(
                financialAlertDao, productDao, userDao, transactionManager());
        analyticsService = new AnalyticsServiceImpl(analyticsDao, userDao, transactionManager());

        ownerId = createStaff(roleDao, userDao, RoleCode.ROLE_SHOP_OWNER, "Shop Owner", "01");
        accountantId = createStaff(roleDao, userDao, RoleCode.ROLE_ACCOUNTANT, "Accountant", "02");
        clerkId = createStaff(roleDao, userDao, RoleCode.ROLE_PROCUREMENT_CLERK, "Procurement Clerk", "03");
        storekeeperId = createStaff(roleDao, userDao, RoleCode.ROLE_STOREKEEPER, "Storekeeper", "04");
        salesOfficerId = createStaff(roleDao, userDao, RoleCode.ROLE_SALES_OFFICER, "Sales Officer", "05");

        ensureSingletonPolicy(shopPolicyDao, ownerId);
    }

    private UUID createStaff(RoleDao roleDao, UserDao userDao, RoleCode code, String name, String suffix) {
        Role role = roleDao.findByCode(code)
                .orElseGet(() -> roleDao.save(new Role(null, code, code.getDisplayName(), code.getAuthorityLevel())));
        User user = new User();
        user.setFullName("E2E " + name);
        user.setEmail("e2e-" + code.name().toLowerCase() + "-" + UUID.randomUUID() + "@vse.in");
        user.setPhone("98110555" + suffix);
        user.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        user.setStatus(UserStatus.ACTIVE);
        return userDao.create(user, List.of(role.getRoleId())).getUserId();
    }

    private void ensureSingletonPolicy(ShopPolicyDao shopPolicyDao, UUID actingUserId) {
        if (shopPolicyDao.findSingleton().isEmpty()) {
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
            policy.setUpdatedBy(actingUserId);
            policy.setUpdatedAt(OffsetDateTime.now());
            shopPolicyDao.save(policy);
        }
    }

    @Test
    @DisplayName("Lifecycle 1: Shortfall -> Risky PO -> Self-Approval Blocked -> Owner Approval -> Damaged/Late GRN -> Quality Alert & Analytics")
    void shortfallToRiskyPoApprovalGrnReliabilityAndTraceability() {
        ProductResponse bat = productService.createProduct(new CreateProductRequest(
                "E2E-BAT-01", "Victory English Willow Bat", "SG", "Cricket", "SH", "PCS",
                8, 10, 20, new BigDecimal("1000.00"), new BigDecimal("1500.00")), ownerId);

        VendorResponse riskyVendor = vendorService.createVendor(new CreateVendorRequest(
                "Apex Bat Suppliers", "09AABCA9999M1Z5", "Vikram", "9811012345",
                "apex@suppliers.in", "Net 15 Days"), ownerId);
        quoteService.upsertQuote(new UpsertVendorQuoteRequest(
                riskyVendor.getVendorId(), bat.getProductId(), new BigDecimal("1000.00"), 3), clerkId);

        // Seed one historical PO and receive it late with high damage so v_vendor_reliability classifies vendor HIGH_RISK
        PurchaseOrder seedPo = purchaseOrderDao.create(new PurchaseOrder(
                null, "PO-HIST-001", riskyVendor.getVendorId(), clerkId, ownerId,
                PurchaseOrderStatus.APPROVED, new BigDecimal("10000.00"), LocalDate.now().minusDays(2),
                false, null, OffsetDateTime.now(),
                List.of(new PurchaseOrderItem(
                        null, null, bat.getProductId(), 10, new BigDecimal("1000.00"),
                        new BigDecimal("1000.00"), null))));
        procurementService.receivePurchaseOrder(seedPo.getPoId(), new ReceivePurchaseOrderRequest(
                "GRN-HIST-001", "https://vse.in/docs/grn-hist-001.pdf", LocalDate.now(), "Historical defective shipment",
                List.of(new ReceivePurchaseOrderItemRequest(
                        seedPo.getItems().get(0).getPoItemId(), 10, 2, GoodsReceiptIssueTag.DEFECTIVE))),
                storekeeperId);

        // Product stock is now 8 + 8 = 16 (< reorderPoint 20), vendor is HIGH_RISK
        List<ShortfallItemDto> shortfalls = shortfallService.getShortfallsWithVendorComparison();
        assertEquals(1, shortfalls.size());
        assertEquals(1, shortfalls.get(0).getVendorOptions().size());
        assertEquals(ReliabilityStatus.HIGH_RISK, shortfalls.get(0).getVendorOptions().get(0).getReliabilityStatus());
        assertTrue(shortfalls.get(0).getVendorOptions().get(0).isRequiresOwnerApproval());

        // Clerk places PO with both HIGH_RISK vendor AND 20% price spike (1200 vs 1000 baseline)
        PurchaseOrderResponse po = procurementService.createPurchaseOrder(new CreatePurchaseOrderRequest(
                "PO-E2E-001", riskyVendor.getVendorId(), LocalDate.now().minusDays(1),
                List.of(new CreatePurchaseOrderItemRequest(
                        bat.getProductId(), 20, new BigDecimal("1200.00"), new BigDecimal("1000.00")))),
                clerkId);

        assertEquals(PurchaseOrderStatus.PENDING_APPROVAL, po.getStatus());
        assertTrue(po.isRiskyVendorOrder());

        // Verify SINGLE combined approval request using RISKY_VENDOR > PRICE_SPIKE precedence
        List<ApprovalRequestResponse> pendingPoApprovals = approvalService.getApprovals(
                ApprovalStatus.PENDING, ApprovalEntityType.PURCHASE_ORDER, po.getPoId());
        assertEquals(1, pendingPoApprovals.size());
        ApprovalRequestResponse approval = pendingPoApprovals.get(0);
        assertEquals(ApprovalTriggerReason.RISKY_VENDOR, approval.getTriggerReason());

        // L3 clerk lacks approval authority
        assertThrows(BusinessRuleException.class, () -> approvalService.processDecision(
                approval.getApprovalId(),
                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Unauthorized L3 approval attempt"),
                clerkId));

        // Owner approves PO via unified ApprovalService
        ApprovalRequestResponse approvedReq = approvalService.processDecision(
                approval.getApprovalId(),
                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Urgent stock replenishment"),
                ownerId);
        assertEquals(ApprovalStatus.APPROVED, approvedReq.getStatus());
        assertEquals(PurchaseOrderStatus.APPROVED, procurementService.getPurchaseOrderById(po.getPoId()).getStatus());

        // Storekeeper receives 20 units with 4 damaged => usableQty = 16, 1 day late
        GoodsReceiptResponse grn = procurementService.receivePurchaseOrder(po.getPoId(), new ReceivePurchaseOrderRequest(
                "GRN-E2E-001", "https://vse.in/docs/grn-e2e-001.pdf", LocalDate.now(), "Damaged carton in transit",
                List.of(new ReceivePurchaseOrderItemRequest(
                        po.getItems().get(0).getPoItemId(), 20, 4, GoodsReceiptIssueTag.BROKEN_IN_TRANSIT))),
                storekeeperId);

        assertEquals(16, grn.getItems().get(0).getUsableQty());
        assertEquals(PurchaseOrderStatus.RECEIVED, procurementService.getPurchaseOrderById(po.getPoId()).getStatus());

        ProductResponse updatedBat = productService.getProductById(bat.getProductId());
        assertEquals(32, updatedBat.getAvailableQty());

        // Verify v_vendor_reliability & financial alerts updated cleanly
        VendorReliabilityDto scorecard = shortfallService.getVendorReliabilityScorecard(riskyVendor.getVendorId());
        assertEquals(ReliabilityStatus.HIGH_RISK, scorecard.getReliabilityStatus());
        assertEquals(new BigDecimal("6800.00"), scorecard.getTotalDamageLossInr());

        List<FinancialAlertResponse> alerts = alertService.getOpenAlerts();
        assertTrue(alerts.stream().anyMatch(a -> a.getAlertType() == AlertType.PRICE_SPIKE_ALERT));
        assertTrue(alerts.stream().anyMatch(a -> a.getAlertType() == AlertType.VENDOR_QUALITY_ALERT));

        // Accountant queries Analytics Summary, SKU Traceability, and RFC-4180 CSV export
        AnalyticsSummaryDto summary = analyticsService.getAnalyticsSummary(accountantId);
        assertEquals(new BigDecimal("34000.00"), summary.getTotalCommittedVendorSpend());
        assertEquals(new BigDecimal("6800.00"), summary.getTotalDamageLossInr());
        assertEquals(new BigDecimal("32000.00"), summary.getTotalLandedValue());
        assertEquals(new BigDecimal("48000.00"), summary.getTotalCatalogValue());
        assertEquals(new BigDecimal("16000.00"), summary.getEmbeddedProfit());

        SkuTraceabilityDto trace = analyticsService.getSkuTraceability(bat.getProductId(), ownerId);
        assertEquals(2, trace.getPurchaseHistory().size());
        assertEquals(2, trace.getGoodsReceiptHistory().size());

        String csv = analyticsService.exportSkuUnitEconomicsCsv(accountantId);
        assertTrue(csv.contains("E2E-BAT-01,Victory English Willow Bat,Cricket,32,1000.00,1500.00,33.33,32000.00"));
    }

    @Test
    @DisplayName("Lifecycle 2: Excess Discount B2B Order -> Credit Limit -> Approval -> Sale Completion -> Low Stock Alert & Reprice Resolution")
    void excessDiscountB2bOrderApprovalCompletionAndPriceSpikeResolution() {
        ProductResponse football = productService.createProduct(new CreateProductRequest(
                "E2E-FB-01", "Pro Match Football", "Nivia", "Football", "Size 5", "PCS",
                25, 5, 15, new BigDecimal("800.00"), new BigDecimal("1200.00")), ownerId);

        VendorResponse vendor = vendorService.createVendor(new CreateVendorRequest(
                "Nivia Direct Distributors", "09AABCN1111M1Z1", "Karan", "9811099988",
                "nivia@dist.in", "Net 30 Days"), ownerId);

        // Trigger a PRICE_SPIKE_ALERT (1000 vs 800 baseline => +25%)
        procurementService.createPurchaseOrder(new CreatePurchaseOrderRequest(
                "PO-SPIKE-01", vendor.getVendorId(), LocalDate.now().plusDays(3),
                List.of(new CreatePurchaseOrderItemRequest(
                        football.getProductId(), 10, new BigDecimal("1000.00"), new BigDecimal("800.00")))),
                clerkId);

        List<FinancialAlertResponse> spikeAlerts = alertService.getAlerts(
                AlertStatus.OPEN, AlertType.PRICE_SPIKE_ALERT, football.getProductId(), null);
        assertEquals(1, spikeAlerts.size());

        CustomerResponse academy = customerService.createCustomer(new CreateCustomerRequest(
                CustomerType.B2B, "Capital Sports Academy", "Coach Mehta", "9811077665",
                "Delhi", "07AABCC2222K1Z4", new BigDecimal("25000.00")), ownerId);

        // Accountant creates B2B order for 15 balls at 10% discount (> 5% cap => PENDING_APPROVAL)
        // Subtotal 18000, Discount 1800, Net Payable 16200 <= 25000 credit limit
        SalesOrderResponse so = salesService.createSalesOrder(new CreateSalesOrderRequest(
                "SO-E2E-001", academy.getCustomerId(), new BigDecimal("10.00"),
                DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                List.of(new CreateSalesOrderItemRequest(
                        football.getProductId(), 15, new BigDecimal("1200.00")))),
                accountantId);

        assertEquals(SalesOrderStatus.PENDING_APPROVAL, so.getStatus());
        assertEquals(new BigDecimal("16200.00"), so.getNetPayable());

        // Second B2B order of 12000 pushes exposure to 28200 > 25000 and must fail credit limit check
        assertThrows(CreditLimitExceededException.class, () -> salesService.createSalesOrder(
                new CreateSalesOrderRequest(
                        "SO-E2E-OVER", academy.getCustomerId(), BigDecimal.ZERO,
                        DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                        List.of(new CreateSalesOrderItemRequest(
                                football.getProductId(), 10, new BigDecimal("1200.00")))),
                salesOfficerId));

        ApprovalRequestResponse salesApproval = approvalService.getApprovals(
                ApprovalStatus.PENDING, ApprovalEntityType.SALES_ORDER, so.getOrderId()).get(0);

        // L3 sales officer lacks approval authority
        assertThrows(BusinessRuleException.class, () -> approvalService.processDecision(
                salesApproval.getApprovalId(),
                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Unauthorized L3 attempt"),
                salesOfficerId));

        // L2 Accountant cannot self-approve the order they created (Maker != Checker)
        assertThrows(SelfApprovalForbiddenException.class, () -> approvalService.processDecision(
                salesApproval.getApprovalId(),
                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Maker self-approval attempt"),
                accountantId));

        // Owner approves excess discount
        approvalService.processDecision(
                salesApproval.getApprovalId(),
                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Tournament bulk discount approved"),
                ownerId);
        assertEquals(SalesOrderStatus.APPROVED, salesService.getSalesOrderById(so.getOrderId()).getStatus());

        // Complete sales order => deducts 15 from 25 => 10 (< reorderPoint 15), triggers LOW_STOCK_ALERT
        SalesOrderResponse completed = salesService.completeSalesOrder(so.getOrderId(), salesOfficerId);
        assertEquals(SalesOrderStatus.COMPLETED, completed.getStatus());
        assertEquals(10, productService.getProductById(football.getProductId()).getAvailableQty());

        List<FinancialAlertResponse> lowStockAlerts = alertService.getAlerts(
                AlertStatus.OPEN, AlertType.LOW_STOCK_ALERT, football.getProductId(), null);
        assertEquals(1, lowStockAlerts.size());

        // Owner resolves the PRICE_SPIKE_ALERT by repricing selling price to 1600.00
        FinancialAlertResponse resolvedSpike = alertService.resolveAlertWithPriceRevision(
                spikeAlerts.get(0).getAlertId(),
                new RepriceProductRequest(new BigDecimal("1600.00")),
                ownerId);
        assertEquals(AlertStatus.RESOLVED, resolvedSpike.getStatus());
        assertEquals(new BigDecimal("1600.00"),
                productService.getProductById(football.getProductId()).getSellingPrice());
        assertTrue(alertService.getAlerts(
                AlertStatus.OPEN, AlertType.PRICE_SPIKE_ALERT, football.getProductId(), null).isEmpty());

        // Final analytics verification across modules
        AnalyticsSummaryDto summary = analyticsService.getAnalyticsSummary(ownerId);
        assertEquals(new BigDecimal("1800.00"), summary.getDiscountLeakage());
        assertEquals(new BigDecimal("0.00"), summary.getTotalOpenB2bExposure());
        assertEquals(1L, summary.getLowStockProductCount());
        assertEquals(new BigDecimal("8000.00"), summary.getTotalLandedValue());
        assertEquals(new BigDecimal("16000.00"), summary.getTotalCatalogValue());
        assertEquals(new BigDecimal("50.00"), summary.getPortfolioMarginPct());

        SkuTraceabilityDto trace = analyticsService.getSkuTraceability(football.getProductId(), ownerId);
        assertEquals(1, trace.getPurchaseHistory().size());
        assertEquals(1, trace.getSalesHistory().size());
        assertTrue(trace.isLowStock());

        String csv = analyticsService.exportSkuUnitEconomicsCsv(ownerId);
        assertTrue(csv.contains("E2E-FB-01,Pro Match Football,Football,10,800.00,1600.00,50.00,8000.00"));
    }
}
