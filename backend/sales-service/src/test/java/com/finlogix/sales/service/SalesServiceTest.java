package com.finlogix.sales.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finlogix.common.dto.internal.InternalAlertResponse;
import com.finlogix.common.dto.internal.InternalApprovalResponse;
import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
import com.finlogix.common.enums.AlertStatus;
import com.finlogix.common.enums.AlertType;
import com.finlogix.common.enums.ApprovalEntityType;
import com.finlogix.common.enums.ApprovalStatus;
import com.finlogix.common.enums.ApprovalTriggerReason;
import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.DeliveryMode;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.SalesOrderStatus;
import com.finlogix.common.exceptions.BusinessRuleException;
import com.finlogix.common.exceptions.CreditLimitExceededException;
import com.finlogix.common.exceptions.ForbiddenException;
import com.finlogix.common.exceptions.InsufficientStockException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.sales.client.AuthPolicyClient;
import com.finlogix.sales.client.GovernanceClient;
import com.finlogix.sales.client.InventoryClient;
import com.finlogix.sales.dto.CreateSalesOrderItemRequest;
import com.finlogix.sales.dto.CreateSalesOrderRequest;
import com.finlogix.sales.dto.SalesOrderResponse;
import com.finlogix.sales.entity.CustomerEntity;
import com.finlogix.sales.entity.SalesOrderEntity;
import com.finlogix.sales.entity.SalesOrderItemEntity;
import com.finlogix.sales.repository.CustomerRepository;
import com.finlogix.sales.repository.SalesOrderRepository;
import com.finlogix.sales.service.impl.SalesServiceImpl;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SalesServiceTest {

    @Mock
    private SalesOrderRepository salesOrderRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AuthPolicyClient authPolicyClient;

    @Mock
    private InventoryClient inventoryClient;

    @Mock
    private GovernanceClient governanceClient;

    private SalesService salesService;

    private UUID ownerId;
    private UUID salesOfficerId;
    private ActorContext ownerActor;
    private ActorContext accountantActor;
    private ActorContext salesActor;
    private ActorContext storekeeperActor;
    private CustomerEntity b2bCustomer;
    private CustomerEntity walkInCustomer;
    private InternalProductSummaryDto batProduct;
    private InternalProductSummaryDto ballProduct;

    @BeforeEach
    void setUp() {
        salesService = new SalesServiceImpl(salesOrderRepository, customerRepository, authPolicyClient, inventoryClient,
                governanceClient);

        ownerId = UUID.randomUUID();
        salesOfficerId = UUID.randomUUID();
        ownerActor = new ActorContext(ownerId, "owner@victorysports.in", Set.of(RoleCode.ROLE_SHOP_OWNER));
        accountantActor = new ActorContext(UUID.randomUUID(), "acct@victorysports.in",
                Set.of(RoleCode.ROLE_ACCOUNTANT));
        salesActor = new ActorContext(salesOfficerId, "sales@victorysports.in", Set.of(RoleCode.ROLE_SALES_OFFICER));
        storekeeperActor = new ActorContext(UUID.randomUUID(), "store@victorysports.in",
                Set.of(RoleCode.ROLE_STOREKEEPER));

        b2bCustomer = new CustomerEntity();
        b2bCustomer.setCustomerId(UUID.randomUUID());
        b2bCustomer.setCustomerType(CustomerType.B2B);
        b2bCustomer.setCompanyName("Apex Sports Academy");
        b2bCustomer.setGstin("07AABCA1234K1Z5");
        b2bCustomer.setCreditLimit(new BigDecimal("25000.00"));
        b2bCustomer.setStatus(CustomerStatus.ACTIVE);

        walkInCustomer = new CustomerEntity();
        walkInCustomer.setCustomerId(UUID.randomUUID());
        walkInCustomer.setCustomerType(CustomerType.WALK_IN);
        walkInCustomer.setCompanyName("Walk-In Buyer");
        walkInCustomer.setCreditLimit(new BigDecimal("0.00"));
        walkInCustomer.setStatus(CustomerStatus.ACTIVE);

        batProduct = new InternalProductSummaryDto(UUID.randomUUID(), "SPT-BAT-KW01", "Kashmir Willow Bat", "Cricket",
                "PCS", 25, 10, 20, new BigDecimal("1400.00"), new BigDecimal("2000.00"), 0L, true);
        ballProduct = new InternalProductSummaryDto(UUID.randomUUID(), "SPT-BALL-01", "Leather Ball", "Cricket", "PCS",
                30, 5, 10, new BigDecimal("300.00"), new BigDecimal("500.00"), 0L, true);

        lenient().when(authPolicyClient.getPolicy()).thenReturn(policyWithDiscountCap("5.00"));
        lenient().when(salesOrderRepository.saveAndFlush(any(SalesOrderEntity.class))).thenAnswer(inv -> {
            SalesOrderEntity order = inv.getArgument(0);
            if (order.getOrderId() == null) {
                order.setOrderId(UUID.randomUUID());
            }
            if (order.getCreatedAt() == null) {
                order.setCreatedAt(OffsetDateTime.now());
            }
            BigDecimal computedNet = order.getMaterialSubtotal()
                    .subtract(order.getDiscountAmount())
                    .add(order.getDeliveryCharge());
            order.setNetPayable(computedNet);
            for (SalesOrderItemEntity item : order.getItems()) {
                if (item.getOrderItemId() == null) {
                    item.setOrderItemId(UUID.randomUUID());
                }
                item.setLineTotal(item.getUnitSellingPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            }
            return order;
        });
    }

    @Nested
    @DisplayName("Positive Cases")
    class PositiveCases {

        @Test
        void normalizesWalkInDeliveryCompletesOrderAndEmitsLowStockAlert() {
            when(customerRepository.findByIdForUpdate(walkInCustomer.getCustomerId()))
                    .thenReturn(Optional.of(walkInCustomer));
            when(inventoryClient.getProductsBatch(List.of(batProduct.productId()))).thenReturn(List.of(batProduct));

            SalesOrderResponse order = salesService.createSalesOrder(
                    new CreateSalesOrderRequest(null, walkInCustomer.getCustomerId(), BigDecimal.ZERO,
                            DeliveryMode.LOCAL_DELIVERY, new BigDecimal("500.00"),
                            List.of(new CreateSalesOrderItemRequest(batProduct.productId(), 10, null))),
                    salesActor);

            assertTrue(order.orderNumber().startsWith("SO-"));
            assertEquals(DeliveryMode.SHOP_PICKUP, order.deliveryMode());
            assertEquals(new BigDecimal("0.00"), order.deliveryCharge());
            assertEquals(new BigDecimal("20000.00"), order.netPayable());
            assertEquals(SalesOrderStatus.AUTO_APPROVED, order.status());
            assertEquals(new BigDecimal("1400.00"), order.items().get(0).unitCostSnapshot());
            verify(salesOrderRepository, never()).calculateOpenCustomerExposure(any());
            verify(governanceClient, never()).createApproval(any());

            SalesOrderEntity persistedOrder = toEntity(order);
            when(salesOrderRepository.findByIdForUpdate(order.orderId())).thenReturn(Optional.of(persistedOrder));
            when(inventoryClient.deductStock(any(InternalDeductStockRequest.class)))
                    .thenReturn(new InternalStockMutationResponse(order.orderId(),
                            List.of(new InternalStockMutationResultItemDto(batProduct.productId(), "SPT-BAT-KW01",
                                    "Kashmir Willow Bat", 25, 15, 20, true))));

            SalesOrderResponse completed = salesService.completeSalesOrder(order.orderId(), salesActor);
            assertEquals(SalesOrderStatus.COMPLETED, completed.status());

            ArgumentCaptor<InternalCreateAlertRequest> alertCaptor = ArgumentCaptor
                    .forClass(InternalCreateAlertRequest.class);
            verify(governanceClient).createAlert(alertCaptor.capture());
            assertEquals(AlertType.LOW_STOCK_ALERT, alertCaptor.getValue().alertType());
            assertEquals(batProduct.productId(), alertCaptor.getValue().productId());
            assertTrue(alertCaptor.getValue().deduplicateOpenByProduct());
        }

        @Test
        void routesDiscountBreachToGovernanceCancelsAndAppliesApprovalDecision() {
            when(customerRepository.findByIdForUpdate(b2bCustomer.getCustomerId()))
                    .thenReturn(Optional.of(b2bCustomer));
            when(inventoryClient.getProductsBatch(List.of(batProduct.productId()))).thenReturn(List.of(batProduct));
            when(salesOrderRepository.calculateOpenCustomerExposure(b2bCustomer.getCustomerId()))
                    .thenReturn(BigDecimal.ZERO);

            SalesOrderResponse order = salesService.createSalesOrder(
                    new CreateSalesOrderRequest("SO-DISC-1", b2bCustomer.getCustomerId(), new BigDecimal("10.00"),
                            DeliveryMode.LOCAL_DELIVERY, new BigDecimal("300.00"),
                            List.of(new CreateSalesOrderItemRequest(batProduct.productId(), 5,
                                    new BigDecimal("2000.00")))),
                    salesActor);

            assertEquals(SalesOrderStatus.PENDING_APPROVAL, order.status());
            assertEquals(new BigDecimal("9300.00"), order.netPayable());
            assertNull(order.approvedBy());

            ArgumentCaptor<InternalCreateApprovalRequest> approvalCaptor = ArgumentCaptor
                    .forClass(InternalCreateApprovalRequest.class);
            verify(governanceClient).createApproval(approvalCaptor.capture());
            assertEquals(ApprovalEntityType.SALES_ORDER, approvalCaptor.getValue().entityType());
            assertEquals(ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED, approvalCaptor.getValue().triggerReason());
            assertEquals(salesOfficerId, approvalCaptor.getValue().requestedBy());

            SalesOrderEntity entity = toEntity(order);
            when(salesOrderRepository.findByIdForUpdate(order.orderId())).thenReturn(Optional.of(entity));
            InternalOrderDecisionResponse approved = salesService.applyApprovalDecision(order.orderId(),
                    new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, ownerId, "OK"));
            assertEquals("APPROVED", approved.resultingStatus());
            assertEquals(ownerId, approved.approvedBy());

            entity.setStatus(SalesOrderStatus.PENDING_APPROVAL);
            SalesOrderResponse cancelled = salesService.cancelSalesOrder(order.orderId(), salesActor);
            assertEquals(SalesOrderStatus.CANCELLED, cancelled.status());
            verify(governanceClient).cancelApprovalsByEntity(any(InternalCancelApprovalsRequest.class));
        }
    }

    @Nested
    @DisplayName("Negative Cases")
    class NegativeCases {

        @Test
        void rejectsCreditLimitOverrunByOnePaisaAndInactiveCustomer() {
            when(customerRepository.findByIdForUpdate(b2bCustomer.getCustomerId()))
                    .thenReturn(Optional.of(b2bCustomer));
            when(inventoryClient.getProductsBatch(List.of(ballProduct.productId()))).thenReturn(List.of(ballProduct));
            when(salesOrderRepository.calculateOpenCustomerExposure(b2bCustomer.getCustomerId()))
                    .thenReturn(new BigDecimal("20000.00"));

            // open 20000.00 + order 5000.01 = 25000.01 > 25000.00 credit limit
            assertThrows(CreditLimitExceededException.class,
                    () -> salesService.createSalesOrder(
                            new CreateSalesOrderRequest("SO-OVER", b2bCustomer.getCustomerId(), BigDecimal.ZERO,
                                    DeliveryMode.LOCAL_DELIVERY, new BigDecimal("0.01"),
                                    List.of(new CreateSalesOrderItemRequest(ballProduct.productId(), 10,
                                            new BigDecimal("500.00")))),
                            salesActor));

            b2bCustomer.setStatus(CustomerStatus.HOLD);
            assertThrows(BusinessRuleException.class,
                    () -> salesService.createSalesOrder(
                            new CreateSalesOrderRequest("SO-HOLD", b2bCustomer.getCustomerId(), BigDecimal.ZERO,
                                    DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                                    List.of(new CreateSalesOrderItemRequest(ballProduct.productId(), 1, null))),
                            salesActor));
        }

        @Test
        void enforcesRbacIllegalStatesStockFailureAndSelfApprovalOnCallback() {
            assertThrows(ForbiddenException.class,
                    () -> salesService.createSalesOrder(
                            new CreateSalesOrderRequest("SO-RBAC", walkInCustomer.getCustomerId(), BigDecimal.ZERO,
                                    DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                                    List.of(new CreateSalesOrderItemRequest(ballProduct.productId(), 1, null))),
                            storekeeperActor));

            SalesOrderEntity pendingOrder = new SalesOrderEntity();
            pendingOrder.setOrderId(UUID.randomUUID());
            pendingOrder.setOrderNumber("SO-PEND-1");
            pendingOrder.setCreatedBy(salesOfficerId);
            pendingOrder.setStatus(SalesOrderStatus.PENDING_APPROVAL);

            assertThrows(ForbiddenException.class,
                    () -> salesService.completeSalesOrder(pendingOrder.getOrderId(), accountantActor));

            when(salesOrderRepository.findByIdForUpdate(pendingOrder.getOrderId()))
                    .thenReturn(Optional.of(pendingOrder));
            assertThrows(InvalidStateTransitionException.class,
                    () -> salesService.completeSalesOrder(pendingOrder.getOrderId(), salesActor));
            assertThrows(SelfApprovalForbiddenException.class,
                    () -> salesService.applyApprovalDecision(pendingOrder.getOrderId(),
                            new InternalOrderDecisionRequest(ApprovalStatus.APPROVED, salesOfficerId, "Self")));

            pendingOrder.setStatus(SalesOrderStatus.AUTO_APPROVED);
            SalesOrderItemEntity item = new SalesOrderItemEntity();
            item.setProductId(batProduct.productId());
            item.setQuantity(30);
            pendingOrder.addItem(item);

            when(inventoryClient.deductStock(any(InternalDeductStockRequest.class)))
                    .thenThrow(new InsufficientStockException("Insufficient stock"));
            assertThrows(InsufficientStockException.class,
                    () -> salesService.completeSalesOrder(pendingOrder.getOrderId(), salesActor));
            assertEquals(SalesOrderStatus.AUTO_APPROVED, pendingOrder.getStatus());
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        void allowsExactCreditAndDiscountBoundariesZeroCapAndNoLowStockAlertAtReorderPoint() {
            // openExposure 5000.00 + order 20000.00 == 25000.00 exact creditLimit, exact 5.00% discount
            when(customerRepository.findByIdForUpdate(b2bCustomer.getCustomerId()))
                    .thenReturn(Optional.of(b2bCustomer));
            when(inventoryClient.getProductsBatch(List.of(batProduct.productId()))).thenReturn(List.of(batProduct));
            when(salesOrderRepository.calculateOpenCustomerExposure(b2bCustomer.getCustomerId()))
                    .thenReturn(new BigDecimal("5000.00"));

            SalesOrderResponse exactOrder = salesService.createSalesOrder(
                    new CreateSalesOrderRequest("SO-EXACT-1", b2bCustomer.getCustomerId(), new BigDecimal("5.00"),
                            DeliveryMode.LOCAL_DELIVERY, new BigDecimal("1000.00"),
                            List.of(new CreateSalesOrderItemRequest(batProduct.productId(), 10,
                                    new BigDecimal("2000.00")))),
                    salesActor);

            // 20000 - 1000 + 1000 = 20000.00; 5000 + 20000 = 25000.00 exact boundary
            assertEquals(SalesOrderStatus.AUTO_APPROVED, exactOrder.status());
            assertEquals(new BigDecimal("20000.00"), exactOrder.netPayable());
            verify(governanceClient, never()).createApproval(any());

            // Exact available_qty == reorder_point (20 == 20) -> ZERO LOW_STOCK_ALERT
            SalesOrderEntity exactEntity = toEntity(exactOrder);
            when(salesOrderRepository.findByIdForUpdate(exactOrder.orderId()))
                    .thenReturn(Optional.of(exactEntity));
            when(inventoryClient.deductStock(any(InternalDeductStockRequest.class)))
                    .thenReturn(new InternalStockMutationResponse(exactOrder.orderId(),
                            List.of(new InternalStockMutationResultItemDto(batProduct.productId(), "SPT-BAT-KW01",
                                    "Kashmir Willow Bat", 30, 20, 20, false))));

            salesService.completeSalesOrder(exactOrder.orderId(), salesActor);
            verify(governanceClient, never()).createAlert(any());

            // Exact 0.00 maxDiscountPct policy + 0.01% order discount -> PENDING_APPROVAL
            when(authPolicyClient.getPolicy()).thenReturn(policyWithDiscountCap("0.00"));
            when(salesOrderRepository.calculateOpenCustomerExposure(b2bCustomer.getCustomerId()))
                    .thenReturn(BigDecimal.ZERO);
            SalesOrderResponse zeroPolicyOrder = salesService.createSalesOrder(
                    new CreateSalesOrderRequest("SO-ZERO-CAP", b2bCustomer.getCustomerId(), new BigDecimal("0.01"),
                            DeliveryMode.SHOP_PICKUP, BigDecimal.ZERO,
                            List.of(new CreateSalesOrderItemRequest(batProduct.productId(), 1, null))),
                    salesActor);
            assertEquals(SalesOrderStatus.PENDING_APPROVAL, zeroPolicyOrder.status());
            verify(governanceClient).createApproval(any(InternalCreateApprovalRequest.class));
        }
    }

    private static InternalPolicySnapshotDto policyWithDiscountCap(String cap) {
        return new InternalPolicySnapshotDto(UUID.randomUUID(), "Victory Sports Emporium", "09AABCV4821M1Z5", "INR",
                new BigDecimal("50000.00"), new BigDecimal(cap), new BigDecimal("10.00"),
                new BigDecimal("15.00"), new BigDecimal("5.00"), new BigDecimal("80.00"),
                UUID.randomUUID(), OffsetDateTime.now());
    }

    private static SalesOrderEntity toEntity(SalesOrderResponse response) {
        SalesOrderEntity entity = new SalesOrderEntity();
        entity.setOrderId(response.orderId());
        entity.setOrderNumber(response.orderNumber());
        entity.setCustomerId(response.customerId());
        entity.setCreatedBy(response.createdBy());
        entity.setApprovedBy(response.approvedBy());
        entity.setMaterialSubtotal(response.materialSubtotal());
        entity.setDiscountPct(response.discountPct());
        entity.setDiscountAmount(response.discountAmount());
        entity.setDeliveryMode(response.deliveryMode());
        entity.setDeliveryCharge(response.deliveryCharge());
        entity.setNetPayable(response.netPayable());
        entity.setStatus(response.status());
        entity.setCreatedAt(response.createdAt());
        response.items().forEach(i -> {
            SalesOrderItemEntity item = new SalesOrderItemEntity();
            item.setOrderItemId(i.orderItemId());
            item.setProductId(i.productId());
            item.setQuantity(i.quantity());
            item.setUnitSellingPrice(i.unitSellingPrice());
            item.setUnitCostSnapshot(i.unitCostSnapshot());
            item.setLineTotal(i.lineTotal());
            entity.addItem(item);
        });
        return entity;
    }
}
