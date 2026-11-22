package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.PurchaseOrder;
import com.northstarcoders.finlogix.model.PurchaseOrderItem;
import com.northstarcoders.finlogix.model.enums.PoStatus;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderDao {
    PurchaseOrder create(Connection conn, PurchaseOrder po, List<PurchaseOrderItem> items);
    Optional<PurchaseOrder> findByIdWithItems(long poId);
    Optional<PurchaseOrder> findByPoNumber(String poNumber);
    List<PurchaseOrder> findByStatus(PoStatus status);
    void approve(Connection conn, long poId, long approvedByUserId);
    void reject(Connection conn, long poId, long reviewedByUserId);
    void markReceived(Connection conn, long poId);
    void cancel(Connection conn, long poId, String cancelReason);
}
