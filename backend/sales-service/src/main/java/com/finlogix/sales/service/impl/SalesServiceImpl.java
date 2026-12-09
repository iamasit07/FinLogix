package com.finlogix.sales.service.impl;

import com.finlogix.common.dto.internal.InternalCancelApprovalsRequest;
import com.finlogix.common.dto.internal.InternalCreateAlertRequest;
import com.finlogix.common.dto.internal.InternalCreateApprovalRequest;
import com.finlogix.common.dto.internal.InternalDeductStockRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionRequest;
import com.finlogix.common.dto.internal.InternalOrderDecisionResponse;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalProductSummaryDto;
import com.finlogix.common.dto.internal.InternalStockMutationItemDto;
import com.finlogix.common.dto.internal.InternalStockMutationResponse;
import com.finlogix.common.dto.internal.InternalStockMutationResultItemDto;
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
import com.finlogix.common.exceptions.DuplicateResourceException;
import com.finlogix.common.exceptions.InvalidStateTransitionException;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.exceptions.SelfApprovalForbiddenException;
import com.finlogix.common.exceptions.ValidationException;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.util.CodeGenerator;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.common.util.ValidationUtils;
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
import com.finlogix.sales.service.SalesService;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sales billing service orchestrating customer credit checks, discount policy
 * gates, atomic stock deductions, and governance callbacks/alerts.
 */
@Service
public class SalesServiceImpl implements SalesService {

    private final SalesOrderRepository salesOrderRepository;
    private final CustomerRepository customerRepository;
    private final AuthPolicyClient authPolicyClient;
    private final InventoryClient inventoryClient;
    private final GovernanceClient governanceClient;

    public SalesServiceImpl(SalesOrderRepository salesOrderRepository, CustomerRepository customerRepository,
            AuthPolicyClient authPolicyClient, InventoryClient inventoryClient, GovernanceClient governanceClient) {
        this.salesOrderRepository = Objects.requireNonNull(salesOrderRepository, "salesOrderRepository must not be null");
        this.customerRepository = Objects.requireNonNull(customerRepository, "customerRepository must not be null");
        this.authPolicyClient = Objects.requireNonNull(authPolicyClient, "authPolicyClient must not be null");
        this.inventoryClient = Objects.requireNonNull(inventoryClient, "inventoryClient must not be null");
        this.governanceClient = Objects.requireNonNull(governanceClient, "governanceClient must not be null");
    }

    @Override
    @Transactional
    public SalesOrderResponse createSalesOrder(CreateSalesOrderRequest request, ActorContext actor) {
        ValidationUtils.requireNonNull(request, "createSalesOrderRequest");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);

        UUID customerId = ValidationUtils.requireNonNull(request.customerId(), "customerId");
        if (request.items() == null || request.items().isEmpty()) {
            throw new ValidationException("Sales order must contain at least one item.");
        }

        String orderNumber = CodeGenerator.resolveOrGenerateSalesOrderNumber(request.orderNumber());
        if (salesOrderRepository.existsByOrderNumber(orderNumber)) {
            throw new DuplicateResourceException("SalesOrder already exists with orderNumber: " + orderNumber);
        }

        BigDecimal rawDiscountPct = request.discountPct() == null ? MoneyUtils.ZERO : request.discountPct();
        BigDecimal discountPct = MoneyUtils
                .scale(ValidationUtils.requireRange(rawDiscountPct, BigDecimal.ZERO, MoneyUtils.ONE_HUNDRED,
                        "discountPct"));

        BigDecimal rawDeliveryCharge = request.deliveryCharge() == null
                ? MoneyUtils.ZERO
                : request.deliveryCharge();
        BigDecimal validatedDeliveryCharge = MoneyUtils
                .scale(ValidationUtils.requireNonNegative(rawDeliveryCharge, "deliveryCharge"));

