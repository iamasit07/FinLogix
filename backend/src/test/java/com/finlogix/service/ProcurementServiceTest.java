package com.finlogix.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.beans.Product;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.beans.Role;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.beans.User;
import com.finlogix.beans.Vendor;
import com.finlogix.config.DatabaseConfig;
import com.finlogix.config.TransactionManager;
import com.finlogix.dto.CancelPurchaseOrderRequest;
import com.finlogix.dto.CreatePurchaseOrderItemRequest;
import com.finlogix.dto.CreatePurchaseOrderRequest;
import com.finlogix.dto.GoodsReceiptResponse;
import com.finlogix.dto.PoDecisionRequest;
import com.finlogix.dto.PurchaseOrderResponse;
import com.finlogix.dto.ReceivePurchaseOrderItemRequest;
import com.finlogix.dto.ReceivePurchaseOrderRequest;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.SelfApprovalForbiddenException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.ProcurementServiceImpl;
import com.finlogix.stub.InMemoryApprovalRequestDao;
import com.finlogix.stub.InMemoryFinancialAlertDao;
import com.finlogix.stub.InMemoryGoodsReceiptDao;
import com.finlogix.stub.InMemoryProductDao;
import com.finlogix.stub.InMemoryPurchaseOrderDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemoryShopPolicyDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.InMemoryVendorDao;
import com.finlogix.stub.InMemoryVendorProductQuoteDao;
import com.finlogix.stub.InMemoryVendorReliabilityDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ProcurementServiceTest {

    private InMemoryUserDao userDao;
    private InMemoryVendorDao vendorDao;
    private InMemoryProductDao productDao;
    private InMemoryShopPolicyDao policyDao;
    private InMemoryPurchaseOrderDao poDao;
    private InMemoryGoodsReceiptDao grDao;
    private InMemoryApprovalRequestDao approvalDao;
    private InMemoryFinancialAlertDao alertDao;
    private InMemoryVendorReliabilityDao reliabilityDao;
    private ProcurementService procurementService;

    private UUID ownerId;
    private UUID accountantId;
    private UUID procurementClerkId;
    private UUID storekeeperId;
    private UUID salesOfficerId;
    private Vendor cleanVendor;
    private Product batProduct;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        userDao = new InMemoryUserDao(roleDao);
        vendorDao = new InMemoryVendorDao();
        productDao = new InMemoryProductDao();
        policyDao = new InMemoryShopPolicyDao();
        poDao = new InMemoryPurchaseOrderDao();
        grDao = new InMemoryGoodsReceiptDao();
        approvalDao = new InMemoryApprovalRequestDao();
        alertDao = new InMemoryFinancialAlertDao();
        InMemoryVendorProductQuoteDao quoteDao = new InMemoryVendorProductQuoteDao(vendorDao, productDao);
        reliabilityDao = new InMemoryVendorReliabilityDao(vendorDao, policyDao, poDao, grDao, quoteDao, productDao);

        procurementService = new ProcurementServiceImpl(poDao, grDao, vendorDao, productDao, policyDao, reliabilityDao,
                approvalDao, alertDao, userDao, new NoOpTransactionManager());

        ownerId = createUser(roleDao, "owner@vse.in", "9811045201", RoleCode.ROLE_SHOP_OWNER);
        accountantId = createUser(roleDao, "acct@vse.in", "9811045202", RoleCode.ROLE_ACCOUNTANT);
        storekeeperId = createUser(roleDao, "store@vse.in", "9811045203", RoleCode.ROLE_STOREKEEPER);
        procurementClerkId = createUser(roleDao, "proc@vse.in", "9811045204", RoleCode.ROLE_PROCUREMENT_CLERK);
        salesOfficerId = createUser(roleDao, "sales@vse.in", "9811045205", RoleCode.ROLE_SALES_OFFICER);

        policyDao.save(new ShopPolicy(UUID.randomUUID(), true, "Victory Sports Emporium", "09AABCV4821M1Z5", "Meerut",
                "INR", new BigDecimal("50000.00"), new BigDecimal("5.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"), ownerId,
                OffsetDateTime.now()));

        cleanVendor = vendorDao.create(new Vendor(null, "SG Sports India", "09AABCS1234K1Z5", "Amit", "9811055501",
                null, "Net 15 Days", true, null));
        batProduct = productDao.create(new Product(null, "SPT-BAT-KW01", "Kashmir Willow Bat", "SG", "Cricket", "SH",
                "PCS", 10, 15, 30, new BigDecimal("1000.00"), new BigDecimal("2000.00"), 0L, true, null));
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

    private Vendor seedHighRiskVendor() {
        Vendor risky = vendorDao.create(new Vendor(null, "Risky Supplier", "09AABCR9999K1Z5", "Bob", "9811055599", null,
                "Net 15 Days", true, null));
        PurchaseOrderItem poItem = new PurchaseOrderItem();
        poItem.setProductId(batProduct.getProductId());
        poItem.setOrderedQty(100);
        poItem.setUnitPrice(new BigDecimal("1000.00"));
        poItem.setBaselinePrice(new BigDecimal("1000.00"));

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-HIST-RISK");
        po.setVendorId(risky.getVendorId());
        po.setCreatedBy(procurementClerkId);
        po.setStatus(PurchaseOrderStatus.RECEIVED);
        po.setTotalAmount(new BigDecimal("100000.00"));
        po.setExpectedDeliveryDate(LocalDate.now().minusDays(4));
        po.setItems(List.of(poItem));
        PurchaseOrder createdPo = poDao.create(po);

        GoodsReceiptItem grItem = new GoodsReceiptItem();
        grItem.setPoItemId(createdPo.getItems().get(0).getPoItemId());
        grItem.setReceivedQty(100);
        grItem.setDamagedQty(15); // 15% defect (> 5%)
        grItem.setIssueTag(GoodsReceiptIssueTag.DEFECTIVE);

        GoodsReceipt gr = new GoodsReceipt();
        gr.setPoId(createdPo.getPoId());
        gr.setReceivedBy(storekeeperId);
        gr.setReceiptRefNumber("GRN-HIST-RISK");
        gr.setDocumentUrl("https://docs.vse.in/grn/hist.pdf");
        gr.setActualReceivedDate(LocalDate.now());
        gr.setDelayDays(4);
        gr.setItems(List.of(grItem));
        grDao.create(gr);
        return risky;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void autoApprovesCleanPoWithNullApprovedByAndReceivesUsableStock() {
            // total = 20 * 1050 = 21000 <= 50000, spike = 5% <= 10%, NEW_VENDOR !=
            // HIGH_RISK
            PurchaseOrderResponse po = procurementService.createPurchaseOrder(
                    new CreatePurchaseOrderRequest(null, cleanVendor.getVendorId(), LocalDate.now().plusDays(3),
                            List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 20,
                                    new BigDecimal("1050.00"), null))),
                    procurementClerkId);

            assertTrue(po.getPoNumber().startsWith("PO-"));
            assertEquals(PurchaseOrderStatus.APPROVED, po.getStatus());
            assertNull(po.getApprovedBy());
            assertFalse(po.isRiskyVendorOrder());
            assertEquals(new BigDecimal("21000.00"), po.getTotalAmount());
            assertTrue(approvalDao.findByEntity(ApprovalEntityType.PURCHASE_ORDER, po.getPoId()).isEmpty());
            assertTrue(alertDao.findByStatus(AlertStatus.OPEN).isEmpty());

            // Storekeeper receives 20 units with 4 damaged -> only 16 usable added (10 + 16
            // = 26)
            GoodsReceiptResponse grn = procurementService.receivePurchaseOrder(po.getPoId(),
                    new ReceivePurchaseOrderRequest("GRN-2026-001", "https://docs.vse.in/grn/001.pdf",
                            LocalDate.now().plusDays(5), // 2 days late
                            "Broken bats",
                            List.of(new ReceivePurchaseOrderItemRequest(po.getItems().get(0).getPoItemId(), 20, 4,
                                    GoodsReceiptIssueTag.BROKEN_IN_TRANSIT))),
                    storekeeperId);

            assertEquals(2, grn.getDelayDays());
            assertEquals(16, grn.getItems().get(0).getUsableQty());
            assertEquals(26, productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty());
            assertEquals(PurchaseOrderStatus.RECEIVED,
                    procurementService.getPurchaseOrderById(po.getPoId()).getStatus());

            List<FinancialAlert> alerts = alertDao.findByReferenceId(grn.getReceiptId());
            assertEquals(1, alerts.size());
            assertEquals(AlertType.VENDOR_QUALITY_ALERT, alerts.get(0).getAlertType());
        }

        @Test
        void evaluatesSingleGuardrailsAndCombinedPrecedenceWithSingleApprovalRequest() {
            // 1) PO_LIMIT_EXCEEDED only
            PurchaseOrderResponse limitPo = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-LIMIT-1", cleanVendor.getVendorId(),
                                    LocalDate.now().plusDays(2),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 60,
                                            new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);
            assertEquals(PurchaseOrderStatus.PENDING_APPROVAL, limitPo.getStatus());
            List<ApprovalRequest> limitApprovals = approvalDao.findByEntity(ApprovalEntityType.PURCHASE_ORDER,
                    limitPo.getPoId());
            assertEquals(1, limitApprovals.size());
            assertEquals(ApprovalTriggerReason.PO_LIMIT_EXCEEDED, limitApprovals.get(0).getTriggerReason());

            // 2) PRICE_SPIKE only (baseline 1000 -> 1200 = +20% > 10%, total 12000 <=
            // 50000)
            PurchaseOrderResponse spikePo = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-SPIKE-1", cleanVendor.getVendorId(),
                                    LocalDate.now().plusDays(2),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 10,
                                            new BigDecimal("1200.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);
            List<ApprovalRequest> spikeApprovals = approvalDao.findByEntity(ApprovalEntityType.PURCHASE_ORDER,
                    spikePo.getPoId());
            assertEquals(1, spikeApprovals.size());
            assertEquals(ApprovalTriggerReason.PRICE_SPIKE, spikeApprovals.get(0).getTriggerReason());
            assertEquals(1, alertDao.findByReferenceId(spikePo.getPoId()).size());

            // 3) All 3 guardrails tripped -> RISKY_VENDOR > PRICE_SPIKE >
            // PO_LIMIT_EXCEEDED, single approval with " & "
            Vendor riskyVendor = seedHighRiskVendor();
            PurchaseOrderResponse triplePo = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-TRIPLE-1", riskyVendor.getVendorId(),
                                    LocalDate.now().plusDays(2),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 50,
                                            new BigDecimal("1250.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);

            assertTrue(triplePo.isRiskyVendorOrder());
            List<ApprovalRequest> tripleApprovals = approvalDao.findByEntity(ApprovalEntityType.PURCHASE_ORDER,
                    triplePo.getPoId());
            assertEquals(1, tripleApprovals.size());
            ApprovalRequest singleApproval = tripleApprovals.get(0);
            assertEquals(ApprovalTriggerReason.RISKY_VENDOR, singleApproval.getTriggerReason());
            assertTrue(singleApproval.getThresholdText().contains("HIGH_RISK Vendor"));
            assertTrue(singleApproval.getThresholdText().contains(" & "));
            assertTrue(singleApproval.getThresholdText().contains("Price Spike"));
            assertTrue(singleApproval.getThresholdText().contains("Limit"));

            // Owner approves PO (Maker != Checker)
            PurchaseOrderResponse approved = procurementService.approvePurchaseOrder(triplePo.getPoId(),
                    new PoDecisionRequest("Approved for urgent stock"), ownerId);
            assertEquals(PurchaseOrderStatus.APPROVED, approved.getStatus());
            assertEquals(ownerId, approved.getApprovedBy());
            assertEquals(ApprovalStatus.APPROVED,
                    approvalDao.findById(singleApproval.getApprovalId()).orElseThrow().getStatus());
        }

        @Test
        void cancelsPendingPoAndCascadesRejectionToPendingApproval() {
            PurchaseOrderResponse po = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-CANCEL-1", cleanVendor.getVendorId(),
                                    LocalDate.now().plusDays(3),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 60,
                                            new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);

            PurchaseOrderResponse cancelled = procurementService.cancelPurchaseOrder(po.getPoId(),
                    new CancelPurchaseOrderRequest("Vendor closed"), procurementClerkId);
            assertEquals(PurchaseOrderStatus.CANCELLED, cancelled.getStatus());
            assertEquals("Vendor closed", cancelled.getCancelReason());

            ApprovalRequest approval = approvalDao.findByEntity(ApprovalEntityType.PURCHASE_ORDER, po.getPoId()).get(0);
            assertEquals(ApprovalStatus.REJECTED, approval.getStatus());
            assertEquals("PO Cancelled: Vendor closed", approval.getRemarks());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void enforcesMakerCheckerOnApproveAndRejectAndRbacPermissions() {
            PurchaseOrderResponse po = procurementService.createPurchaseOrder(
                    new CreatePurchaseOrderRequest("PO-MC-1", cleanVendor.getVendorId(), LocalDate.now().plusDays(2),
                            List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 60,
                                    new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                    ownerId);

            // Creator (ownerId) cannot approve or reject their own PO
            assertThrows(SelfApprovalForbiddenException.class, () -> procurementService
                    .approvePurchaseOrder(po.getPoId(), new PoDecisionRequest("Self"), ownerId));
            assertThrows(SelfApprovalForbiddenException.class,
                    () -> procurementService.rejectPurchaseOrder(po.getPoId(), new PoDecisionRequest("Self"), ownerId));

            // L3 roles cannot approve/reject
            assertThrows(BusinessRuleException.class, () -> procurementService.approvePurchaseOrder(po.getPoId(),
                    new PoDecisionRequest("No auth"), procurementClerkId));
            // L3 sales officer cannot create PO
            assertThrows(BusinessRuleException.class,
                    () -> procurementService.createPurchaseOrder(new CreatePurchaseOrderRequest("PO-NO",
                            cleanVendor.getVendorId(), LocalDate.now().plusDays(1),
                            List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 5, BigDecimal.TEN,
                                    BigDecimal.TEN))),
                            salesOfficerId));
            // Procurement clerk cannot receive GRN (Storekeeper or Owner only)
            PurchaseOrderResponse approvedByAcct = procurementService.approvePurchaseOrder(po.getPoId(),
                    new PoDecisionRequest("Acct ok"), accountantId);
            assertThrows(BusinessRuleException.class, () -> procurementService.receivePurchaseOrder(
                    approvedByAcct.getPoId(),
                    new ReceivePurchaseOrderRequest("GRN-NO", "https://docs.vse.in/g.pdf", LocalDate.now(), null,
                            List.of(new ReceivePurchaseOrderItemRequest(approvedByAcct.getItems().get(0).getPoItemId(),
                                    60, 0, GoodsReceiptIssueTag.NONE))),
                    procurementClerkId));
        }

        @Test
        void rejectsIllegalStateTransitionsInvalidCancelReasonAndInvalidGrnQuantities() {
            PurchaseOrderResponse pendingPo = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-STATE-1", cleanVendor.getVendorId(),
                                    LocalDate.now().plusDays(2),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 60,
                                            new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);

            // Cannot receive PENDING_APPROVAL PO
            assertThrows(InvalidStateTransitionException.class,
                    () -> procurementService.receivePurchaseOrder(pendingPo.getPoId(),
                            new ReceivePurchaseOrderRequest("GRN-1", "https://docs.vse.in/g.pdf", LocalDate.now(), null,
                                    List.of(new ReceivePurchaseOrderItemRequest(
                                            pendingPo.getItems().get(0).getPoItemId(), 60, 0,
                                            GoodsReceiptIssueTag.NONE))),
                            storekeeperId));

            // Cannot cancel without reason
            assertThrows(ValidationException.class, () -> procurementService.cancelPurchaseOrder(pendingPo.getPoId(),
                    new CancelPurchaseOrderRequest("   "), procurementClerkId));

            // Reject PO, then reject cancelling or receiving it
            procurementService.rejectPurchaseOrder(pendingPo.getPoId(), new PoDecisionRequest("Too pricey"), ownerId);
            assertThrows(InvalidStateTransitionException.class,
                    () -> procurementService.cancelPurchaseOrder(pendingPo.getPoId(),
                            new CancelPurchaseOrderRequest("Cancel"), procurementClerkId));

            // Approved PO: damaged > received rejected
            PurchaseOrderResponse approvedPo = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-GRN-BAD", cleanVendor.getVendorId(),
                                    LocalDate.now().plusDays(2),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 5,
                                            new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);

            assertThrows(ValidationException.class, () -> procurementService.receivePurchaseOrder(approvedPo.getPoId(),
                    new ReceivePurchaseOrderRequest("GRN-BAD", "https://docs.vse.in/g.pdf", LocalDate.now(), null,
                            List.of(new ReceivePurchaseOrderItemRequest(approvedPo.getItems().get(0).getPoItemId(), 4,
                                    5, GoodsReceiptIssueTag.DEFECTIVE))),
                    storekeeperId));
        }

        @Test
        void rollsBackTransactionAndStockOnMidGrnFailure() {
            PurchaseOrderResponse po = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-RB-1", cleanVendor.getVendorId(),
                                    LocalDate.now().plusDays(2),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 5,
                                            new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);

            AtomicInteger commitCount = new AtomicInteger();
            AtomicInteger rollbackCount = new AtomicInteger();
            AtomicBoolean autoCommit = new AtomicBoolean(true);

            DatabaseConfig recordingConfig = new DatabaseConfig("jdbc:postgresql://localhost:5432/unused", "u", "p") {
                @Override
                public Connection openConnection() {
                    return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                            new Class<?>[]{Connection.class}, (proxy, method, args) -> switch (method.getName()) {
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
                            });
                }
            };

            ProcurementService txService = new ProcurementServiceImpl(poDao, grDao, vendorDao, productDao, policyDao,
                    reliabilityDao, approvalDao, alertDao, userDao, new TransactionManager(recordingConfig));

            int stockBefore = productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty();
            // Invalid second poItemId causes ValidationException inside transaction before
            // stock adjustment or GRN
            // insert
            assertThrows(ValidationException.class, () -> txService.receivePurchaseOrder(po.getPoId(),
                    new ReceivePurchaseOrderRequest("GRN-RB", "https://docs.vse.in/g.pdf", LocalDate.now(), null,
                            List.of(new ReceivePurchaseOrderItemRequest(po.getItems().get(0).getPoItemId(), 5, 0,
                                    GoodsReceiptIssueTag.NONE),
                                    new ReceivePurchaseOrderItemRequest(UUID.randomUUID(), 1, 0,
                                            GoodsReceiptIssueTag.NONE))),
                    storekeeperId));

            assertEquals(0, commitCount.get());
            assertEquals(1, rollbackCount.get());
            assertEquals(stockBefore, productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty());
            assertEquals(PurchaseOrderStatus.APPROVED, poDao.findById(po.getPoId()).orElseThrow().getStatus());
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void respectsZeroPolicyLimitAndAllDamagedZeroUsableReceipt() {
            ShopPolicy policy = policyDao.findSingleton().orElseThrow();
            policy.setPoApprovalLimit(new BigDecimal("0.00"));
            policyDao.updateSingleton(policy);

            PurchaseOrderResponse po = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-ZERO-LIMIT", cleanVendor.getVendorId(),
                                    LocalDate.now().plusDays(2),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 1,
                                            new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);
            assertEquals(PurchaseOrderStatus.PENDING_APPROVAL, po.getStatus());

            procurementService.approvePurchaseOrder(po.getPoId(), new PoDecisionRequest("Approved at 0 limit"),
                    ownerId);

            // Receive all 1 unit damaged -> usable_qty = 0 -> stock stays unchanged at 10
            GoodsReceiptResponse grn = procurementService.receivePurchaseOrder(po.getPoId(),
                    new ReceivePurchaseOrderRequest("GRN-ALL-DMG", "https://docs.vse.in/g.pdf", LocalDate.now(), null,
                            List.of(new ReceivePurchaseOrderItemRequest(po.getItems().get(0).getPoItemId(), 1, 1,
                                    GoodsReceiptIssueTag.DEFECTIVE))),
                    storekeeperId);

            assertEquals(0, grn.getItems().get(0).getUsableQty());
            assertEquals(10, productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty());
            assertEquals(0, grn.getDelayDays());
        }

        @Test
        void onTimeUndamagedReceiptFromHighRiskVendorProducesZeroAlert() {
            Vendor riskyVendor = seedHighRiskVendor();
            PurchaseOrderResponse po = procurementService
                    .createPurchaseOrder(
                            new CreatePurchaseOrderRequest("PO-RISK-CLEAN", riskyVendor.getVendorId(),
                                    LocalDate.now().plusDays(3),
                                    List.of(new CreatePurchaseOrderItemRequest(batProduct.getProductId(), 10,
                                            new BigDecimal("1000.00"), new BigDecimal("1000.00")))),
                            procurementClerkId);

            assertEquals(PurchaseOrderStatus.PENDING_APPROVAL, po.getStatus());
            procurementService.approvePurchaseOrder(po.getPoId(), new PoDecisionRequest("Allow retry"), ownerId);

            // Early delivery (expected +3d, actual today) -> delay_days floored at 0,
            // damaged = 0
            GoodsReceiptResponse grn = procurementService.receivePurchaseOrder(po.getPoId(),
                    new ReceivePurchaseOrderRequest("GRN-RISK-CLEAN", "https://docs.vse.in/clean.pdf", LocalDate.now(),
                            "Clean on-time delivery",
                            List.of(new ReceivePurchaseOrderItemRequest(po.getItems().get(0).getPoItemId(), 10, 0,
                                    GoodsReceiptIssueTag.NONE))),
                    storekeeperId);

            assertEquals(0, grn.getDelayDays());
            assertEquals(20, productDao.findById(batProduct.getProductId()).orElseThrow().getAvailableQty());
            assertTrue(alertDao.findByReferenceId(grn.getReceiptId()).isEmpty());
        }
    }
}
