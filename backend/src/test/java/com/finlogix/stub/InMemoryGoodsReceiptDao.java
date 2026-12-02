package com.finlogix.stub;

import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.dao.GoodsReceiptDao;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link GoodsReceiptDao}.
 */
public class InMemoryGoodsReceiptDao implements GoodsReceiptDao {

    private final Map<UUID, GoodsReceipt> store = new LinkedHashMap<>();

    public void clear() {
        store.clear();
    }

    @Override
    public GoodsReceipt create(GoodsReceipt goodsReceipt) {
        if (existsByPoId(goodsReceipt.getPoId())) {
            throw new DuplicateResourceException("Goods receipt already exists for PO: " + goodsReceipt.getPoId());
        }
        UUID receiptId = goodsReceipt.getReceiptId() != null ? goodsReceipt.getReceiptId() : UUID.randomUUID();
        OffsetDateTime createdAt = goodsReceipt.getCreatedAt() != null ? goodsReceipt.getCreatedAt() : OffsetDateTime.now();

        List<GoodsReceiptItem> storedItems = new ArrayList<>();
        if (goodsReceipt.getItems() != null) {
            for (GoodsReceiptItem item : goodsReceipt.getItems()) {
                if (item.getReceivedQty() < 0 || item.getDamagedQty() < 0
                        || item.getDamagedQty() > item.getReceivedQty()) {
                    throw new BusinessRuleException("GRN item quantities violate CHECK constraints.");
                }
                UUID itemId = item.getReceiptItemId() != null ? item.getReceiptItemId() : UUID.randomUUID();
                int usableQty = item.getReceivedQty() - item.getDamagedQty();
                GoodsReceiptIssueTag tag = item.getIssueTag() != null
                        ? item.getIssueTag()
                        : GoodsReceiptIssueTag.NONE;
                storedItems.add(new GoodsReceiptItem(
                        itemId,
                        receiptId,
                        item.getPoItemId(),
                        item.getReceivedQty(),
                        item.getDamagedQty(),
                        usableQty,
                        tag
                ));
            }
        }

        GoodsReceipt stored = new GoodsReceipt(
                receiptId,
                goodsReceipt.getPoId(),
                goodsReceipt.getReceivedBy(),
                goodsReceipt.getReceiptRefNumber(),
                goodsReceipt.getDocumentUrl(),
                goodsReceipt.getActualReceivedDate(),
                goodsReceipt.getDelayDays(),
                goodsReceipt.getRemarks(),
                createdAt,
                storedItems
        );
        store.put(receiptId, stored);
        return copy(stored);
    }

    @Override
    public Optional<GoodsReceipt> findById(UUID receiptId) {
        GoodsReceipt gr = store.get(receiptId);
        return gr == null ? Optional.empty() : Optional.of(copy(gr));
    }

    @Override
    public Optional<GoodsReceipt> findByPoId(UUID poId) {
        return store.values().stream()
                .filter(gr -> gr.getPoId().equals(poId))
                .findFirst()
                .map(InMemoryGoodsReceiptDao::copy);
    }

    @Override
    public boolean existsByPoId(UUID poId) {
        return store.values().stream().anyMatch(gr -> gr.getPoId().equals(poId));
    }

    public List<GoodsReceipt> findAll() {
        return store.values().stream().map(InMemoryGoodsReceiptDao::copy).toList();
    }

    private static GoodsReceipt copy(GoodsReceipt gr) {
        List<GoodsReceiptItem> copiedItems = gr.getItems().stream()
                .map(i -> new GoodsReceiptItem(
                        i.getReceiptItemId(),
                        i.getReceiptId(),
                        i.getPoItemId(),
                        i.getReceivedQty(),
                        i.getDamagedQty(),
                        i.getUsableQty(),
                        i.getIssueTag()))
                .toList();
        return new GoodsReceipt(
                gr.getReceiptId(),
                gr.getPoId(),
                gr.getReceivedBy(),
                gr.getReceiptRefNumber(),
                gr.getDocumentUrl(),
                gr.getActualReceivedDate(),
                gr.getDelayDays(),
                gr.getRemarks(),
                gr.getCreatedAt(),
                copiedItems
        );
    }
}