        CustomerEntity customer = customerRepository.findByIdForUpdate(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "Cannot create sales order for customer in status " + customer.getStatus());
        }

        DeliveryMode effectiveDeliveryMode;
        BigDecimal effectiveDeliveryCharge;
        if (customer.getCustomerType() == CustomerType.WALK_IN) {
            effectiveDeliveryMode = DeliveryMode.SHOP_PICKUP;
            effectiveDeliveryCharge = MoneyUtils.ZERO;
        } else {
            effectiveDeliveryMode = request.deliveryMode() != null
                    ? request.deliveryMode()
                    : DeliveryMode.SHOP_PICKUP;
            effectiveDeliveryCharge = effectiveDeliveryMode == DeliveryMode.SHOP_PICKUP
                    ? MoneyUtils.ZERO
                    : validatedDeliveryCharge;
        }

        Map<UUID, InternalProductSummaryDto> productsById = loadAndValidateProducts(request.items());

        SalesOrderEntity order = new SalesOrderEntity();
        order.setOrderNumber(orderNumber);
        order.setCustomerId(customerId);
        order.setCreatedBy(actor.getActorId());
        order.setApprovedBy(null);
        order.setDiscountPct(discountPct);
        order.setDeliveryMode(effectiveDeliveryMode);
        order.setDeliveryCharge(effectiveDeliveryCharge);

        BigDecimal materialSubtotal = MoneyUtils.ZERO;
        for (CreateSalesOrderItemRequest lineReq : request.items()) {
            UUID productId = lineReq.productId();
            int quantity = ValidationUtils.requirePositive(lineReq.quantity(), "quantity");
            InternalProductSummaryDto product = productsById.get(productId);

            BigDecimal rawSellingPrice = lineReq.unitSellingPrice() != null
                    ? lineReq.unitSellingPrice()
                    : product.sellingPrice();
            BigDecimal unitSellingPrice = MoneyUtils
                    .scale(ValidationUtils.requirePositive(rawSellingPrice, "unitSellingPrice"));
            BigDecimal unitCostSnapshot = MoneyUtils
                    .scale(ValidationUtils.requireNonNegative(product.landedCost(), "landedCost"));

            materialSubtotal = materialSubtotal.add(MoneyUtils.multiply(unitSellingPrice, BigDecimal.valueOf(quantity)));

            SalesOrderItemEntity item = new SalesOrderItemEntity();
            item.setProductId(productId);
            item.setQuantity(quantity);
            item.setUnitSellingPrice(unitSellingPrice);
            item.setUnitCostSnapshot(unitCostSnapshot);
            order.addItem(item);
        }
        materialSubtotal = MoneyUtils.scale(materialSubtotal);

        BigDecimal discountAmount = MoneyUtils.percentageOf(materialSubtotal, discountPct);
        BigDecimal expectedNetPayable = MoneyUtils
                .scale(materialSubtotal.subtract(discountAmount).add(effectiveDeliveryCharge));

        if (customer.getCustomerType() == CustomerType.B2B) {
            BigDecimal openExposure = MoneyUtils.orZero(salesOrderRepository.calculateOpenCustomerExposure(customerId));
            BigDecimal projectedExposure = openExposure.add(expectedNetPayable);
            if (projectedExposure.compareTo(customer.getCreditLimit()) > 0) {
                throw new CreditLimitExceededException("B2B credit limit exceeded: openExposure=" + openExposure
                        + ", orderNetPayable=" + expectedNetPayable + ", creditLimit=" + customer.getCreditLimit());
            }
        }

        InternalPolicySnapshotDto policy = authPolicyClient.getPolicy();
        if (policy == null || policy.maxDiscountPct() == null) {
            throw new ResourceNotFoundException("Singleton shop policy is not initialized.");
        }
        BigDecimal maxDiscountPct = MoneyUtils.scale(policy.maxDiscountPct());

        boolean discountBreached = discountPct.compareTo(maxDiscountPct) > 0;
        order.setMaterialSubtotal(materialSubtotal);
        order.setDiscountAmount(discountAmount);
        order.setStatus(discountBreached ? SalesOrderStatus.PENDING_APPROVAL : SalesOrderStatus.AUTO_APPROVED);

        SalesOrderEntity saved = salesOrderRepository.saveAndFlush(order);

        if (discountBreached) {
            BigDecimal amountValue = saved.getNetPayable() != null ? saved.getNetPayable() : expectedNetPayable;
            governanceClient.createApproval(new InternalCreateApprovalRequest(
                    ApprovalEntityType.SALES_ORDER,
                    saved.getOrderId(),
                    saved.getOrderNumber(),
                    ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED,
                    String.format("Discount %s%% > %s%% Max Cap", discountPct, maxDiscountPct),
                    amountValue,
                    actor.getActorId()));
        }

        return SalesOrderResponse.from(saved);
    }

    @Override
    @Transactional
    public SalesOrderResponse completeSalesOrder(UUID orderId, ActorContext actor) {
        ValidationUtils.requireNonNull(orderId, "orderId");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_SALES_OFFICER);

        SalesOrderEntity order = salesOrderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("SalesOrder not found: " + orderId));

        if (order.getStatus() != SalesOrderStatus.AUTO_APPROVED && order.getStatus() != SalesOrderStatus.APPROVED) {
            throw new InvalidStateTransitionException("SalesOrder " + order.getOrderNumber()
                    + " cannot be completed from status " + order.getStatus());
        }

        Map<UUID, Integer> qtyByProduct = new TreeMap<>();
        for (SalesOrderItemEntity item : order.getItems()) {
            qtyByProduct.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }

        List<InternalStockMutationItemDto> deductionItems = qtyByProduct.entrySet().stream()
                .map(entry -> new InternalStockMutationItemDto(entry.getKey(), entry.getValue()))
                .toList();

        InternalStockMutationResponse mutationResponse = inventoryClient
                .deductStock(new InternalDeductStockRequest(orderId, actor.getActorId(), deductionItems));

        order.setStatus(SalesOrderStatus.COMPLETED);
        SalesOrderEntity completed = salesOrderRepository.saveAndFlush(order);

        if (mutationResponse != null && mutationResponse.updatedProducts() != null) {
            for (InternalStockMutationResultItemDto productResult : mutationResponse.updatedProducts()) {
                if (productResult.newAvailableQty() < productResult.reorderPoint()) {
                    governanceClient.createAlert(new InternalCreateAlertRequest(
                            AlertType.LOW_STOCK_ALERT,
                            productResult.productId(),
                            null,
                            completed.getOrderId(),
                            "Low Stock Alert: " + productResult.skuCode(),
                            String.format(
                                    "Available stock (%d) dropped below reorder point (%d) after completing %s.",
                                    productResult.newAvailableQty(), productResult.reorderPoint(),
                                    completed.getOrderNumber()),
                            BigDecimal.valueOf(productResult.reorderPoint()),
                            BigDecimal.valueOf(productResult.newAvailableQty()),
                            true));
                }
            }
        }

        return SalesOrderResponse.from(completed);
    }

    @Override
    @Transactional
    public SalesOrderResponse cancelSalesOrder(UUID orderId, ActorContext actor) {
        ValidationUtils.requireNonNull(orderId, "orderId");
        ValidationUtils.requireNonNull(actor, "actorContext");
        actor.requireAnyRole(RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);

        SalesOrderEntity order = salesOrderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("SalesOrder not found: " + orderId));

        if (order.getStatus() != SalesOrderStatus.PENDING_APPROVAL
                && order.getStatus() != SalesOrderStatus.AUTO_APPROVED
                && order.getStatus() != SalesOrderStatus.APPROVED) {
            throw new InvalidStateTransitionException("SalesOrder " + order.getOrderNumber()
                    + " cannot be cancelled from status " + order.getStatus());
        }

        boolean wasPendingApproval = order.getStatus() == SalesOrderStatus.PENDING_APPROVAL;
        order.setStatus(SalesOrderStatus.CANCELLED);
        SalesOrderEntity cancelled = salesOrderRepository.saveAndFlush(order);

        if (wasPendingApproval) {
            governanceClient.cancelApprovalsByEntity(new InternalCancelApprovalsRequest(
                    ApprovalEntityType.SALES_ORDER,
                    orderId,
                    "SO Cancelled"));
        }

        return SalesOrderResponse.from(cancelled);
    }

    @Override
    @Transactional
    public InternalOrderDecisionResponse applyApprovalDecision(UUID orderId, InternalOrderDecisionRequest request) {
        ValidationUtils.requireNonNull(orderId, "orderId");
        ValidationUtils.requireNonNull(request, "orderDecisionRequest");
        ApprovalStatus decision = ValidationUtils.requireNonNull(request.decision(), "decision");
        UUID reviewerUserId = ValidationUtils.requireNonNull(request.reviewerUserId(), "reviewerUserId");

        if (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED) {
            throw new ValidationException("Sales Order decision must be APPROVED or REJECTED.");
        }

        SalesOrderEntity order = salesOrderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("SalesOrder not found: " + orderId));
        if (order.getStatus() != SalesOrderStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException(
                    "SalesOrder " + order.getOrderNumber() + " cannot be decided from status " + order.getStatus());
        }
        if (order.getCreatedBy().equals(reviewerUserId)) {
            throw new SelfApprovalForbiddenException(
                    "Maker != Checker violation: creator cannot approve or reject their own SalesOrder.");
        }

        if (decision == ApprovalStatus.APPROVED) {
            order.setStatus(SalesOrderStatus.APPROVED);
            order.setApprovedBy(reviewerUserId);
        } else {
            order.setStatus(SalesOrderStatus.REJECTED);
        }

        SalesOrderEntity saved = salesOrderRepository.saveAndFlush(order);
        return new InternalOrderDecisionResponse(
                ApprovalEntityType.SALES_ORDER,
                saved.getOrderId(),
                saved.getOrderNumber(),
                saved.getStatus().name(),
                saved.getApprovedBy());
    }

    @Override
    @Transactional(readOnly = true)
    public SalesOrderResponse getSalesOrderById(UUID orderId) {
        ValidationUtils.requireNonNull(orderId, "orderId");
        return salesOrderRepository.findWithItemsByOrderId(orderId)
                .map(SalesOrderResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("SalesOrder not found: " + orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesOrderResponse> getSalesOrders(SalesOrderStatus statusFilter) {
        List<SalesOrderEntity> orders = statusFilter == null
                ? salesOrderRepository.findAllByOrderByCreatedAtDesc()
                : salesOrderRepository.findAllByStatusOrderByCreatedAtDesc(statusFilter);
        return orders.stream().map(SalesOrderResponse::from).toList();
    }

    private Map<UUID, InternalProductSummaryDto> loadAndValidateProducts(List<CreateSalesOrderItemRequest> items) {
        Set<UUID> productIds = new LinkedHashSet<>();
        for (CreateSalesOrderItemRequest line : items) {
            ValidationUtils.requireNonNull(line, "salesOrderItem");
            productIds.add(ValidationUtils.requireNonNull(line.productId(), "productId"));
            ValidationUtils.requirePositive(line.quantity(), "quantity");
        }

        Map<UUID, InternalProductSummaryDto> byId = inventoryClient.getProductsBatch(List.copyOf(productIds)).stream()
                .collect(Collectors.toMap(InternalProductSummaryDto::productId, Function.identity(), (a, b) -> a));

        for (UUID productId : productIds) {
            InternalProductSummaryDto product = byId.get(productId);
            if (product == null) {
                throw new ResourceNotFoundException("Product not found: " + productId);
            }
            if (!product.active()) {
                throw new BusinessRuleException("Cannot sell inactive product: " + product.skuCode());
            }
        }
        return byId;
    }
}
