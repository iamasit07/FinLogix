package com.finlogix.dao.impl;

import com.finlogix.beans.PurchaseOrder;
import com.finlogix.beans.PurchaseOrderItem;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.PurchaseOrderDao;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link PurchaseOrderDao}.
 * Omits PostgreSQL generated column {@code line_total} on {@code INSERT}.
 */
public class JdbcPurchaseOrderDao extends BaseDao implements PurchaseOrderDao {

    private static final String PO_COLUMNS = """
            po_id, po_number, vendor_id, created_by, approved_by, status,
            total_amount, expected_delivery_date, is_risky_vendor_order, cancel_reason, created_at
            """;

    private static final String ITEM_COLUMNS = """
            po_item_id, po_id, product_id, ordered_qty, unit_price, baseline_price, line_total
            """;

    public JdbcPurchaseOrderDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public PurchaseOrder create(PurchaseOrder purchaseOrder) {
        String insertPoSql = """
                INSERT INTO purchase_orders (
                    po_id, po_number, vendor_id, created_by, approved_by, status,
                    total_amount, expected_delivery_date, is_risky_vendor_order, cancel_reason
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?,
                    ?, ?, ?, ?
                )
                RETURNING\s""" + PO_COLUMNS;
        String insertItemSql = """
                INSERT INTO purchase_order_items (
                    po_item_id, po_id, product_id, ordered_qty, unit_price, baseline_price
                )
                VALUES (COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?)
                """;
        return transactionManager.executeInTransaction(() -> withConnection(conn -> {
            PurchaseOrder created;
            try (PreparedStatement ps = conn.prepareStatement(insertPoSql)) {
                setUuid(ps, 1, purchaseOrder.getPoId());
                ps.setString(2, purchaseOrder.getPoNumber());
                setUuid(ps, 3, purchaseOrder.getVendorId());
                setUuid(ps, 4, purchaseOrder.getCreatedBy());
                setUuid(ps, 5, purchaseOrder.getApprovedBy());
                ps.setString(6, purchaseOrder.getStatus().name());
                setBigDecimal(ps, 7, purchaseOrder.getTotalAmount());
                setLocalDate(ps, 8, purchaseOrder.getExpectedDeliveryDate());
                ps.setBoolean(9, purchaseOrder.isRiskyVendorOrder());
                ps.setString(10, purchaseOrder.getCancelReason());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    created = mapPoRow(rs);
                }
            }

            if (purchaseOrder.getItems() != null && !purchaseOrder.getItems().isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement(insertItemSql)) {
                    for (PurchaseOrderItem item : purchaseOrder.getItems()) {
                        setUuid(ps, 1, item.getPoItemId());
                        setUuid(ps, 2, created.getPoId());
                        setUuid(ps, 3, item.getProductId());
                        ps.setInt(4, item.getOrderedQty());
                        setBigDecimal(ps, 5, item.getUnitPrice());
                        setBigDecimal(ps, 6, item.getBaselinePrice());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }
            created.setItems(fetchItemsForPo(conn, created.getPoId()));
            return created;
        }));
    }

    @Override
    public Optional<PurchaseOrder> findById(UUID poId) {
        String sql = "SELECT " + PO_COLUMNS + " FROM purchase_orders WHERE po_id = ?";
        return findSingleByUuid(sql, poId);
    }

    @Override
    public Optional<PurchaseOrder> findByIdForUpdate(UUID poId) {
        String sql = "SELECT " + PO_COLUMNS + " FROM purchase_orders WHERE po_id = ? FOR UPDATE";
        return findSingleByUuid(sql, poId);
    }

