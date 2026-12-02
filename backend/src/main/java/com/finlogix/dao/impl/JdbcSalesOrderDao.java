package com.finlogix.dao.impl;

import com.finlogix.beans.SalesOrder;
import com.finlogix.beans.SalesOrderItem;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.SalesOrderDao;
import com.finlogix.enums.DeliveryMode;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.util.MoneyUtils;

import java.math.BigDecimal;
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
 * Plain JDBC implementation of {@link SalesOrderDao}.
 * Omits PostgreSQL generated columns {@code net_payable} and {@code line_total} on {@code INSERT}.
 */
public class JdbcSalesOrderDao extends BaseDao implements SalesOrderDao {

    private static final String SO_COLUMNS = """
            order_id, order_number, customer_id, created_by, approved_by,
            material_subtotal, discount_pct, discount_amount,
            delivery_mode, delivery_charge, net_payable, status, created_at
            """;

    private static final String SO_ITEM_COLUMNS = """
            order_item_id, order_id, product_id, quantity, unit_selling_price, unit_cost_snapshot, line_total
            """;

    public JdbcSalesOrderDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public SalesOrder create(SalesOrder salesOrder) {
        String insertOrderSql = """
                INSERT INTO sales_orders (
                    order_id, order_number, customer_id, created_by, approved_by,
                    material_subtotal, discount_pct, discount_amount,
                    delivery_mode, delivery_charge, status
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?
                )
                RETURNING\s""" + SO_COLUMNS;
        String insertItemSql = """
                INSERT INTO sales_order_items (
                    order_item_id, order_id, product_id, quantity, unit_selling_price, unit_cost_snapshot
                )
                VALUES (COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?)
                """;
        return transactionManager.executeInTransaction(() -> withConnection(conn -> {
            SalesOrder created;
            try (PreparedStatement ps = conn.prepareStatement(insertOrderSql)) {
                setUuid(ps, 1, salesOrder.getOrderId());
                ps.setString(2, salesOrder.getOrderNumber());
                setUuid(ps, 3, salesOrder.getCustomerId());
                setUuid(ps, 4, salesOrder.getCreatedBy());
                setUuid(ps, 5, salesOrder.getApprovedBy());
                setBigDecimal(ps, 6, salesOrder.getMaterialSubtotal());
                setBigDecimal(ps, 7, salesOrder.getDiscountPct());
                setBigDecimal(ps, 8, salesOrder.getDiscountAmount());
                ps.setString(9, salesOrder.getDeliveryMode().name());
                setBigDecimal(ps, 10, salesOrder.getDeliveryCharge());
                ps.setString(11, salesOrder.getStatus().name());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    created = mapOrderRow(rs);
                }
            }

            if (salesOrder.getItems() != null && !salesOrder.getItems().isEmpty()) {
                try (PreparedStatement ps = conn.prepareStatement(insertItemSql)) {
                    for (SalesOrderItem item : salesOrder.getItems()) {
                        setUuid(ps, 1, item.getOrderItemId());
                        setUuid(ps, 2, created.getOrderId());
                        setUuid(ps, 3, item.getProductId());
                        ps.setInt(4, item.getQuantity());
                        setBigDecimal(ps, 5, item.getUnitSellingPrice());
                        setBigDecimal(ps, 6, item.getUnitCostSnapshot());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }
            created.setItems(fetchItemsForOrder(conn, created.getOrderId()));
            return created;
        }));
    }

    @Override
    public Optional<SalesOrder> findById(UUID orderId) {
        String sql = "SELECT " + SO_COLUMNS + " FROM sales_orders WHERE order_id = ?";
        return findSingleByUuid(sql, orderId);
    }

    @Override
    public Optional<SalesOrder> findByIdForUpdate(UUID orderId) {
        String sql = "SELECT " + SO_COLUMNS + " FROM sales_orders WHERE order_id = ? FOR UPDATE";
        return findSingleByUuid(sql, orderId);
    }

    @Override
    public Optional<SalesOrder> findByOrderNumber(String orderNumber) {
        String sql = "SELECT " + SO_COLUMNS + " FROM sales_orders WHERE order_number = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, orderNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    SalesOrder order = mapOrderRow(rs);
                    order.setItems(fetchItemsForOrder(conn, order.getOrderId()));
                    return Optional.of(order);
                }
            }
        });
    }

    @Override
    public List<SalesOrder> findAll(SalesOrderStatus statusFilter) {
        String orderSql = statusFilter == null
                ? "SELECT " + SO_COLUMNS + " FROM sales_orders ORDER BY created_at DESC"
                : "SELECT " + SO_COLUMNS + " FROM sales_orders WHERE status = ? ORDER BY created_at DESC";
        String itemsSql = "SELECT " + SO_ITEM_COLUMNS + " FROM sales_order_items ORDER BY order_item_id ASC";

        return withConnection(conn -> {
            Map<UUID, List<SalesOrderItem>> itemsByOrder = new HashMap<>();
            try (PreparedStatement ps = conn.prepareStatement(itemsSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SalesOrderItem item = mapItemRow(rs);
                    itemsByOrder.computeIfAbsent(item.getOrderId(), ignored -> new ArrayList<>()).add(item);
                }
            }

            List<SalesOrder> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(orderSql)) {
                if (statusFilter != null) {
                    ps.setString(1, statusFilter.name());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        SalesOrder order = mapOrderRow(rs);
                        order.setItems(itemsByOrder.getOrDefault(order.getOrderId(), List.of()));
                        results.add(order);
                    }
                }
            }
            return results;
        });
    }

    @Override
    public BigDecimal calculateOpenCustomerExposure(UUID customerId) {
        String sql = """
                SELECT COALESCE(SUM(net_payable), 0.00) AS open_exposure
                FROM sales_orders
                WHERE customer_id = ?
                  AND status NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED')
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, customerId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return MoneyUtils.orZero(getBigDecimal(rs, "open_exposure"));
                }
            }
        });
    }

    @Override
    public SalesOrder updateStatus(UUID orderId, SalesOrderStatus status, UUID approvedBy) {
        String sql = """
                UPDATE sales_orders
                SET status = ?,
                    approved_by = ?
                WHERE order_id = ?
                RETURNING\s""" + SO_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, status.name());
                setUuid(ps, 2, approvedBy);
                setUuid(ps, 3, orderId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("SalesOrder not found: " + orderId);
                    }
                    SalesOrder updated = mapOrderRow(rs);
                    updated.setItems(fetchItemsForOrder(conn, updated.getOrderId()));
                    return updated;
                }
            }
        });
    }

    private Optional<SalesOrder> findSingleByUuid(String sql, UUID orderId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, orderId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    SalesOrder order = mapOrderRow(rs);
                    order.setItems(fetchItemsForOrder(conn, order.getOrderId()));
                    return Optional.of(order);
                }
            }
        });
    }

    private List<SalesOrderItem> fetchItemsForOrder(Connection conn, UUID orderId) throws SQLException {
        String sql = "SELECT " + SO_ITEM_COLUMNS + " FROM sales_order_items WHERE order_id = ? ORDER BY order_item_id ASC";
        List<SalesOrderItem> items = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapItemRow(rs));
                }
            }
        }
        return items;
    }

    private SalesOrder mapOrderRow(ResultSet rs) throws SQLException {
        return new SalesOrder(
                getUuid(rs, "order_id"),
                rs.getString("order_number"),
                getUuid(rs, "customer_id"),
                getUuid(rs, "created_by"),
                getUuid(rs, "approved_by"),
                getBigDecimal(rs, "material_subtotal"),
                getBigDecimal(rs, "discount_pct"),
                getBigDecimal(rs, "discount_amount"),
                getEnum(rs, "delivery_mode", DeliveryMode.class),
                getBigDecimal(rs, "delivery_charge"),
                getBigDecimal(rs, "net_payable"),
                getEnum(rs, "status", SalesOrderStatus.class),
                getOffsetDateTime(rs, "created_at"),
                List.of()
        );
    }

    private SalesOrderItem mapItemRow(ResultSet rs) throws SQLException {
        return new SalesOrderItem(
                getUuid(rs, "order_item_id"),
                getUuid(rs, "order_id"),
                getUuid(rs, "product_id"),
                rs.getInt("quantity"),
                getBigDecimal(rs, "unit_selling_price"),
                getBigDecimal(rs, "unit_cost_snapshot"),
                getBigDecimal(rs, "line_total")
        );
    }
}
