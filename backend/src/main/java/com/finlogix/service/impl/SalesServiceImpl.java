package com.finlogix.service.impl;

import com.finlogix.beans.ApprovalRequest;
import com.finlogix.beans.Customer;
import com.finlogix.beans.FinancialAlert;
import com.finlogix.beans.Product;
import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.SalesOrderItem;
import com.finlogix.beans.ShopPolicy;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.ApprovalRequestDao;
import com.finlogix.dao.CustomerDao;
import com.finlogix.dao.FinancialAlertDao;
import com.finlogix.dao.ProductDao;
import com.finlogix.dao.SalesOrderDao;
import com.finlogix.dao.ShopPolicyDao;
import com.finlogix.dao.UserDao;
import com.finlogix.dto.CreateSalesOrderItemRequest;
import com.finlogix.dto.CreateSalesOrderRequest;
import com.finlogix.dto.SalesOrderResponse;
import com.finlogix.enums.AlertStatus;
import com.finlogix.enums.AlertType;
import com.finlogix.enums.ApprovalEntityType;
import com.finlogix.enums.ApprovalStatus;
import com.finlogix.enums.ApprovalTriggerReason;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.CreditLimitExceededException;
import com.finlogix.exceptions.InsufficientStockException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;
import com.finlogix.service.SalesService;
import com.finlogix.util.CodeGenerator;
import com.finlogix.util.MoneyUtils;
import com.finlogix.util.ValidationUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Constructor-injected sales order service enforcing B2B credit limits,
 * Walk-In delivery normalization, discount policy gating, deadlock-free stock deduction,
 * and low-stock alert creation.
 */
