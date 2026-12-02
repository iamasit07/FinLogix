package com.finlogix.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.Role;
import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.User;
import com.finlogix.dto.ApprovalDecisionRequest;
import com.finlogix.dto.ApprovalRequestResponse;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.SelfApprovalForbiddenException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.impl.ApprovalServiceImpl;
import com.finlogix.stub.InMemoryApprovalRequestDao;
import com.finlogix.stub.InMemoryPurchaseOrderDao;
import com.finlogix.stub.InMemoryRoleDao;
import com.finlogix.stub.InMemorySalesOrderDao;
import com.finlogix.stub.InMemoryUserDao;
import com.finlogix.stub.NoOpTransactionManager;
import com.finlogix.util.PasswordHashUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ApprovalServiceTest {

    private InMemoryApprovalRequestDao approvalDao;
    private InMemoryPurchaseOrderDao poDao;
    private InMemorySalesOrderDao soDao;
    private ApprovalService approvalService;

    private UUID ownerId;
    private UUID accountantId;
    private UUID procurementClerkId;
    private UUID salesOfficerId;

    @BeforeEach
    void setUp() {
        InMemoryRoleDao roleDao = new InMemoryRoleDao();
        InMemoryUserDao userDao = new InMemoryUserDao(roleDao);
        approvalDao = new InMemoryApprovalRequestDao();
        poDao = new InMemoryPurchaseOrderDao();
        soDao = new InMemorySalesOrderDao();
        approvalService = new ApprovalServiceImpl(approvalDao, poDao, soDao, userDao, new NoOpTransactionManager());

        ownerId = createUser(userDao, roleDao, "owner@vse.in", "9811045201", RoleCode.ROLE_SHOP_OWNER);
        accountantId = createUser(userDao, roleDao, "acct@vse.in", "9811045202", RoleCode.ROLE_ACCOUNTANT);
        procurementClerkId = createUser(userDao, roleDao, "proc@vse.in", "9811045204", RoleCode.ROLE_PROCUREMENT_CLERK);
        salesOfficerId = createUser(userDao, roleDao, "sales@vse.in", "9811045205", RoleCode.ROLE_SALES_OFFICER);
    }

    private UUID createUser(InMemoryUserDao userDao, InMemoryRoleDao roleDao, String email, String phone,
            RoleCode code) {
        Role role = roleDao.findByCode(code).orElseThrow();
        User u = new User();
        u.setFullName(code.getDisplayName());
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(PasswordHashUtils.hashSha256("Pass@123"));
        u.setStatus(UserStatus.ACTIVE);
        return userDao.create(u, List.of(role.getRoleId())).getUserId();
    }

    private ApprovalRequest seedPoApproval(UUID requestedBy) {
        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-APP-" + UUID.randomUUID().toString().substring(0, 6));
        po.setVendorId(UUID.randomUUID());
        po.setCreatedBy(requestedBy);
        po.setStatus(PurchaseOrderStatus.PENDING_APPROVAL);
        po.setTotalAmount(new BigDecimal("60000.00"));
        po.setExpectedDeliveryDate(LocalDate.now().plusDays(3));
        PurchaseOrder createdPo = poDao.create(po);

        ApprovalRequest req = new ApprovalRequest();
        req.setEntityType(ApprovalEntityType.PURCHASE_ORDER);
        req.setEntityId(createdPo.getPoId());
        req.setDisplayRef(createdPo.getPoNumber());
        req.setTriggerReason(ApprovalTriggerReason.PO_LIMIT_EXCEEDED);
        req.setThresholdText("> 50000.00 Limit");
        req.setAmountValue(createdPo.getTotalAmount());
        req.setRequestedBy(requestedBy);
        req.setStatus(ApprovalStatus.PENDING);
        return approvalDao.create(req);
    }

    private ApprovalRequest seedSoApproval(UUID requestedBy) {
        SalesOrder so = new SalesOrder();
        so.setOrderNumber("SO-APP-" + UUID.randomUUID().toString().substring(0, 6));
        so.setCustomerId(UUID.randomUUID());
        so.setCreatedBy(requestedBy);
        so.setMaterialSubtotal(new BigDecimal("20000.00"));
        so.setDiscountPct(new BigDecimal("10.00"));
        so.setDiscountAmount(new BigDecimal("2000.00"));
        so.setDeliveryMode(DeliveryMode.SHOP_PICKUP);
        so.setDeliveryCharge(BigDecimal.ZERO);
        so.setStatus(SalesOrderStatus.PENDING_APPROVAL);
        SalesOrder createdSo = soDao.create(so);

        ApprovalRequest req = new ApprovalRequest();
        req.setEntityType(ApprovalEntityType.SALES_ORDER);
        req.setEntityId(createdSo.getOrderId());
        req.setDisplayRef(createdSo.getOrderNumber());
        req.setTriggerReason(ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED);
        req.setThresholdText("Discount 10.00% > 5.00% Max Cap");
        req.setAmountValue(createdSo.getNetPayable());
        req.setRequestedBy(requestedBy);
        req.setStatus(ApprovalStatus.PENDING);
        return approvalDao.create(req);
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void approvesAndRejectsBothPurchaseOrdersAndSalesOrdersAcrossQueue() {
            ApprovalRequest poReq = seedPoApproval(procurementClerkId);
            ApprovalRequest soReq = seedSoApproval(salesOfficerId);

            assertEquals(2, approvalService.getPendingApprovals().size());
            assertEquals(1,
                    approvalService.getApprovals(ApprovalStatus.PENDING, ApprovalEntityType.SALES_ORDER, null).size());

            ApprovalRequestResponse approvedPo = approvalService.processDecision(poReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "OK"), ownerId);
            assertEquals(ApprovalStatus.APPROVED, approvedPo.getStatus());
            assertEquals(ownerId, approvedPo.getReviewedBy());
            assertNotNull(approvedPo.getReviewedAt());
            PurchaseOrder linkedPo = poDao.findById(poReq.getEntityId()).orElseThrow();
            assertEquals(PurchaseOrderStatus.APPROVED, linkedPo.getStatus());
            assertEquals(ownerId, linkedPo.getApprovedBy());

            ApprovalRequestResponse rejectedSo = approvalService.processDecision(soReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.REJECTED, "Too high"), accountantId);
            assertEquals(ApprovalStatus.REJECTED, rejectedSo.getStatus());
            SalesOrder linkedSo = soDao.findById(soReq.getEntityId()).orElseThrow();
            assertEquals(SalesOrderStatus.REJECTED, linkedSo.getStatus());
            assertNull(linkedSo.getApprovedBy());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void enforcesStrictMakerCheckerEvenForL1OwnerOnApproveAndReject() {
            ApprovalRequest ownerPoReq = seedPoApproval(ownerId);
            ApprovalRequest ownerSoReq = seedSoApproval(ownerId);

            assertThrows(SelfApprovalForbiddenException.class,
                    () -> approvalService.processDecision(ownerPoReq.getApprovalId(),
                            new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Self"), ownerId));
            assertThrows(SelfApprovalForbiddenException.class,
                    () -> approvalService.processDecision(ownerSoReq.getApprovalId(),
                            new ApprovalDecisionRequest(ApprovalStatus.REJECTED, "Self"), ownerId));
        }

        @Test
        void rejectsDoubleReviewInvalidDecisionMissingRequestAndL3Reviewer() {
            ApprovalRequest poReq = seedPoApproval(procurementClerkId);

            assertThrows(ValidationException.class, () -> approvalService.processDecision(poReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.PENDING, "Bad"), ownerId));
            assertThrows(BusinessRuleException.class, () -> approvalService.processDecision(poReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "L3"), salesOfficerId));
            assertThrows(ResourceNotFoundException.class, () -> approvalService.processDecision(UUID.randomUUID(),
                    new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Missing"), ownerId));

            approvalService.processDecision(poReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "First"), ownerId);

            assertThrows(InvalidStateTransitionException.class,
                    () -> approvalService.processDecision(poReq.getApprovalId(),
                            new ApprovalDecisionRequest(ApprovalStatus.REJECTED, "Second"), accountantId));
        }
    }
}
