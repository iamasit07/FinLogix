package com.finlogix.dao.impl;

import com.finlogix.beans.GoodsReceipt;
import com.finlogix.beans.GoodsReceiptItem;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.GoodsReceiptDao;
import com.finlogix.enums.GoodsReceiptIssueTag;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link GoodsReceiptDao}.
 * Omits PostgreSQL generated column {@code usable_qty} on {@code INSERT}.
 */
public class JdbcGoodsReceiptDao extends BaseDao implements GoodsReceiptDao {

    private static final String RECEIPT_COLUMNS = """
            receipt_id, po_id, received_by, receipt_ref_number, document_url,
            actual_received_date, delay_days, remarks, created_at
            """;

    private static final String RECEIPT_ITEM_COLUMNS = """
            receipt_item_id, receipt_id, po_item_id, received_qty, damaged_qty, usable_qty, issue_tag
            """;

    public JdbcGoodsReceiptDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public GoodsReceipt create(GoodsReceipt goodsReceipt) {
        String insertSql = """
                INSERT INTO goods_receipts (
                    receipt_id, po_id, received_by, receipt_ref_number, document_url,
                    actual_received_date, delay_days, remarks
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?,
                    ?, ?, ?
                )
                RETURNING\s""" + RECEIPT_COLUMNS;
        String insertItemSql = """
                INSERT INTO goods_receipt_items (
                    receipt_item_id, receipt_id, po_item_id, received_qty, damaged_qty, issue_tag
                )
                VALUES (COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?)
                """;
        return transactionManager.executeInTransaction(() -> withConnection(conn -> {
            GoodsReceipt created;
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                setUuid(ps, 1, goodsReceipt.getReceiptId());
                setUuid(ps, 2, goodsReceipt.getPoId());
                setUuid(ps, 3, goodsReceipt.getReceivedBy());
                ps.setString(4, goodsReceipt.getReceiptRefNumber());
                ps.setString(5, goodsReceipt.getDocumentUrl());
                setLocalDate(ps, 6, goodsReceipt.getActualReceivedDate());
                ps.setInt(7, goodsReceipt.getDelayDays());
                ps.setString(8, goodsReceipt.getRemarks());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    created = mapRow(rs);
                }
            }

            if (goodsReceipt.getItems() != null && !goodsReceipt.getItems().isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement(insertItemSql)) {
                    for (GoodsReceiptItem item : goodsReceipt.getItems()) {
                        setUuid(ps, 1, item.getReceiptItemId());
                        setUuid(ps, 2, created.getReceiptId());
                        setUuid(ps, 3, item.getPoItemId());
                        ps.setInt(4, item.getReceivedQty());
                        ps.setInt(5, item.getDamagedQty());
                        GoodsReceiptIssueTag tag = item.getIssueTag() != null
                                ? item.getIssueTag()
                                : GoodsReceiptIssueTag.NONE;
                        ps.setString(6, tag.name());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }
            created.setItems(fetchItemsForReceipt(conn, created.getReceiptId()));
            return created;
        }));
    }

    @Override
    public Optional<GoodsReceipt> findById(UUID receiptId) {
        String sql = "SELECT " + RECEIPT_COLUMNS + " FROM goods_receipts WHERE receipt_id = ?";
        return findSingleByUuid(sql, receiptId);
    }

    @Override
    public Optional<GoodsReceipt> findByPoId(UUID poId) {
        String sql = "SELECT " + RECEIPT_COLUMNS + " FROM goods_receipts WHERE po_id = ?";
        return findSingleByUuid(sql, poId);
    }

    @Override
    public boolean existsByPoId(UUID poId) {
        String sql = "SELECT 1 FROM goods_receipts WHERE po_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, poId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    private Optional<GoodsReceipt> findSingleByUuid(String sql, UUID id) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    GoodsReceipt gr = mapRow(rs);
                    gr.setItems(fetchItemsForReceipt(conn, gr.getReceiptId()));
                    return Optional.of(gr);
                }
            }
        });
    }

    private List<GoodsReceiptItem> fetchItemsForReceipt(Connection conn, UUID receiptId) throws SQLException {
        String sql = "SELECT " + RECEIPT_ITEM_COLUMNS + " FROM goods_receipt_items WHERE receipt_id = ? ORDER BY receipt_item_id ASC";
        List<GoodsReceiptItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, receiptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapItemRow(rs));
                }
            }
        }
        return items;
    }

    private GoodsReceipt mapRow(ResultSet rs) throws SQLException {
        return new GoodsReceipt(
                getUuid(rs, "receipt_id"),
                getUuid(rs, "po_id"),
                getUuid(rs, "received_by"),
                rs.getString("receipt_ref_number"),
                rs.getString("document_url"),
                getLocalDate(rs, "actual_received_date"),
                rs.getInt("delay_days"),
                rs.getString("remarks"),
                getOffsetDateTime(rs, "created_at"),
                List.of()
        );
    }

    private GoodsReceiptItem mapItemRow(ResultSet rs) throws SQLException {
        return new GoodsReceiptItem(
                getUuid(rs, "receipt_item_id"),
                getUuid(rs, "receipt_id"),
                getUuid(rs, "po_item_id"),
                rs.getInt("received_qty"),
                rs.getInt("damaged_qty"),
                rs.getInt("usable_qty"),
                getEnum(rs, "issue_tag", GoodsReceiptIssueTag.class)
        );
    }
}
