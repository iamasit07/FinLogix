package com.finlogix.stub;

import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.dao.PurchaseOrderDao;
import com.finlogix.enums.PurchaseOrderStatus;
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
 * Manual in-memory fake implementation of {@link PurchaseOrderDao}.
 */
public class InMemoryPurchaseOrderDao implements PurchaseOrderDao {

    private final Map<UUID, PurchaseOrder> store = new LinkedHashMap<>();

    public void clear() {
        store.clear();
    }

    @Override
    public PurchaseOrder create(PurchaseOrder purchaseOrder) {
        boolean duplicateNumber = store.values().stream()
                .anyMatch(po -> po.getPoNumber().equals(purchaseOrder.getPoNumber()));
        if (duplicateNumber) {
            throw new DuplicateResourceException("Duplicate po_number: " + purchaseOrder.getPoNumber());
        }
        if (purchaseOrder.getApprovedBy() != null
                && purchaseOrder.getApprovedBy().equals(purchaseOrder.getCreatedBy())) {
            throw new BusinessRuleException("Maker != Checker violated on PO.");
        }

        UUID poId = purchaseOrder.getPoId() != null ? purchaseOrder.getPoId() : UUID.randomUUID();
        OffsetDateTime createdAt = purchaseOrder.getCreatedAt() != null ? purchaseOrder.getCreatedAt() : OffsetDateTime.now();

        List<PurchaseOrderItem> storedItems = new ArrayList<>();
        if (purchaseOrder.getItems() != null) {
            for (PurchaseOrderItem item : purchaseOrder.getItems()) {
                UUID itemId = item.getPoItemId() != null ? item.getPoItemId() : UUID.randomUUID();
                BigDecimal computedLineTotal = MoneyUtils.multiply(
                        item.getUnitPrice(), BigDecimal.valueOf(item.getOrderedQty()));
                storedItems.add(new PurchaseOrderItem(
                        itemId,
                        poId,
                        item.getProductId(),
                        item.getOrderedQty(),
                        item.getUnitPrice(),
                        item.getBaselinePrice(),
                        computedLineTotal
                ));
            }
        }

        PurchaseOrder stored = new PurchaseOrder(
                poId,
                purchaseOrder.getPoNumber(),
                purchaseOrder.getVendorId(),
                purchaseOrder.getCreatedBy(),
                purchaseOrder.getApprovedBy(),
                purchaseOrder.getStatus(),
                purchaseOrder.getTotalAmount(),
                purchaseOrder.getExpectedDeliveryDate(),
                purchaseOrder.isRiskyVendorOrder(),
                purchaseOrder.getCancelReason(),
                createdAt,
                storedItems
        );
        store.put(poId, stored);
        return copy(stored);
    }

    @Override
    public Optional<PurchaseOrder> findById(UUID poId) {
        PurchaseOrder po = store.get(poId);
        return po == null ? Optional.empty() : Optional.of(copy(po));
    }

    @Override
    public Optional<PurchaseOrder> findByIdForUpdate(UUID poId) {
        return findById(poId);
    }

    @Override
    public Optional<PurchaseOrder> findByPoNumber(String poNumber) {
        return store.values().stream()
                .filter(po -> po.getPoNumber().equals(poNumber))
                .findFirst()
                .map(InMemoryPurchaseOrderDao::copy);
    }

    @Override
    public List<PurchaseOrder> findAll(PurchaseOrderStatus statusFilter) {
        return store.values().stream()
                .filter(po -> statusFilter == null || po.getStatus() == statusFilter)
                .sorted(Comparator.comparing(PurchaseOrder::getCreatedAt).reversed())
                .map(InMemoryPurchaseOrderDao::copy)
                .toList();
    }

    @Override
    public PurchaseOrder updateStatus(UUID poId,
                                      PurchaseOrderStatus status,
                                      UUID approvedBy,
                                      String cancelReason) {
        PurchaseOrder existing = store.get(poId);
        if (existing == null) {
            throw new ResourceNotFoundException("PurchaseOrder not found: " + poId);
        }
        if (approvedBy != null && approvedBy.equals(existing.getCreatedBy())) {
            throw new BusinessRuleException("Maker != Checker violated on PO.");
        }
        existing.setStatus(status);
        existing.setApprovedBy(approvedBy);
        existing.setCancelReason(cancelReason);
        return copy(existing);
    }

    private static PurchaseOrder copy(PurchaseOrder po) {
        List<PurchaseOrderItem> copiedItems = po.getItems().stream()
                .map(i -> new PurchaseOrderItem(
                        i.getPoItemId(),
                        i.getPoId(),
                        i.getProductId(),
                        i.getOrderedQty(),
                        i.getUnitPrice(),
                        i.getBaselinePrice(),
                        i.getLineTotal()))
                .toList();
        return new PurchaseOrder(
                po.getPoId(),
                po.getPoNumber(),
                po.getVendorId(),
                po.getCreatedBy(),
                po.getApprovedBy(),
                po.getStatus(),
                po.getTotalAmount(),
                po.getExpectedDeliveryDate(),
                po.isRiskyVendorOrder(),
                po.getCancelReason(),
                po.getCreatedAt(),
                copiedItems
        );
    }
}
