package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.GoodsReceipt;
import com.northstarcoders.finlogix.model.GoodsReceiptItem;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface GoodsReceiptDao {
    GoodsReceipt create(Connection conn, GoodsReceipt receipt, List<GoodsReceiptItem> items);
    Optional<GoodsReceipt> findByPoIdWithItems(long poId);
    List<GoodsReceipt> findLateDeliveries(int minDelayDays);
}
