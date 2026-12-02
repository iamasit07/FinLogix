package com.finlogix.stub;

import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.SalesOrderItem;
import com.finlogix.dao.SalesOrderDao;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.util.MoneyUtils;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link SalesOrderDao}.
 */
public class InMemorySalesOrderDao implements SalesOrderDao {

    private final Map<UUID, SalesOrder> store = new LinkedHashMap<>();

    public void clear() {
        store.clear();
    }

    @Override
    public SalesOrder create(SalesOrder salesOrder) {
        boolean duplicateNumber = store.values().stream()
                .anyMatch(o -> o.getOrderNumber().equals(salesOrder.getOrderNumber()));
        if (duplicateNumber) {
            throw new DuplicateResourceException("Duplicate order_number: " + salesOrder.getOrderNumber());
        }
        if (salesOrder.getApprovedBy() != null
                && salesOrder.getApprovedBy().equals(salesOrder.getCreatedBy())) {
            throw new BusinessRuleException("Maker != Checker violated on SalesOrder.");
        }

        UUID orderId = salesOrder.getOrderId() != null ? salesOrder.getOrderId() : UUID.randomUUID();
        OffsetDateTime createdAt = salesOrder.getCreatedAt() != null ? salesOrder.getCreatedAt() : OffsetDateTime.now();

        List<SalesOrderItem> storedItems = new ArrayList<>();
        if (salesOrder.getItems() != null) {
            for (SalesOrderItem item : salesOrder.getItems()) {
                UUID itemId = item.getOrderItemId() != null ? item.getOrderItemId() : UUID.randomUUID();
                BigDecimal lineTotal = MoneyUtils.multiply(
                        item.getUnitSellingPrice(), BigDecimal.valueOf(item.getQuantity()));
                storedItems.add(new SalesOrderItem(
                        itemId,
                        orderId,
                        item.getProductId(),
                        item.getQuantity(),
                        item.getUnitSellingPrice(),
                        item.getUnitCostSnapshot(),
                        lineTotal
                ));
            }
        }

        BigDecimal netPayable = MoneyUtils.scale(
                MoneyUtils.orZero(salesOrder.getMaterialSubtotal())
                        .subtract(MoneyUtils.orZero(salesOrder.getDiscountAmount()))
                        .add(MoneyUtils.orZero(salesOrder.getDeliveryCharge()))
        );

        SalesOrder stored = new SalesOrder(
                orderId,
                salesOrder.getOrderNumber(),
                salesOrder.getCustomerId(),
                salesOrder.getCreatedBy(),
                salesOrder.getApprovedBy(),
                MoneyUtils.scale(salesOrder.getMaterialSubtotal()),
                MoneyUtils.scale(salesOrder.getDiscountPct()),
                MoneyUtils.scale(salesOrder.getDiscountAmount()),
                salesOrder.getDeliveryMode(),
                MoneyUtils.scale(salesOrder.getDeliveryCharge()),
                netPayable,
                salesOrder.getStatus(),
                createdAt,
                storedItems
        );
        store.put(orderId, stored);
        return copy(stored);
    }

    @Override
    public Optional<SalesOrder> findById(UUID orderId) {
        SalesOrder order = store.get(orderId);
        return order == null ? Optional.empty() : Optional.of(copy(order));
    }

    @Override
    public Optional<SalesOrder> findByIdForUpdate(UUID orderId) {
        return findById(orderId);
    }

    @Override
    public Optional<SalesOrder> findByOrderNumber(String orderNumber) {
        return store.values().stream()
                .filter(o -> o.getOrderNumber().equals(orderNumber))
                .findFirst()
                .map(InMemorySalesOrderDao::copy);
    }

    @Override
    public List<SalesOrder> findAll(SalesOrderStatus statusFilter) {
        return store.values().stream()
                .filter(o -> statusFilter == null || o.getStatus() == statusFilter)
                .sorted(Comparator.comparing(SalesOrder::getCreatedAt).reversed())
                .map(InMemorySalesOrderDao::copy)
                .toList();
    }

    @Override
    public BigDecimal calculateOpenCustomerExposure(UUID customerId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (SalesOrder order : store.values()) {
            if (order.getCustomerId().equals(customerId)
                    && order.getStatus() != SalesOrderStatus.COMPLETED
                    && order.getStatus() != SalesOrderStatus.CANCELLED
                    && order.getStatus() != SalesOrderStatus.REJECTED) {
                sum = sum.add(MoneyUtils.orZero(order.getNetPayable()));
            }
        }
        return MoneyUtils.scale(sum);
    }

    @Override
    public SalesOrder updateStatus(UUID orderId, SalesOrderStatus status, UUID approvedBy) {
        SalesOrder existing = store.get(orderId);
        if (existing == null) {
            throw new ResourceNotFoundException("SalesOrder not found: " + orderId);
        }
        if (approvedBy != null && approvedBy.equals(existing.getCreatedBy())) {
            throw new BusinessRuleException("Maker != Checker violated on SalesOrder.");
        }
        existing.setStatus(status);
        existing.setApprovedBy(approvedBy);
        return copy(existing);
    }

    private static SalesOrder copy(SalesOrder o) {
        List<SalesOrderItem> copiedItems = o.getItems().stream()
                .map(i -> new SalesOrderItem(
                        i.getOrderItemId(),
                        i.getOrderId(),
                        i.getProductId(),
                        i.getQuantity(),
                        i.getUnitSellingPrice(),
                        i.getUnitCostSnapshot(),
                        i.getLineTotal()))
                .toList();
        return new SalesOrder(
                o.getOrderId(),
                o.getOrderNumber(),
                o.getCustomerId(),
                o.getCreatedBy(),
                o.getApprovedBy(),
                o.getMaterialSubtotal(),
                o.getDiscountPct(),
                o.getDiscountAmount(),
                o.getDeliveryMode(),
                o.getDeliveryCharge(),
                o.getNetPayable(),
                o.getStatus(),
                o.getCreatedAt(),
                copiedItems
        );
    }
}