public class SalesServiceImpl implements SalesService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final SalesOrderDao salesOrderDao;
    private final CustomerDao customerDao;
    private final ProductDao productDao;
    private final ShopPolicyDao shopPolicyDao;
    private final ApprovalRequestDao approvalRequestDao;
    private final FinancialAlertDao financialAlertDao;
    private final UserDao userDao;
    private final TransactionManager transactionManager;

    public SalesServiceImpl(SalesOrderDao salesOrderDao,
                            CustomerDao customerDao,
                            ProductDao productDao,
                            ShopPolicyDao shopPolicyDao,
                            ApprovalRequestDao approvalRequestDao,
                            FinancialAlertDao financialAlertDao,
                            UserDao userDao,
                            TransactionManager transactionManager) {
        this.salesOrderDao = Objects.requireNonNull(salesOrderDao, "salesOrderDao must not be null");
        this.customerDao = Objects.requireNonNull(customerDao, "customerDao must not be null");
        this.productDao = Objects.requireNonNull(productDao, "productDao must not be null");
        this.shopPolicyDao = Objects.requireNonNull(shopPolicyDao, "shopPolicyDao must not be null");
        this.approvalRequestDao = Objects.requireNonNull(approvalRequestDao, "approvalRequestDao must not be null");
        this.financialAlertDao = Objects.requireNonNull(financialAlertDao, "financialAlertDao must not be null");
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager must not be null");
    }

    @Override
    public SalesOrderResponse createSalesOrder(CreateSalesOrderRequest request, UUID actingUserId) {
        ValidationUtils.requireNonNull(request, "createSalesOrderRequest");
        UUID customerId = ValidationUtils.requireNonNull(request.getCustomerId(), "customerId");
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ValidationException("Sales order must contain at least one item.");
        }
        String orderNumber = CodeGenerator.resolveOrGenerateSalesOrderNumber(request.getOrderNumber());

        BigDecimal rawDiscountPct = request.getDiscountPct() == null ? MoneyUtils.ZERO : request.getDiscountPct();
        BigDecimal discountPct = MoneyUtils.scale(
                ValidationUtils.requireRange(rawDiscountPct, BigDecimal.ZERO, ONE_HUNDRED, "discountPct"));

        BigDecimal rawDeliveryCharge = request.getDeliveryCharge() == null ? MoneyUtils.ZERO : request.getDeliveryCharge();
        BigDecimal validatedDeliveryCharge = MoneyUtils.scale(
                ValidationUtils.requireNonNegative(rawDeliveryCharge, "deliveryCharge"));

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId,
                    RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);

            Customer customer = customerDao.findByIdForUpdate(customerId)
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
                effectiveDeliveryMode = request.getDeliveryMode() != null
                        ? request.getDeliveryMode()
                        : DeliveryMode.SHOP_PICKUP;
                effectiveDeliveryCharge = effectiveDeliveryMode == DeliveryMode.SHOP_PICKUP
                        ? MoneyUtils.ZERO
                        : validatedDeliveryCharge;
            }

            List<SalesOrderItem> orderItems = new ArrayList<>();
            BigDecimal materialSubtotal = MoneyUtils.ZERO;

            for (CreateSalesOrderItemRequest lineReq : request.getItems()) {
                ValidationUtils.requireNonNull(lineReq, "salesOrderItem");
                UUID productId = ValidationUtils.requireNonNull(lineReq.getProductId(), "productId");
                int quantity = ValidationUtils.requirePositive(lineReq.getQuantity(), "quantity");

                Product product = productDao.findById(productId)
                        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
                if (!product.isActive()) {
                    throw new BusinessRuleException("Cannot sell inactive product: " + product.getSkuCode());
                }

                BigDecimal rawSellingPrice = lineReq.getUnitSellingPrice() != null
                        ? lineReq.getUnitSellingPrice()
                        : product.getSellingPrice();
                BigDecimal unitSellingPrice = MoneyUtils.scale(
                        ValidationUtils.requirePositive(rawSellingPrice, "unitSellingPrice"));
                BigDecimal unitCostSnapshot = MoneyUtils.scale(product.getLandedCost());

                BigDecimal lineTotal = MoneyUtils.multiply(unitSellingPrice, BigDecimal.valueOf(quantity));
                materialSubtotal = materialSubtotal.add(lineTotal);

                SalesOrderItem item = new SalesOrderItem();
                item.setProductId(productId);
                item.setQuantity(quantity);
                item.setUnitSellingPrice(unitSellingPrice);
                item.setUnitCostSnapshot(unitCostSnapshot);
                orderItems.add(item);
            }
            materialSubtotal = MoneyUtils.scale(materialSubtotal);

            BigDecimal discountAmount = MoneyUtils.percentageOf(materialSubtotal, discountPct);
            BigDecimal expectedNetPayable = MoneyUtils.scale(
                    materialSubtotal.subtract(discountAmount).add(effectiveDeliveryCharge));

            if (customer.getCustomerType() == CustomerType.B2B) {
                BigDecimal openExposure = salesOrderDao.calculateOpenCustomerExposure(customerId);
                BigDecimal projectedExposure = openExposure.add(expectedNetPayable);
                if (projectedExposure.compareTo(customer.getCreditLimit()) > 0) {
                    throw new CreditLimitExceededException(
                            "B2B credit limit exceeded: openExposure=" + openExposure
                                    + ", orderNetPayable=" + expectedNetPayable
                                    + ", creditLimit=" + customer.getCreditLimit());
                }
            }

            ShopPolicy policy = shopPolicyDao.findSingleton()
                    .orElseThrow(() -> new ResourceNotFoundException("Singleton shop policy is not initialized."));

            boolean discountBreached = discountPct.compareTo(policy.getMaxDiscountPct()) > 0;
            SalesOrderStatus status = discountBreached
                    ? SalesOrderStatus.PENDING_APPROVAL
                    : SalesOrderStatus.AUTO_APPROVED;

            SalesOrder order = new SalesOrder();
            order.setOrderNumber(orderNumber);
            order.setCustomerId(customerId);
            order.setCreatedBy(actingUserId);
            order.setApprovedBy(null);
            order.setMaterialSubtotal(materialSubtotal);
            order.setDiscountPct(discountPct);
            order.setDiscountAmount(discountAmount);
            order.setDeliveryMode(effectiveDeliveryMode);
            order.setDeliveryCharge(effectiveDeliveryCharge);
            order.setStatus(status);
            order.setItems(orderItems);

            SalesOrder createdOrder = salesOrderDao.create(order);

            if (discountBreached) {
                ApprovalRequest approval = new ApprovalRequest();
                approval.setEntityType(ApprovalEntityType.SALES_ORDER);
                approval.setEntityId(createdOrder.getOrderId());
                approval.setDisplayRef(createdOrder.getOrderNumber());
                approval.setTriggerReason(ApprovalTriggerReason.DISCOUNT_CAP_EXCEEDED);
                approval.setThresholdText(String.format("Discount %s%% > %s%% Max Cap",
                        discountPct, policy.getMaxDiscountPct()));
                approval.setAmountValue(createdOrder.getNetPayable());
                approval.setRequestedBy(actingUserId);
                approval.setStatus(ApprovalStatus.PENDING);
                approvalRequestDao.create(approval);
            }

            return SalesOrderResponse.from(createdOrder);
        });
    }

    @Override
    public SalesOrderResponse completeSalesOrder(UUID orderId, UUID actingUserId) {
        ValidationUtils.requireNonNull(orderId, "orderId");

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId, RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_SALES_OFFICER);

            SalesOrder order = salesOrderDao.findByIdForUpdate(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("SalesOrder not found: " + orderId));

            if (order.getStatus() != SalesOrderStatus.AUTO_APPROVED
                    && order.getStatus() != SalesOrderStatus.APPROVED) {
                throw new InvalidStateTransitionException(
                        "SalesOrder " + order.getOrderNumber() + " cannot be completed from status " + order.getStatus());
            }

            // Deadlock-free deterministic locking: distinct productIds sorted ascending UUID
            Map<UUID, Integer> qtyByProduct = new TreeMap<>();
            for (SalesOrderItem item : order.getItems()) {
                qtyByProduct.merge(item.getProductId(), item.getQuantity(), Integer::sum);
            }

            Map<UUID, Product> lockedProducts = new TreeMap<>();
            for (Map.Entry<UUID, Integer> entry : qtyByProduct.entrySet()) {
                UUID productId = entry.getKey();
                int orderedQty = entry.getValue();
                Product locked = productDao.findByIdForUpdate(productId)
                        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
                if (locked.getAvailableQty() < orderedQty) {
                    throw new InsufficientStockException(
                            "Insufficient stock for SKU " + locked.getSkuCode()
                                    + ": available=" + locked.getAvailableQty() + ", requested=" + orderedQty);
                }
                lockedProducts.put(productId, locked);
            }

            List<Product> updatedProducts = new ArrayList<>();
            for (Map.Entry<UUID, Integer> entry : qtyByProduct.entrySet()) {
                Product updated = productDao.adjustStock(entry.getKey(), -entry.getValue());
                updatedProducts.add(updated);
            }

            SalesOrder completed = salesOrderDao.updateStatus(
                    orderId, SalesOrderStatus.COMPLETED, order.getApprovedBy());

            for (Product product : updatedProducts) {
                if (product.getAvailableQty() < product.getReorderPoint()
                        && !financialAlertDao.existsOpenAlert(product.getProductId(), AlertType.LOW_STOCK_ALERT)) {
                    FinancialAlert alert = new FinancialAlert();
                    alert.setAlertType(AlertType.LOW_STOCK_ALERT);
                    alert.setProductId(product.getProductId());
                    alert.setReferenceId(completed.getOrderId());
                    alert.setTitle("Low Stock Alert: " + product.getSkuCode());
                    alert.setMessage(String.format(
                            "Available stock (%d) dropped below reorder point (%d) after completing %s.",
                            product.getAvailableQty(), product.getReorderPoint(), completed.getOrderNumber()));
                    alert.setOldValue(BigDecimal.valueOf(product.getReorderPoint()));
                    alert.setNewValue(BigDecimal.valueOf(product.getAvailableQty()));
                    alert.setStatus(AlertStatus.OPEN);
                    financialAlertDao.create(alert);
                }
            }

            return SalesOrderResponse.from(completed);
        });
    }

    @Override
    public SalesOrderResponse cancelSalesOrder(UUID orderId, UUID actingUserId) {
        ValidationUtils.requireNonNull(orderId, "orderId");

        return transactionManager.executeInTransaction(() -> {
            AuthorizationSupport.requireActiveActorWithAnyRole(
                    userDao, actingUserId,
                    RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_SALES_OFFICER);

            SalesOrder order = salesOrderDao.findByIdForUpdate(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("SalesOrder not found: " + orderId));

            if (order.getStatus() != SalesOrderStatus.PENDING_APPROVAL
                    && order.getStatus() != SalesOrderStatus.AUTO_APPROVED
                    && order.getStatus() != SalesOrderStatus.APPROVED) {
                throw new InvalidStateTransitionException(
                        "SalesOrder " + order.getOrderNumber() + " cannot be cancelled from status " + order.getStatus());
            }

            SalesOrder cancelled = salesOrderDao.updateStatus(
                    orderId, SalesOrderStatus.CANCELLED, order.getApprovedBy());

            approvalRequestDao.rejectPendingForEntity(
                    ApprovalEntityType.SALES_ORDER, orderId, "SO Cancelled");

            return SalesOrderResponse.from(cancelled);
        });
    }

    @Override
    public SalesOrderResponse getSalesOrderById(UUID orderId) {
        ValidationUtils.requireNonNull(orderId, "orderId");
        return salesOrderDao.findById(orderId)
                .map(SalesOrderResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("SalesOrder not found: " + orderId));
    }

    @Override
    public List<SalesOrderResponse> getSalesOrders(SalesOrderStatus statusFilter) {
        return salesOrderDao.findAll(statusFilter).stream()
                .map(SalesOrderResponse::from)
                .toList();
    }
}
