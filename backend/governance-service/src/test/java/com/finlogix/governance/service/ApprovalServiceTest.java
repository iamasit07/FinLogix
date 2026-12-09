package com.finlogix.governance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.governance.client.ProcurementClient;
import com.finlogix.governance.client.SalesClient;
import com.finlogix.governance.dto.ApprovalDecisionRequest;
import com.finlogix.governance.dto.ApprovalRequestResponse;
import com.finlogix.governance.entity.ApprovalRequestEntity;
import com.finlogix.governance.repository.ApprovalRequestRepository;
import com.finlogix.governance.service.impl.ApprovalServiceImpl;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApprovalServiceTest {

    @Mock
    private ApprovalRequestRepository approvalRequestRepository;

    @Mock
    private ProcurementClient procurementClient;

    @Mock
    private SalesClient salesClient;

    private ApprovalService approvalService;

    private UUID ownerId;
    private UUID accountantId;
    private UUID procClerkId;
    private UUID salesOfficerId;

    private ActorContext ownerActor;
    private ActorContext accountantActor;
    private ActorContext salesActor;

    @BeforeEach
    void setUp() {
        approvalService = new ApprovalServiceImpl(approvalRequestRepository, procurementClient, salesClient);

        ownerId = UUID.randomUUID();
        accountantId = UUID.randomUUID();
        procClerkId = UUID.randomUUID();
        salesOfficerId = UUID.randomUUID();

        ownerActor = new ActorContext(ownerId, "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        accountantActor = new ActorContext(accountantId, "acct@victorysports.in", Set.of(RoleCode.ROLE_ACCOUNTANT));
        salesActor = new ActorContext(salesOfficerId, "sales@victorysports.in", Set.of(RoleCode.ROLE_SALES_OFFICER));

        lenient().when(approvalRequestRepository.saveAndFlush(any(ApprovalRequestEntity.class))).thenAnswer(inv -> {
            ApprovalRequestEntity entity = inv.getArgument(0);
            if (entity.getApprovalId() == null) {
                entity.setApprovalId(UUID.randomUUID());
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(OffsetDateTime.now());
            }
            return entity;
        });
    }

    private static ApprovalRequestEntity pendingApproval(ApprovalEntityType type, UUID requestedBy) {
        ApprovalRequestEntity entity = new ApprovalRequestEntity();
        entity.setApprovalId(UUID.randomUUID());
        entity.setEntityType(type);
        entity.setEntityId(UUID.randomUUID());
        entity.setDisplayRef(type == ApprovalEntityType.PURCHASE_ORDER ? "PO-2026-001" : "SO-2026-101");
        entity.setTriggerReason(type == ApprovalEntityType.PURCHASE_ORDER
                ? ApprovalTriggerReason.PO_LIMIT_EXCEEDED
                : ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED);
        entity.setThresholdText("Threshold exceeded");
        entity.setAmountValue(new BigDecimal("60000.00"));
        entity.setRequestedBy(requestedBy);
        entity.setStatus(ApprovalStatus.PENDING);
        entity.setCreatedAt(OffsetDateTime.now());
        return entity;
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void approvesAndRejectsPurchaseOrdersAndSalesOrdersWithDownstreamCascades() {
            ApprovalRequestEntity poReq = pendingApproval(ApprovalEntityType.PURCHASE_ORDER, procClerkId);
            ApprovalRequestEntity soReq = pendingApproval(ApprovalEntityType.SALES_ORDER, salesOfficerId);

            when(approvalRequestRepository.findByStatusOrderByCreatedAtAsc(ApprovalStatus.PENDING))
                    .thenReturn(List.of(poReq, soReq));
            assertEquals(2, approvalService.getPendingApprovals().size());

            when(approvalRequestRepository.findByIdForUpdate(poReq.getApprovalId())).thenReturn(Optional.of(poReq));
            when(procurementClient.applyDecision(eq(poReq.getEntityId()), any(InternalOrderDecisionRequest.class)))
                    .thenReturn(new InternalOrderDecisionResponse(ApprovalEntityType.PURCHASE_ORDER,
                            poReq.getEntityId(), poReq.getDisplayRef(), "APPROVED", ownerId));

            ApprovalRequestResponse approvedPo = approvalService.processDecision(poReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "OK"), ownerActor);
            assertEquals(ApprovalStatus.APPROVED, approvedPo.status());
            assertEquals(ownerId, approvedPo.reviewedBy());
            assertNotNull(approvedPo.reviewedAt());
            verify(procurementClient).applyDecision(poReq.getEntityId(),
                    new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, ownerId, "OK"));

            when(approvalRequestRepository.findByIdForUpdate(soReq.getApprovalId())).thenReturn(Optional.of(soReq));
            when(salesClient.applyDecision(eq(soReq.getEntityId()), any(InternalOrderDecisionRequest.class)))
                    .thenReturn(new InternalOrderDecisionResponse(ApprovalEntityType.SALES_ORDER,
                            soReq.getEntityId(), soReq.getDisplayRef(), "REJECTED", null));

            ApprovalRequestResponse rejectedSo = approvalService.processDecision(soReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.REJECTED, "Too high"), accountantActor);
            assertEquals(ApprovalStatus.REJECTED, rejectedSo.status());
            assertEquals(accountantId, rejectedSo.reviewedBy());
            verify(salesClient).applyDecision(soReq.getEntityId(),
                    new InternalOrderDecisionRequest(ApprovalStatus.REJECTED, accountantId, "Too high"));

            InternalApprovalResponse created = approvalService.createApproval(new InternalCreateApprovalRequest(
                    ApprovalEntityType.PURCHASE_ORDER, UUID.randomUUID(), "PO-NEW", ApprovalTriggerReason.RISKY_VENDOR,
                    "HIGH_RISK Vendor", new BigDecimal("25000.00"), procClerkId));
            assertEquals(ApprovalStatus.PENDING, created.status());
            assertNotNull(created.approvalId());
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void enforcesStrictMakerCheckerOnBothApproveAndRejectEvenForShopOwner() {
            ApprovalRequestEntity ownerPoReq = pendingApproval(ApprovalEntityType.PURCHASE_ORDER, ownerId);
            ApprovalRequestEntity ownerSoReq = pendingApproval(ApprovalEntityType.SALES_ORDER, ownerId);

            when(approvalRequestRepository.findByIdForUpdate(ownerPoReq.getApprovalId()))
                    .thenReturn(Optional.of(ownerPoReq));
            when(approvalRequestRepository.findByIdForUpdate(ownerSoReq.getApprovalId()))
                    .thenReturn(Optional.of(ownerSoReq));

            assertThrows(SelfApprovalForbiddenException.class, () -> approvalService.processDecision(
                    ownerPoReq.getApprovalId(), new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Self"),
                    ownerActor));
            assertThrows(SelfApprovalForbiddenException.class, () -> approvalService.processDecision(
                    ownerSoReq.getApprovalId(), new ApprovalDecisionRequest(ApprovalStatus.REJECTED, "Self"),
                    ownerActor));

            verify(procurementClient, never()).applyDecision(any(), any());
            verify(salesClient, never()).applyDecision(any(), any());
        }

        @Test
        void rejectsDoubleReviewInvalidDecisionMissingRequestAndL3Reviewer() {
            ApprovalRequestEntity poReq = pendingApproval(ApprovalEntityType.PURCHASE_ORDER, procClerkId);
            when(approvalRequestRepository.findByIdForUpdate(poReq.getApprovalId())).thenReturn(Optional.of(poReq));

            assertThrows(ValidationException.class, () -> approvalService.processDecision(poReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.PENDING, "Bad"), ownerActor));
            assertThrows(ForbiddenException.class, () -> approvalService.processDecision(poReq.getApprovalId(),
                    new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "L3"), salesActor));

            UUID missingId = UUID.randomUUID();
            when(approvalRequestRepository.findByIdForUpdate(missingId)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class, () -> approvalService.processDecision(missingId,
                    new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Missing"), ownerActor));

            poReq.setStatus(ApprovalStatus.APPROVED);
            assertThrows(InvalidStateTransitionException.class, () -> approvalService.processDecision(
                    poReq.getApprovalId(), new ApprovalDecisionRequest(ApprovalStatus.REJECTED, "Second"),
                    accountantActor));
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void cancelsPendingApprovalsByEntityWithNullReviewerAndSuppliedReason() {
            UUID poId = UUID.randomUUID();
            ApprovalRequestEntity pending = pendingApproval(ApprovalEntityType.PURCHASE_ORDER, procClerkId);
            pending.setEntityId(poId);

            when(approvalRequestRepository.findByEntityTypeAndEntityIdAndStatus(ApprovalEntityType.PURCHASE_ORDER,
                    poId, ApprovalStatus.PENDING)).thenReturn(List.of(pending));

            int count = approvalService.cancelPendingByEntity(new InternalCancelApprovalsRequest(
                    ApprovalEntityType.PURCHASE_ORDER, poId, "PO Cancelled: Supplier stockout"));

            assertEquals(1, count);
            assertEquals(ApprovalStatus.REJECTED, pending.getStatus());
            assertNull(pending.getReviewedBy());
            assertEquals("PO Cancelled: Supplier stockout", pending.getRemarks());
            assertNotNull(pending.getReviewedAt());
            verify(approvalRequestRepository).saveAllAndFlush(List.of(pending));

            UUID noPendingId = UUID.randomUUID();
            when(approvalRequestRepository.findByEntityTypeAndEntityIdAndStatus(ApprovalEntityType.SALES_ORDER,
                    noPendingId, ApprovalStatus.PENDING)).thenReturn(List.of());
            assertEquals(0, approvalService.cancelPendingByEntity(new InternalCancelApprovalsRequest(
                    ApprovalEntityType.SALES_ORDER, noPendingId, "SO Cancelled")));
        }
    }
}
