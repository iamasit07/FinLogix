package com.finlogix.service.impl;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.SalesOrder;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.ApprovalRequestDao;
import com.finlogix.dao.PurchaseOrderDao;
import com.finlogix.dao.SalesOrderDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.ApprovalDecisionRequest;
import com.finlogix.dto.ApprovalRequestResponse;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.SelfApprovalForbiddenException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.ApprovalService;
import com.finlogix.util.ValidationUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Constructor-injected approval queue service enforcing strict Maker != Checker
 * across both {@code PURCHASE_ORDER} and {@code SALES_ORDER} entities.
 */
public class ApprovalServiceImpl implements ApprovalService {

    private final ApprovalRequestDao approvalRequestDao;
    private final PurchaseOrderDao purchaseOrderDao;
    private final SalesOrderDao salesOrderDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public ApprovalServiceImpl(ApprovalRequestDao approvalRequestDao,
                               PurchaseOrderDao purchaseOrderDao,
                               SalesOrderDao salesOrderDao,
                               UserDao userDao,
                               TransactionManager transactionManager) {
        this.approvalRequestDao = Objects.requireNonNull(approvalRequestDao, "approvalRequestDao must not be null");
        this.purchaseOrderDao = Objects.requireNonNull(purchaseOrderDao, "purchaseOrderDao must not be null");
        this.salesOrderDao = Objects.requireNonNull(salesOrderDao, "salesOrderDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public List<ApprovalRequestResponse> getPendingApprovals() {
        return approvalRequestDao.findByStatus(ApprovalStatus.PENDING).stream()
                .map(ApprovalRequestResponse::from)
                .toList();
    }

    @Override
    public List<ApprovalRequestResponse> getApprovals(ApprovalStatus status,
                                                      ApprovalEntityType entityType,
                                                      UUID entityId) {
        return approvalRequestDao.findFiltered(status, entityType, entityId).stream()
                .map(ApprovalRequestResponse::from)
                .toList();
    }

    @Override
    public ApprovalRequestResponse processDecision(UUID approvalId,
                                                   ApprovalDecisionRequest request,
                                                   UUID reviewerUserId) {
        ValidationUtils.requireNonNull(approvalId, "approvalId");
        ValidationUtils.requireNonNull(request, "approvalDecisionRequest");
        ValidationUtils.requireNonNull(reviewerUserId, "reviewerUserId");

        ApprovalStatus decision = request.getDecision();
        if (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED) {
            throw new ValidationException("Approval decision must be APPROVED or REJECTED.");
        }
        String remarks = request.getRemarks() == null ? null : request.getRemarks().trim();

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, reviewerUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT);

            ApprovalRequest approval = approvalRequestDao.findByIdForUpdate(approvalId)
                    .orElseThrow(() -> new ResourceNotFoundException("ApprovalRequest not found: " + approvalId));

            if (approval.getStatus() != ApprovalStatus.PENDING) {
                throw new InvalidStateTransitionException(
                        "ApprovalRequest " + approvalId + " is already in status " + approval.getStatus());
            }
            if (approval.getRequestedBy().equals(reviewerUserId)) {
                throw new SelfApprovalForbiddenException(
                        "Maker != Checker violation: requester cannot approve or reject their own request.");
            }

            if (approval.getEntityType() == ApprovalEntityType.PURCHASE_ORDER) {
                cascadePurchaseOrderDecision(approval.getEntityId(), decision, reviewerUserId);
            } else if (approval.getEntityType() == ApprovalEntityType.SALES_ORDER) {
                cascadeSalesOrderDecision(approval.getEntityId(), decision, reviewerUserId);
            }

            ApprovalRequest updated = approvalRequestDao.updateDecision(
                    approvalId, decision, reviewerUserId, remarks, OffsetDateTime.now());
            return ApprovalRequestResponse.from(updated);
        });
    }

    private void cascadePurchaseOrderDecision(UUID poId, ApprovalStatus decision, UUID reviewerUserId) {
        PurchaseOrder po = purchaseOrderDao.findByIdForUpdate(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Linked PurchaseOrder not found: " + poId));
        if (po.getCreatedBy().equals(reviewerUserId)) {
            throw new SelfApprovalForbiddenException(
                    "Maker != Checker violation: PO creator cannot review their own PurchaseOrder.");
        }
        if (po.getStatus() != PurchaseOrderStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException(
                    "Linked PurchaseOrder " + po.getPoNumber() + " is not PENDING_APPROVAL (status: " + po.getStatus() + ")");
        }
        PurchaseOrderStatus nextStatus = decision == ApprovalStatus.APPROVED
                ? PurchaseOrderStatus.APPROVED
                : PurchaseOrderStatus.REJECTED;
        UUID approvedBy = decision == ApprovalStatus.APPROVED ? reviewerUserId : null;
        purchaseOrderDao.updateStatus(poId, nextStatus, approvedBy, po.getCancelReason());
    }

    private void cascadeSalesOrderDecision(UUID orderId, ApprovalStatus decision, UUID reviewerUserId) {
        SalesOrder order = salesOrderDao.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Linked SalesOrder not found: " + orderId));
        if (order.getCreatedBy().equals(reviewerUserId)) {
            throw new SelfApprovalForbiddenException(
                    "Maker != Checker violation: SO creator cannot review their own SalesOrder.");
        }
        if (order.getStatus() != SalesOrderStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException(
                    "Linked SalesOrder " + order.getOrderNumber() + " is not PENDING_APPROVAL (status: " + order.getStatus() + ")");
        }
        SalesOrderStatus nextStatus = decision == ApprovalStatus.APPROVED
                ? SalesOrderStatus.APPROVED
                : SalesOrderStatus.REJECTED;
        UUID approvedBy = decision == ApprovalStatus.APPROVED ? reviewerUserId : null;
        salesOrderDao.updateStatus(orderId, nextStatus, approvedBy);
    }
}
