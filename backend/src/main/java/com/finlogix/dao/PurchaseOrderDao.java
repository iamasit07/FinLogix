package com.finlogix.dao;

import com.finlogix.beans.PurchaseOrder;
import com.finlogix.enums.PurchaseOrderStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code purchase_orders} and {@code purchase_order_items}.
 */
public interface PurchaseOrderDao {

    PurchaseOrder create(PurchaseOrder purchaseOrder);

    Optional<PurchaseOrder> findById(UUID poId);

    Optional<PurchaseOrder> findByIdForUpdate(UUID poId);

    Optional<PurchaseOrder> findByPoNumber(String poNumber);

    List<PurchaseOrder> findAll(PurchaseOrderStatus statusFilter);

    PurchaseOrder updateStatus(UUID poId,
                               PurchaseOrderStatus status,
                               UUID approvedBy,
                               String cancelReason);
}
