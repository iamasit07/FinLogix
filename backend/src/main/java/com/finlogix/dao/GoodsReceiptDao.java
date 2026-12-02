package com.finlogix.dao;

import com.finlogix.beans.GoodsReceipt;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code goods_receipts} and
 * {@code goods_receipt_items}.
 */
public interface GoodsReceiptDao {

    GoodsReceipt create(GoodsReceipt goodsReceipt);

    Optional<GoodsReceipt> findById(UUID receiptId);

    Optional<GoodsReceipt> findByPoId(UUID poId);

    boolean existsByPoId(UUID poId);
}
