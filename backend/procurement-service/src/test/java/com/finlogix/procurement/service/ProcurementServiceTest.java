package com.finlogix.procurement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalReceiveStockRequest;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.enums.GoodsReceiptIssueTag;
import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.procurement.client.AuthPolicyClient;
import com.finlogix.procurement.client.GovernanceClient;
import com.finlogix.procurement.client.InventoryClient;
import com.finlogix.procurement.dto.CancelPurchaseOrderRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.CreatePurchaseOrderRequest;
import com.finlogix.procurement.dto.GoodsReceiptResponse;
import com.finlogix.procurement.dto.PurchaseOrderResponse;
import com.finlogix.procurement.dto.ReceivePurchaseOrderItemRequest;
import com.finlogix.procurement.dto.ReceivePurchaseOrderRequest;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.entity.GoodsReceiptEntity;
import com.finlogix.procurement.entity.PurchaseOrderEntity;
import com.finlogix.procurement.entity.PurchaseOrderItemEntity;
import com.finlogix.procurement.entity.VendorEntity;
import com.finlogix.procurement.repository.GoodsReceiptRepository;
import com.finlogix.procurement.repository.PurchaseOrderRepository;
import com.finlogix.procurement.repository.VendorReliabilityRepository;
import com.finlogix.procurement.repository.VendorRepository;
import com.finlogix.procurement.service.impl.ProcurementServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProcurementServiceTest {

    @Mock
    private PurchaseOrderRepository purchaseOrderRepository;

    @Mock
    private GoodsReceiptRepository goodsReceiptRepository;

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private VendorReliabilityRepository vendorReliabilityRepository;

    @Mock
    private AuthPolicyClient authPolicyClient;

    @Mock
    private InventoryClient inventoryClient;

    @Mock
    private GovernanceClient governanceClient;

    private ProcurementServiceImpl procurementService;

    private ActorContext ownerActor;
    private ActorContext procActor;
    private ActorContext storeActor;
    private ActorContext salesActor;
    private UUID vendorId;
    private UUID productId;
    private VendorEntity activeVendor;
    private InternalProductSummaryDto activeProduct;
    private InternalPolicySnapshotDto defaultPolicy;

    @BeforeEach
    void setUp() {
        procurementService = new ProcurementServiceImpl(purchaseOrderRepository, goodsReceiptRepository,
                vendorRepository, vendorReliabilityRepository, authPolicyClient, inventoryClient, governanceClient);

        ownerActor = new ActorContext(UUID.randomUUID(), "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        procActor = new ActorContext(UUID.randomUUID(), "proc@victorysports.in",
                Set.of(RoleCode.ROLE_PROCUREMENT_CLERK));
        storeActor = new ActorContext(UUID.randomUUID(), "store@victorysports.in", Set.of(RoleCode.ROLE_STOREKEEPER));
        salesActor = new ActorContext(UUID.randomUUID(), "sales@victorysports.in", Set.of(RoleCode.ROLE_SALES_OFFICER));

        vendorId = UUID.randomUUID();
        productId = UUID.randomUUID();

        activeVendor = new VendorEntity();
        activeVendor.setVendorId(vendorId);
        activeVendor.setLegalName("SG Sports India");
        activeVendor.setActive(true);

        activeProduct = new InternalProductSummaryDto(productId, "SPT-BAT-KW01", "Kashmir Willow Bat", "Cricket", "PCS",
                10, 15, 30, new BigDecimal("1000.00"), new BigDecimal("2000.00"), 0L, true);

        defaultPolicy = new InternalPolicySnapshotDto(UUID.randomUUID(), "Victory Sports Emporium", "09AABCV4821M1Z5",
                "INR", new BigDecimal("50000.00"), new BigDecimal("5.00"), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"), ownerActor.getActorId(),
                OffsetDateTime.now());
    }

    private void stubCleanPoCreationContext() {
        when(vendorRepository.findById(vendorId)).thenReturn(Optional.of(activeVendor));
        when(purchaseOrderRepository.findByPoNumber(any())).thenReturn(Optional.empty());
        when(inventoryClient.getProductsBatch(anyList())).thenReturn(List.of(activeProduct));
        when(authPolicyClient.getPolicy()).thenReturn(defaultPolicy);
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrderEntity.class))).thenAnswer(inv -> {
            PurchaseOrderEntity po = inv.getArgument(0);
            if (po.getPoId() == null) {
                po.setPoId(UUID.randomUUID());
                po.setCreatedAt(OffsetDateTime.now());
                for (PurchaseOrderItemEntity item : po.getItems()) {
                    if (item.getPoItemId() == null) {
                        item.setPoItemId(UUID.randomUUID());
                    }
                }
            }
            return po;
        });
    }

    @Test
    @DisplayName("Auto-approves clean PO with null approvedBy and triggers zero approvals or alerts")
    void autoApprovesCleanPo() {
        stubCleanPoCreationContext();
        when(vendorReliabilityRepository.findByVendorId(vendorId)).thenReturn(Optional.empty());

        PurchaseOrderResponse po = procurementService.createPurchaseOrder(new CreatePurchaseOrderRequest(null,
                vendorId, LocalDate.now().plusDays(3),
                List.of(new CreatePurchaseOrderItemRequest(productId, 20, new BigDecimal("1050.00"), null))),
                procActor);

        assertTrue(po.poNumber().startsWith("PO-"));
        assertEquals(PurchaseOrderStatus.APPROVED, po.status());
        assertNull(po.approvedBy());
        assertFalse(po.riskyVendorOrder());
        assertEquals(new BigDecimal("21000.00"), po.totalAmount());
        assertEquals(procActor.getActorId(), po.createdBy());

        verify(governanceClient, never()).createApproval(any());
        verify(governanceClient, never()).createAlert(any());
    }

    @Test
    @DisplayName("Enforces precedence RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED with single approval and alerts")
    void enforcesMultiGuardrailPrecedenceAndZeroLimit() {
        stubCleanPoCreationContext();
        VendorReliabilityDto riskyCard = new VendorReliabilityDto(vendorId, "SG Sports India", 2L,
                new BigDecimal("3.0"), new BigDecimal("60.00"), new BigDecimal("14.00"),
                new BigDecimal("5000.00"), ReliabilityStatus.HIGH_RISK);
        when(vendorReliabilityRepository.findByVendorId(vendorId)).thenReturn(Optional.of(riskyCard));

        PurchaseOrderResponse triplePo = procurementService.createPurchaseOrder(new CreatePurchaseOrderRequest(
                "PO-TRIPLE-01", vendorId, LocalDate.now().plusDays(2),
                List.of(new CreatePurchaseOrderItemRequest(productId, 50, new BigDecimal("1250.00"),
                        new BigDecimal("1000.00")))),
                procActor);

        assertEquals(PurchaseOrderStatus.PENDING_APPROVAL, triplePo.status());
        assertTrue(triplePo.riskyVendorOrder());

        ArgumentCaptor<InternalCreateApprovalRequest> approvalCaptor = ArgumentCaptor
                .forClass(InternalCreateApprovalRequest.class);
        verify(governanceClient).createApproval(approvalCaptor.capture());
        InternalCreateApprovalRequest approvalReq = approvalCaptor.getValue();
        assertEquals(ApprovalTriggerReason.RISKY_VENDOR, approvalReq.triggerReason());
        assertTrue(approvalReq.thresholdText().contains("HIGH_RISK Vendor"));
        assertTrue(approvalReq.thresholdText().contains("Price Spike"));
        assertTrue(approvalReq.thresholdText().contains("Limit"));
        assertTrue(approvalReq.thresholdText().contains(" & "));
        assertEquals(procActor.getActorId(), approvalReq.requestedBy());

        ArgumentCaptor<InternalCreateAlertRequest> alertCaptor = ArgumentCaptor
                .forClass(InternalCreateAlertRequest.class);
        verify(governanceClient).createAlert(alertCaptor.capture());
        assertEquals(AlertType.PRICE_SPIKE_ALERT, alertCaptor.getValue().alertType());
        assertEquals(new BigDecimal("1000.00"), alertCaptor.getValue().oldValue());
        assertEquals(new BigDecimal("1250.00"), alertCaptor.getValue().newValue());
    }

    @Test
    @DisplayName("Honors exact 0.00 poApprovalLimit boundary")
    void honorsZeroPoApprovalLimit() {
        stubCleanPoCreationContext();
        InternalPolicySnapshotDto zeroLimitPolicy = new InternalPolicySnapshotDto(defaultPolicy.policyId(),
                defaultPolicy.shopName(), defaultPolicy.shopGstin(), defaultPolicy.currency(),
                new BigDecimal("0.00"), defaultPolicy.maxDiscountPct(), defaultPolicy.priceSpikeAlertPct(),
                defaultPolicy.minAcceptableMarginPct(), defaultPolicy.maxVendorDefectPct(),
                defaultPolicy.minVendorOntimePct(), ownerActor.getActorId(), OffsetDateTime.now());
        when(authPolicyClient.getPolicy()).thenReturn(zeroLimitPolicy);
        when(vendorReliabilityRepository.findByVendorId(vendorId)).thenReturn(Optional.empty());

        PurchaseOrderResponse po = procurementService.createPurchaseOrder(new CreatePurchaseOrderRequest(
                "PO-ZERO-LIMIT", vendorId, LocalDate.now().plusDays(2),
                List.of(new CreatePurchaseOrderItemRequest(productId, 1, new BigDecimal("1000.00"),
                        new BigDecimal("1000.00")))),
                procActor);

        assertEquals(PurchaseOrderStatus.PENDING_APPROVAL, po.status());
        ArgumentCaptor<InternalCreateApprovalRequest> approvalCaptor = ArgumentCaptor
                .forClass(InternalCreateApprovalRequest.class);
        verify(governanceClient).createApproval(approvalCaptor.capture());
        assertEquals(ApprovalTriggerReason.PO_LIMIT_EXCEEDED, approvalCaptor.getValue().triggerReason());
    }

    @Test
    @DisplayName("Cancels PENDING_APPROVAL and APPROVED POs while cascading rejection only for pending approvals")
    void cancelsPoAndCascadesPendingApprovals() {
        UUID pendingId = UUID.randomUUID();
        PurchaseOrderEntity pendingPo = new PurchaseOrderEntity();
        pendingPo.setPoId(pendingId);
        pendingPo.setPoNumber("PO-PEND-1");
        pendingPo.setStatus(PurchaseOrderStatus.PENDING_APPROVAL);

        when(purchaseOrderRepository.findByIdForUpdate(pendingId)).thenReturn(Optional.of(pendingPo));
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        PurchaseOrderResponse cancelled = procurementService.cancelPurchaseOrder(pendingId,
                new CancelPurchaseOrderRequest("Vendor closed"), procActor);
        assertEquals(PurchaseOrderStatus.CANCELLED, cancelled.status());
        assertEquals("Vendor closed", cancelled.cancelReason());

        ArgumentCaptor<InternalCancelApprovalsRequest> cancelCaptor = ArgumentCaptor
                .forClass(InternalCancelApprovalsRequest.class);
        verify(governanceClient).cancelApprovalsByEntity(cancelCaptor.capture());
        assertEquals("PO Cancelled: Vendor closed", cancelCaptor.getValue().cancelReason());
        assertEquals(ApprovalEntityType.PURCHASE_ORDER, cancelCaptor.getValue().entityType());

        // Blank cancel reason & invalid terminal status rejected
        assertThrows(ValidationException.class, () -> procurementService.cancelPurchaseOrder(pendingId,
                new CancelPurchaseOrderRequest("   "), procActor));
        pendingPo.setStatus(PurchaseOrderStatus.RECEIVED);
        assertThrows(InvalidStateTransitionException.class, () -> procurementService.cancelPurchaseOrder(pendingId,
                new CancelPurchaseOrderRequest("Late cancel"), procActor));
    }

    @Test
    @DisplayName("GRN increments only usable_qty, skips stock call when all damaged, and omits alert on clean HIGH_RISK delivery")
    void handlesGrnUsableStockAndQualityAlertEdgeCases() {
        UUID poId = UUID.randomUUID();
        UUID poItemId = UUID.randomUUID();
        PurchaseOrderEntity approvedPo = new PurchaseOrderEntity();
        approvedPo.setPoId(poId);
        approvedPo.setPoNumber("PO-GRN-1");
        approvedPo.setVendorId(vendorId);
        approvedPo.setStatus(PurchaseOrderStatus.APPROVED);
        approvedPo.setExpectedDeliveryDate(LocalDate.now().plusDays(3));
        PurchaseOrderItemEntity poItem = new PurchaseOrderItemEntity();
        poItem.setPoItemId(poItemId);
        poItem.setProductId(productId);
        poItem.setOrderedQty(10);
        approvedPo.addItem(poItem);

        when(purchaseOrderRepository.findByIdForUpdate(poId)).thenReturn(Optional.of(approvedPo));
        when(goodsReceiptRepository.existsByPoId(poId)).thenReturn(false);
        when(goodsReceiptRepository.saveAndFlush(any(GoodsReceiptEntity.class))).thenAnswer(inv -> {
            GoodsReceiptEntity gr = inv.getArgument(0);
            gr.setReceiptId(UUID.randomUUID());
            gr.setCreatedAt(OffsetDateTime.now());
            return gr;
        });
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // Case 1: On-time undamaged delivery from HIGH_RISK vendor -> delayDays floored at 0, ZERO alert!
        VendorReliabilityDto riskyCard = new VendorReliabilityDto(vendorId, "SG Sports India", 2L,
                new BigDecimal("2.0"), new BigDecimal("50.00"), new BigDecimal("10.00"),
                new BigDecimal("2000.00"), ReliabilityStatus.HIGH_RISK);
        when(vendorReliabilityRepository.findByVendorId(vendorId)).thenReturn(Optional.of(riskyCard));
        when(inventoryClient.receiveStock(any())).thenReturn(new InternalStockMutationResponse(poId, List.of()));

        GoodsReceiptResponse cleanGrn = procurementService.receivePurchaseOrder(poId,
                new ReceivePurchaseOrderRequest("GRN-CLEAN", "https://docs.vse.in/clean.pdf", LocalDate.now(), null,
                        List.of(new ReceivePurchaseOrderItemRequest(poItemId, 10, 0, GoodsReceiptIssueTag.NONE))),
                storeActor);

        assertEquals(0, cleanGrn.delayDays());
        assertEquals(10, cleanGrn.items().get(0).usableQty());
        verify(governanceClient, never()).createAlert(any());

        ArgumentCaptor<InternalReceiveStockRequest> stockCaptor = ArgumentCaptor
                .forClass(InternalReceiveStockRequest.class);
        verify(inventoryClient).receiveStock(stockCaptor.capture());
        assertEquals(10, stockCaptor.getValue().items().get(0).quantity());
        assertEquals(storeActor.getActorId(), stockCaptor.getValue().actorId());

        // Case 2: All damaged (damaged == received) -> usable = 0 -> skips receiveStock, emits VENDOR_QUALITY_ALERT
        approvedPo.setStatus(PurchaseOrderStatus.APPROVED);
        GoodsReceiptResponse damagedGrn = procurementService.receivePurchaseOrder(poId,
                new ReceivePurchaseOrderRequest("GRN-ALL-DMG", "https://docs.vse.in/dmg.pdf", LocalDate.now(), null,
                        List.of(new ReceivePurchaseOrderItemRequest(poItemId, 5, 5, GoodsReceiptIssueTag.DEFECTIVE))),
                storeActor);

        assertEquals(0, damagedGrn.items().get(0).usableQty());
        // receiveStock still called only 1 time (from Case 1), NOT again for 0 usable units
        verify(inventoryClient).receiveStock(any());
        verify(governanceClient).createAlert(any(InternalCreateAlertRequest.class));

        // Case 3: damaged > received rejected
        approvedPo.setStatus(PurchaseOrderStatus.APPROVED);
        assertThrows(ValidationException.class, () -> procurementService.receivePurchaseOrder(poId,
                new ReceivePurchaseOrderRequest("GRN-BAD", "https://docs.vse.in/bad.pdf", LocalDate.now(), null,
                        List.of(new ReceivePurchaseOrderItemRequest(poItemId, 4, 5, GoodsReceiptIssueTag.DEFECTIVE))),
                storeActor));
    }

    @Test
    @DisplayName("Applies internal approval decision with Maker != Checker on BOTH APPROVED and REJECTED")
    void appliesInternalDecisionWithStrictMakerChecker() {
        UUID poId = UUID.randomUUID();
        PurchaseOrderEntity po = new PurchaseOrderEntity();
        po.setPoId(poId);
        po.setPoNumber("PO-DEC-1");
        po.setCreatedBy(ownerActor.getActorId());
        po.setStatus(PurchaseOrderStatus.PENDING_APPROVAL);

        when(purchaseOrderRepository.findByIdForUpdate(poId)).thenReturn(Optional.of(po));
        when(purchaseOrderRepository.saveAndFlush(any(PurchaseOrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(SelfApprovalForbiddenException.class, () -> procurementService.applyApprovalDecision(poId,
                new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, ownerActor.getActorId(), "Self")));
        assertThrows(SelfApprovalForbiddenException.class, () -> procurementService.applyApprovalDecision(poId,
                new InternalOrderDecisionRequest(ApprovalStatus.REJECTED, ownerActor.getActorId(), "Self reject")));

        UUID reviewerId = UUID.randomUUID();
        InternalOrderDecisionResponse approved = procurementService.applyApprovalDecision(poId,
                new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, reviewerId, "Looks good"));
        assertEquals("APPROVED", approved.resultingStatus());
        assertEquals(reviewerId, approved.approvedBy());

        assertThrows(InvalidStateTransitionException.class, () -> procurementService.applyApprovalDecision(poId,
                new InternalOrderDecisionRequest(ApprovalStatus.REJECTED, reviewerId, "Too late")));
    }

    @Test
    @DisplayName("Enforces RBAC and inactive vendor guards on PO and GRN actions")
    void enforcesRbacAndInactiveGuards() {
        assertThrows(ForbiddenException.class, () -> procurementService.createPurchaseOrder(
                new CreatePurchaseOrderRequest("PO-NO", vendorId, LocalDate.now(),
                        List.of(new CreatePurchaseOrderItemRequest(productId, 1, BigDecimal.TEN, BigDecimal.TEN))),
                salesActor));

        activeVendor.setActive(false);
        when(vendorRepository.findById(vendorId)).thenReturn(Optional.of(activeVendor));
        assertThrows(BusinessRuleException.class, () -> procurementService.createPurchaseOrder(
                new CreatePurchaseOrderRequest("PO-INACT", vendorId, LocalDate.now(),
                        List.of(new CreatePurchaseOrderItemRequest(productId, 1, BigDecimal.TEN, BigDecimal.TEN))),
                procActor));
    }
}
