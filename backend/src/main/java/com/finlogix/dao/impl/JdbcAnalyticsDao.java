package com.finlogix.dao.impl;

import com.finlogix.config.TransactionManager;
import com.finlogix.dao.AnalyticsDao;
import com.finlogix.dao.BaseDao;
import com.finlogix.dto.CategoryValuationDto;
import com.finlogix.dto.CustomerCreditAuditDto;
import com.finlogix.dto.SkuTraceabilityDto;
import com.finlogix.dto.SkuTraceabilityDto.GoodsReceiptTraceEntry;
import com.finlogix.dto.SkuTraceabilityDto.PurchaseTraceEntry;
import com.finlogix.dto.SkuTraceabilityDto.SalesTraceEntry;
import com.finlogix.dto.SkuUnitEconomicsDto;
import com.finlogix.dto.VendorSpendDto;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.enums.GoodsReceiptIssueTag;
import com.finlogix.enums.PurchaseOrderStatus;
import com.finlogix.enums.ReliabilityStatus;
import com.finlogix.enums.SalesOrderStatus;
import com.finlogix.util.MoneyUtils;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link AnalyticsDao} querying PostgreSQL cross-table aggregations.
 */
public class JdbcAnalyticsDao extends BaseDao implements AnalyticsDao {

    public JdbcAnalyticsDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public List<CategoryValuationDto> findCategoryValuations() {
        String sql = """
                SELECT
                    sport_category,
                    COUNT(*) AS product_count,
                    COALESCE(SUM(available_qty), 0) AS total_units,
                    COALESCE(SUM(available_qty * landed_cost), 0) AS landed_value,
                    COALESCE(SUM(available_qty * selling_price), 0) AS catalog_value
                FROM products
                GROUP BY sport_category
                ORDER BY landed_value DESC, sport_category ASC
                """;
        return withConnection(conn -> {
            List<CategoryValuationDto> rows = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal landed = MoneyUtils.orZero(getBigDecimal(rs, "landed_value"));
                    BigDecimal catalog = MoneyUtils.orZero(getBigDecimal(rs, "catalog_value"));
                    BigDecimal embeddedProfit = MoneyUtils.max(MoneyUtils.ZERO, MoneyUtils.scale(catalog.subtract(landed)));
                    BigDecimal marginPct = computeMarginPct(catalog, landed);
                    rows.add(new CategoryValuationDto(
                            rs.getString("sport_category"),
                            rs.getLong("product_count"),
                            rs.getLong("total_units"),
                            landed,
                            catalog,
                            embeddedProfit,
                            marginPct
                    ));
                }
            }
            return rows;
        });
    }

    @Override
    public List<SkuUnitEconomicsDto> findSkuUnitEconomics() {
        String sql = """
                SELECT
                    product_id,
                    sku_code,
                    product_name,
                    sport_category,
                    available_qty,
                    reorder_point,
                    landed_cost,
                    selling_price,
                    is_active
                FROM products
                ORDER BY sku_code ASC
                """;
        return withConnection(conn -> {
            List<SkuUnitEconomicsDto> rows = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int availableQty = rs.getInt("available_qty");
                    int reorderPoint = rs.getInt("reorder_point");
                    boolean active = rs.getBoolean("is_active");
                    BigDecimal landedCost = MoneyUtils.orZero(getBigDecimal(rs, "landed_cost"));
                    BigDecimal sellingPrice = MoneyUtils.orZero(getBigDecimal(rs, "selling_price"));
                    BigDecimal qty = BigDecimal.valueOf(availableQty);
                    rows.add(new SkuUnitEconomicsDto(
                            getUuid(rs, "product_id"),
                            rs.getString("sku_code"),
                            rs.getString("product_name"),
                            rs.getString("sport_category"),
                            availableQty,
                            reorderPoint,
                            landedCost,
                            sellingPrice,
                            computeMarginPct(sellingPrice, landedCost),
                            MoneyUtils.multiply(qty, landedCost),
                            MoneyUtils.multiply(qty, sellingPrice),
                            active && availableQty < reorderPoint,
                            active
                    ));
                }
            }
            return rows;
        });
    }

    @Override
    public BigDecimal calculateDiscountLeakage() {
        String sql = """
                SELECT COALESCE(SUM(discount_amount), 0) AS discount_leakage
                FROM sales_orders
                WHERE status NOT IN ('CANCELLED', 'REJECTED')
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? MoneyUtils.orZero(getBigDecimal(rs, "discount_leakage")) : MoneyUtils.ZERO;
            }
        });
    }

    @Override
    public List<VendorSpendDto> findVendorSpendBreakdown() {
        String sql = """
                SELECT
                    v.vendor_id,
                    v.legal_name,
                    v.is_active,
                    COALESCE(po_agg.po_count, 0) AS po_count,
                    COALESCE(po_agg.committed_spend, 0) AS committed_spend,
                    COALESCE(vr.delivered_orders, 0) AS delivered_orders,
                    COALESCE(vr.on_time_rate_pct, 100.00) AS on_time_rate_pct,
                    COALESCE(vr.defect_rate_pct, 0.00) AS defect_rate_pct,
                    COALESCE(vr.total_damage_loss_inr, 0.00) AS total_damage_loss_inr,
                    COALESCE(vr.reliability_status, 'RELIABLE') AS reliability_status
                FROM vendors v
                LEFT JOIN v_vendor_reliability vr ON vr.vendor_id = v.vendor_id
                LEFT JOIN (
                    SELECT
                        vendor_id,
                        COUNT(*) AS po_count,
                        COALESCE(SUM(total_amount), 0) AS committed_spend
                    FROM purchase_orders
                    WHERE status NOT IN ('CANCELLED', 'REJECTED')
                    GROUP BY vendor_id
                ) po_agg ON po_agg.vendor_id = v.vendor_id
                ORDER BY committed_spend DESC, v.legal_name ASC
                """;
        return withConnection(conn -> {
            List<VendorSpendDto> rawRows = new ArrayList<>();
            BigDecimal totalSpend = MoneyUtils.ZERO;
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal committedSpend = MoneyUtils.orZero(getBigDecimal(rs, "committed_spend"));
                    totalSpend = totalSpend.add(committedSpend);
                    rawRows.add(new VendorSpendDto(
                            getUuid(rs, "vendor_id"),
                            rs.getString("legal_name"),
                            rs.getBoolean("is_active"),
                            rs.getLong("po_count"),
                            committedSpend,
                            MoneyUtils.ZERO,
                            rs.getLong("delivered_orders"),
                            MoneyUtils.orZero(getBigDecimal(rs, "on_time_rate_pct")),
                            MoneyUtils.orZero(getBigDecimal(rs, "defect_rate_pct")),
                            MoneyUtils.orZero(getBigDecimal(rs, "total_damage_loss_inr")),
                            getEnum(rs, "reliability_status", ReliabilityStatus.class)
                    ));
                }
            }
            if (MoneyUtils.isZero(totalSpend)) {
                return rawRows;
            }
            List<VendorSpendDto> withShares = new ArrayList<>(rawRows.size());
            for (VendorSpendDto row : rawRows) {
                BigDecimal sharePct = MoneyUtils.divide(
                        row.getCommittedSpend().multiply(MoneyUtils.ONE_HUNDRED), totalSpend);
                withShares.add(new VendorSpendDto(
                        row.getVendorId(),
                        row.getLegalName(),
                        row.isActive(),
                        row.getPoCount(),
                        row.getCommittedSpend(),
                        sharePct,
                        row.getDeliveredOrders(),
                        row.getOnTimeRatePct(),
                        row.getDefectRatePct(),
                        row.getTotalDamageLossInr(),
                        row.getReliabilityStatus()
                ));
            }
            return withShares;
        });
    }

    @Override
    public List<CustomerCreditAuditDto> findCustomerCreditAudits() {
        String sql = """
                SELECT
                    c.customer_id,
                    c.company_name,
                    c.customer_type,
                    c.status,
                    c.credit_limit,
                    COALESCE(so_agg.open_exposure, 0) AS open_exposure,
                    COALESCE(so_agg.open_order_count, 0) AS open_order_count,
                    COALESCE(so_agg.cumulative_discount_granted, 0) AS cumulative_discount_granted
                FROM customers c
                LEFT JOIN (
                    SELECT
                        customer_id,
                        COALESCE(SUM(CASE
                            WHEN status NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED') THEN net_payable
                            ELSE 0
                        END), 0) AS open_exposure,
                        COUNT(CASE
                            WHEN status NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED') THEN 1
                            ELSE NULL
                        END) AS open_order_count,
                        COALESCE(SUM(CASE
                            WHEN status NOT IN ('CANCELLED', 'REJECTED') THEN discount_amount
                            ELSE 0
                        END), 0) AS cumulative_discount_granted
                    FROM sales_orders
                    GROUP BY customer_id
                ) so_agg ON so_agg.customer_id = c.customer_id
                WHERE c.customer_type = 'B2B'
                ORDER BY open_exposure DESC, c.company_name ASC
                """;
        return withConnection(conn -> {
            List<CustomerCreditAuditDto> rows = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal creditLimit = MoneyUtils.orZero(getBigDecimal(rs, "credit_limit"));
                    BigDecimal openExposure = MoneyUtils.orZero(getBigDecimal(rs, "open_exposure"));
                    BigDecimal remainingHeadroom = MoneyUtils.scale(creditLimit.subtract(openExposure));
                    BigDecimal utilizationPct = MoneyUtils.isPositive(creditLimit)
                            ? MoneyUtils.divide(openExposure.multiply(MoneyUtils.ONE_HUNDRED), creditLimit)
                            : MoneyUtils.ZERO;
                    rows.add(new CustomerCreditAuditDto(
                            getUuid(rs, "customer_id"),
                            rs.getString("company_name"),
                            getEnum(rs, "customer_type", CustomerType.class),
                            getEnum(rs, "status", CustomerStatus.class),
                            creditLimit,
                            openExposure,
                            remainingHeadroom,
                            utilizationPct,
                            MoneyUtils.orZero(getBigDecimal(rs, "cumulative_discount_granted")),
                            rs.getLong("open_order_count")
                    ));
                }
            }
            return rows;
        });
    }

    @Override
    public long countActiveProducts() {
        return queryCount("SELECT COUNT(*) AS cnt FROM products WHERE is_active = TRUE");
    }

    @Override
    public long countLowStockProducts() {
        return queryCount("SELECT COUNT(*) AS cnt FROM products WHERE is_active = TRUE AND available_qty < reorder_point");
    }

    @Override
    public long countOpenAlerts() {
        return queryCount("SELECT COUNT(*) AS cnt FROM financial_alerts WHERE status = 'OPEN'");
    }

    @Override
    public long countPendingApprovals() {
        return queryCount("SELECT COUNT(*) AS cnt FROM approval_requests WHERE status = 'PENDING'");
    }

    @Override
    public Optional<SkuTraceabilityDto> findSkuTraceability(UUID productId) {
        String productSql = """
                SELECT
                    product_id, sku_code, product_name, brand, sport_category, size_spec, unit_of_measure,
                    available_qty, safety_buffer, reorder_point, landed_cost, selling_price, is_active
                FROM products
                WHERE product_id = ?
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(productSql)) {
                setUuid(ps, 1, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    int availableQty = rs.getInt("available_qty");
                    int safetyBuffer = rs.getInt("safety_buffer");
                    int reorderPoint = rs.getInt("reorder_point");
                    boolean active = rs.getBoolean("is_active");
                    BigDecimal landedCost = MoneyUtils.orZero(getBigDecimal(rs, "landed_cost"));
                    BigDecimal sellingPrice = MoneyUtils.orZero(getBigDecimal(rs, "selling_price"));
                    BigDecimal unitMarginPct = computeMarginPct(sellingPrice, landedCost);
                    BigDecimal lockedCapital = MoneyUtils.multiply(BigDecimal.valueOf(availableQty), landedCost);

                    List<PurchaseTraceEntry> poHistory = loadPurchaseTrace(conn, productId);
                    List<GoodsReceiptTraceEntry> grnHistory = loadGrnTrace(conn, productId);
                    List<SalesTraceEntry> salesHistory = loadSalesTrace(conn, productId);

                    return Optional.of(new SkuTraceabilityDto(
                            getUuid(rs, "product_id"),
                            rs.getString("sku_code"),
                            rs.getString("product_name"),
                            rs.getString("brand"),
                            rs.getString("sport_category"),
                            rs.getString("size_spec"),
                            rs.getString("unit_of_measure"),
                            availableQty,
                            safetyBuffer,
                            reorderPoint,
                            landedCost,
                            sellingPrice,
                            unitMarginPct,
                            lockedCapital,
                            active && availableQty < reorderPoint,
                            active,
                            poHistory,
                            grnHistory,
                            salesHistory
                    ));
                }
            }
        });
    }

    private List<PurchaseTraceEntry> loadPurchaseTrace(Connection conn, UUID productId) throws SQLException {
        String sql = """
                SELECT
                    po.po_id,
                    po.po_number,
                    po.status,
                    v.vendor_id,
                    v.legal_name AS vendor_name,
                    poi.ordered_qty,
                    poi.unit_price,
                    poi.baseline_price,
                    poi.line_total,
                    po.created_at
                FROM purchase_order_items poi
                JOIN purchase_orders po ON po.po_id = poi.po_id
                JOIN vendors v ON v.vendor_id = po.vendor_id
                WHERE poi.product_id = ?
                ORDER BY po.created_at DESC, po.po_number DESC
                """;
        List<PurchaseTraceEntry> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new PurchaseTraceEntry(
                            getUuid(rs, "po_id"),
                            rs.getString("po_number"),
                            getEnum(rs, "status", PurchaseOrderStatus.class),
                            getUuid(rs, "vendor_id"),
                            rs.getString("vendor_name"),
                            rs.getInt("ordered_qty"),
                            MoneyUtils.orZero(getBigDecimal(rs, "unit_price")),
                            getBigDecimal(rs, "baseline_price"),
                            MoneyUtils.orZero(getBigDecimal(rs, "line_total")),
                            getOffsetDateTime(rs, "created_at")
                    ));
                }
            }
        }
        return rows;
    }

    private List<GoodsReceiptTraceEntry> loadGrnTrace(Connection conn, UUID productId) throws SQLException {
        String sql = """
                SELECT
                    gr.receipt_id,
                    gr.receipt_ref_number,
                    po.po_id,
                    po.po_number,
                    v.legal_name AS vendor_name,
                    gr.actual_received_date,
                    gr.delay_days,
                    gri.received_qty,
                    gri.damaged_qty,
                    gri.usable_qty,
                    gri.issue_tag,
                    gr.created_at
                FROM goods_receipt_items gri
                JOIN goods_receipts gr ON gr.receipt_id = gri.receipt_id
                JOIN purchase_order_items poi ON poi.po_item_id = gri.po_item_id
                JOIN purchase_orders po ON po.po_id = gr.po_id
                JOIN vendors v ON v.vendor_id = po.vendor_id
                WHERE poi.product_id = ?
                ORDER BY gr.created_at DESC, gr.receipt_ref_number DESC
                """;
        List<GoodsReceiptTraceEntry> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new GoodsReceiptTraceEntry(
                            getUuid(rs, "receipt_id"),
                            rs.getString("receipt_ref_number"),
                            getUuid(rs, "po_id"),
                            rs.getString("po_number"),
                            rs.getString("vendor_name"),
                            getLocalDate(rs, "actual_received_date"),
                            rs.getInt("delay_days"),
                            rs.getInt("received_qty"),
                            rs.getInt("damaged_qty"),
                            rs.getInt("usable_qty"),
                            getEnum(rs, "issue_tag", GoodsReceiptIssueTag.class),
                            getOffsetDateTime(rs, "created_at")
                    ));
                }
            }
        }
        return rows;
    }

    private List<SalesTraceEntry> loadSalesTrace(Connection conn, UUID productId) throws SQLException {
        String sql = """
                SELECT
                    so.order_id,
                    so.order_number,
                    so.status,
                    c.customer_id,
                    c.company_name AS customer_name,
                    soi.quantity,
                    soi.unit_selling_price,
                    soi.unit_cost_snapshot,
                    soi.line_total,
                    so.created_at
                FROM sales_order_items soi
                JOIN sales_orders so ON so.order_id = soi.order_id
                JOIN customers c ON c.customer_id = so.customer_id
                WHERE soi.product_id = ?
                ORDER BY so.created_at DESC, so.order_number DESC
                """;
        List<SalesTraceEntry> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new SalesTraceEntry(
                            getUuid(rs, "order_id"),
                            rs.getString("order_number"),
                            getEnum(rs, "status", SalesOrderStatus.class),
                            getUuid(rs, "customer_id"),
                            rs.getString("customer_name"),
                            rs.getInt("quantity"),
                            MoneyUtils.orZero(getBigDecimal(rs, "unit_selling_price")),
                            MoneyUtils.orZero(getBigDecimal(rs, "unit_cost_snapshot")),
                            MoneyUtils.orZero(getBigDecimal(rs, "line_total")),
                            getOffsetDateTime(rs, "created_at")
                    ));
                }
            }
        }
        return rows;
    }

    private long queryCount(String sql) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("cnt") : 0L;
            }
        });
    }

    private static BigDecimal computeMarginPct(BigDecimal topValue, BigDecimal costValue) {
        if (!MoneyUtils.isPositive(topValue)) {
            return MoneyUtils.ZERO;
        }
        return MoneyUtils.divide(topValue.subtract(costValue).multiply(MoneyUtils.ONE_HUNDRED), topValue);
    }
}