    @Override
    public Optional<PurchaseOrder> findByPoNumber(String poNumber) {
        String sql = "SELECT " + PO_COLUMNS + " FROM purchase_orders WHERE po_number = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, poNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    PurchaseOrder po = mapPoRow(rs);
                    po.setItems(fetchItemsForPo(conn, po.getPoId()));
                    return Optional.of(po);
                }
            }
        });
    }

    @Override
    public List<PurchaseOrder> findAll(PurchaseOrderStatus statusFilter) {
        String poSql = statusFilter == null
                ? "SELECT " + PO_COLUMNS + " FROM purchase_orders ORDER BY created_at DESC"
                : "SELECT " + PO_COLUMNS + " FROM purchase_orders WHERE status = ? ORDER BY created_at DESC";
        String itemsSql = "SELECT " + ITEM_COLUMNS + " FROM purchase_order_items ORDER BY po_item_id ASC";

        return withConnection(conn -> {
            Map<UUID, List<PurchaseOrderItem>> itemsByPo = new HashMap<>();
            try (PreparedStatement ps = conn.prepareStatement(itemsSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PurchaseOrderItem item = mapItemRow(rs);
                    itemsByPo.computeIfAbsent(item.getPoId(), ignored -> new ArrayList<>()).add(item);
                }
            }

            List<PurchaseOrder> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(poSql)) {
                if (statusFilter != null) {
                    ps.setString(1, statusFilter.name());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PurchaseOrder po = mapPoRow(rs);
                        po.setItems(itemsByPo.getOrDefault(po.getPoId(), List.of()));
                        results.add(po);
                    }
                }
            }
            return results;
        });
    }

    @Override
    public PurchaseOrder updateStatus(UUID poId,
                                      PurchaseOrderStatus status,
                                      UUID approvedBy,
                                      String cancelReason) {
        String sql = """
                UPDATE purchase_orders
                SET status = ?,
                    approved_by = ?,
                    cancel_reason = ?
                WHERE po_id = ?
                RETURNING\s""" + PO_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                setUuid(ps, 2, approvedBy);
                ps.setString(3, cancelReason);
                setUuid(ps, 4, poId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("PurchaseOrder not found: " + poId);
                    }
                    PurchaseOrder updated = mapPoRow(rs);
                    updated.setItems(fetchItemsForPo(conn, updated.getPoId()));
                    return updated;
                }
            }
        });
    }

    private Optional<PurchaseOrder> findSingleByUuid(String sql, UUID poId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, poId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    PurchaseOrder po = mapPoRow(rs);
                    po.setItems(fetchItemsForPo(conn, po.getPoId()));
                    return Optional.of(po);
                }
            }
        });
    }

    private List<PurchaseOrderItem> fetchItemsForPo(Connection conn, UUID poId) throws SQLException {
        String sql = "SELECT " + ITEM_COLUMNS + " FROM purchase_order_items WHERE po_id = ? ORDER BY po_item_id ASC";
        List<PurchaseOrderItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, poId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapItemRow(rs));
                }
            }
        }
        return items;
    }

    private PurchaseOrder mapPoRow(ResultSet rs) throws SQLException {
        return new PurchaseOrder(
                getUuid(rs, "po_id"),
                rs.getString("po_number"),
                getUuid(rs, "vendor_id"),
                getUuid(rs, "created_by"),
                getUuid(rs, "approved_by"),
                getEnum(rs, "status", PurchaseOrderStatus.class),
                getBigDecimal(rs, "total_amount"),
                getLocalDate(rs, "expected_delivery_date"),
                rs.getBoolean("is_risky_vendor_order"),
                rs.getString("cancel_reason"),
                getOffsetDateTime(rs, "created_at"),
                List.of()
        );
    }

    private PurchaseOrderItem mapItemRow(ResultSet rs) throws SQLException {
        return new PurchaseOrderItem(
                getUuid(rs, "po_item_id"),
                getUuid(rs, "po_id"),
                getUuid(rs, "product_id"),
                rs.getInt("ordered_qty"),
                getBigDecimal(rs, "unit_price"),
                getBigDecimal(rs, "baseline_price"),
                getBigDecimal(rs, "line_total")
        );
    }
}
