package com.finlogix.analytics.repository.impl;

import com.finlogix.analytics.dto.CategoryValuationDto;
import com.finlogix.analytics.dto.CustomerCreditAuditDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto.GoodsReceiptTraceEntry;
import com.finlogix.analytics.dto.SkuTraceabilityDto.PurchaseTraceEntry;
import com.finlogix.analytics.dto.SkuTraceabilityDto.SalesTraceEntry;
import com.finlogix.analytics.dto.SkuUnitEconomicsDto;
import com.finlogix.analytics.dto.VendorSpendDto;
import com.finlogix.analytics.repository.AnalyticsRepository;
import com.finlogix.common.enums.CustomerStatus;
import com.finlogix.common.enums.CustomerType;
import com.finlogix.common.enums.GoodsReceiptIssueTag;
import com.finlogix.common.enums.PurchaseOrderStatus;
import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.enums.SalesOrderStatus;
import com.finlogix.common.util.MoneyUtils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only native SQL repository executing cross-table executive analytics and
 * traceability queries directly via Hibernate {@link EntityManager}.
 */
@Repository
@Transactional(readOnly = true)
public class AnalyticsRepositoryImpl implements AnalyticsRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @SuppressWarnings("unchecked")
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
        List<Object[]> results = entityManager.createNativeQuery(sql).getResultList();
        List<CategoryValuationDto> rows = new ArrayList<>(results.size());
        for (Object[] row : results) {
            BigDecimal landed = MoneyUtils.orZero(toBigDecimal(row[3]));
            BigDecimal catalog = MoneyUtils.orZero(toBigDecimal(row[4]));
            BigDecimal embeddedProfit = MoneyUtils.max(MoneyUtils.ZERO, MoneyUtils.scale(catalog.subtract(landed)));
            BigDecimal marginPct = computeMarginPct(catalog, landed);
            rows.add(new CategoryValuationDto(
                    toStringValue(row[0]),
                    toLong(row[1]),
                    toLong(row[2]),
                    landed,
                    catalog,
                    embeddedProfit,
                    marginPct));
        }
        return rows;
    }

    @Override
    @SuppressWarnings("unchecked")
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
        List<Object[]> results = entityManager.createNativeQuery(sql).getResultList();
        List<SkuUnitEconomicsDto> rows = new ArrayList<>(results.size());
        for (Object[] row : results) {
            int availableQty = toInt(row[4]);
            int reorderPoint = toInt(row[5]);
            boolean active = toBoolean(row[8]);
            BigDecimal landedCost = MoneyUtils.orZero(toBigDecimal(row[6]));
            BigDecimal sellingPrice = MoneyUtils.orZero(toBigDecimal(row[7]));
            BigDecimal qty = BigDecimal.valueOf(availableQty);
            rows.add(new SkuUnitEconomicsDto(
                    toUuid(row[0]),
                    toStringValue(row[1]),
                    toStringValue(row[2]),
                    toStringValue(row[3]),
                    availableQty,
                    reorderPoint,
                    landedCost,
                    sellingPrice,
                    computeMarginPct(sellingPrice, landedCost),
                    MoneyUtils.multiply(qty, landedCost),
                    MoneyUtils.multiply(qty, sellingPrice),
                    active && availableQty < reorderPoint,
                    active));
        }
        return rows;
    }

    @Override
    public BigDecimal calculateDiscountLeakage() {
        String sql = """
                SELECT COALESCE(SUM(discount_amount), 0) AS discount_leakage
                FROM sales_orders
                WHERE status NOT IN ('CANCELLED', 'REJECTED')
                """;
        Object result = entityManager.createNativeQuery(sql).getSingleResult();
        return MoneyUtils.orZero(toBigDecimal(result));
    }

    @Override
    @SuppressWarnings("unchecked")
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
        List<Object[]> results = entityManager.createNativeQuery(sql).getResultList();
        List<VendorSpendDto> rawRows = new ArrayList<>(results.size());
        BigDecimal totalSpend = MoneyUtils.ZERO;

        for (Object[] row : results) {
            BigDecimal committedSpend = MoneyUtils.orZero(toBigDecimal(row[4]));
            totalSpend = totalSpend.add(committedSpend);
            rawRows.add(new VendorSpendDto(
                    toUuid(row[0]),
                    toStringValue(row[1]),
                    toBoolean(row[2]),
                    toLong(row[3]),
                    committedSpend,
                    MoneyUtils.ZERO,
                    toLong(row[5]),
                    MoneyUtils.orZero(toBigDecimal(row[6])),
                    MoneyUtils.orZero(toBigDecimal(row[7])),
                    MoneyUtils.orZero(toBigDecimal(row[8])),
                    toEnum(ReliabilityStatus.class, row[9])));
        }
        if (MoneyUtils.isZero(totalSpend)) {
            return rawRows;
        }
        List<VendorSpendDto> withShares = new ArrayList<>(rawRows.size());
        for (VendorSpendDto row : rawRows) {
            BigDecimal sharePct = MoneyUtils.divide(row.committedSpend().multiply(MoneyUtils.ONE_HUNDRED), totalSpend);
            withShares.add(new VendorSpendDto(
                    row.vendorId(),
                    row.legalName(),
                    row.active(),
                    row.poCount(),
                    row.committedSpend(),
                    sharePct,
                    row.deliveredOrders(),
                    row.onTimeRatePct(),
                    row.defectRatePct(),
                    row.totalDamageLossInr(),
                    row.reliabilityStatus()));
        }
        return withShares;
    }

    @Override
    @SuppressWarnings("unchecked")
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
        List<Object[]> results = entityManager.createNativeQuery(sql).getResultList();
        List<CustomerCreditAuditDto> rows = new ArrayList<>(results.size());
        for (Object[] row : results) {
            BigDecimal creditLimit = MoneyUtils.orZero(toBigDecimal(row[4]));
            BigDecimal openExposure = MoneyUtils.orZero(toBigDecimal(row[5]));
            BigDecimal remainingHeadroom = MoneyUtils.scale(creditLimit.subtract(openExposure));
            BigDecimal utilizationPct = MoneyUtils.isPositive(creditLimit)
                    ? MoneyUtils.divide(openExposure.multiply(MoneyUtils.ONE_HUNDRED), creditLimit)
                    : MoneyUtils.ZERO;
            rows.add(new CustomerCreditAuditDto(
                    toUuid(row[0]),
                    toStringValue(row[1]),
                    toEnum(CustomerType.class, row[2]),
                    toEnum(CustomerStatus.class, row[3]),
                    creditLimit,
                    openExposure,
                    remainingHeadroom,
                    utilizationPct,
                    MoneyUtils.orZero(toBigDecimal(row[7])),
                    toLong(row[6])));
        }
        return rows;
    }

    @Override
    public long countActiveProducts() {
        return queryCount("SELECT COALESCE(COUNT(*), 0) FROM products WHERE is_active = TRUE");
    }

    @Override
    public long countLowStockProducts() {
        return queryCount(
                "SELECT COALESCE(COUNT(*), 0) FROM products WHERE is_active = TRUE AND available_qty < reorder_point");
    }

    @Override
    public long countOpenAlerts() {
        return queryCount("SELECT COALESCE(COUNT(*), 0) FROM financial_alerts WHERE status = 'OPEN'");
    }

    @Override
    public long countPendingApprovals() {
        return queryCount("SELECT COALESCE(COUNT(*), 0) FROM approval_requests WHERE status = 'PENDING'");
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<SkuTraceabilityDto> findSkuTraceability(UUID productId) {
        String productSql = """
                SELECT
                    product_id, sku_code, product_name, brand, sport_category, size_spec, unit_of_measure,
                    available_qty, safety_buffer, reorder_point, landed_cost, selling_price, is_active
                FROM products
                WHERE product_id = :productId
                """;
        List<Object[]> rows = entityManager.createNativeQuery(productSql)
                .setParameter("productId", productId)
                .getResultList();
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        Object[] p = rows.get(0);
        int availableQty = toInt(p[7]);
        int safetyBuffer = toInt(p[8]);
        int reorderPoint = toInt(p[9]);
        boolean active = toBoolean(p[12]);
        BigDecimal landedCost = MoneyUtils.orZero(toBigDecimal(p[10]));
        BigDecimal sellingPrice = MoneyUtils.orZero(toBigDecimal(p[11]));
        BigDecimal unitMarginPct = computeMarginPct(sellingPrice, landedCost);
        BigDecimal lockedCapital = MoneyUtils.multiply(BigDecimal.valueOf(availableQty), landedCost);

        return Optional.of(new SkuTraceabilityDto(
                toUuid(p[0]),
                toStringValue(p[1]),
                toStringValue(p[2]),
                toStringValue(p[3]),
                toStringValue(p[4]),
                toStringValue(p[5]),
                toStringValue(p[6]),
                availableQty,
                safetyBuffer,
                reorderPoint,
                landedCost,
                sellingPrice,
                unitMarginPct,
                lockedCapital,
                active && availableQty < reorderPoint,
                active,
                loadPurchaseTrace(productId),
                loadGrnTrace(productId),
                loadSalesTrace(productId)));
    }

    @SuppressWarnings("unchecked")
    private List<PurchaseTraceEntry> loadPurchaseTrace(UUID productId) {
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
                WHERE poi.product_id = :productId
                ORDER BY po.created_at DESC, po.po_number DESC
                """;
        List<Object[]> results = entityManager.createNativeQuery(sql)
                .setParameter("productId", productId)
                .getResultList();
        List<PurchaseTraceEntry> entries = new ArrayList<>(results.size());
        for (Object[] r : results) {
            entries.add(new PurchaseTraceEntry(
                    toUuid(r[0]),
                    toStringValue(r[1]),
                    toEnum(PurchaseOrderStatus.class, r[2]),
                    toUuid(r[3]),
                    toStringValue(r[4]),
                    toInt(r[5]),
                    MoneyUtils.orZero(toBigDecimal(r[6])),
                    toBigDecimal(r[7]),
                    MoneyUtils.orZero(toBigDecimal(r[8])),
                    toOffsetDateTime(r[9])));
        }
        return entries;
    }

    @SuppressWarnings("unchecked")
    private List<GoodsReceiptTraceEntry> loadGrnTrace(UUID productId) {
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
                WHERE poi.product_id = :productId
                ORDER BY gr.created_at DESC, gr.receipt_ref_number DESC
                """;
        List<Object[]> results = entityManager.createNativeQuery(sql)
                .setParameter("productId", productId)
                .getResultList();
        List<GoodsReceiptTraceEntry> entries = new ArrayList<>(results.size());
        for (Object[] r : results) {
            entries.add(new GoodsReceiptTraceEntry(
                    toUuid(r[0]),
                    toStringValue(r[1]),
                    toUuid(r[2]),
                    toStringValue(r[3]),
                    toStringValue(r[4]),
                    toLocalDate(r[5]),
                    toInt(r[6]),
                    toInt(r[7]),
                    toInt(r[8]),
                    toInt(r[9]),
                    toEnum(GoodsReceiptIssueTag.class, r[10]),
                    toOffsetDateTime(r[11])));
        }
        return entries;
    }

    @SuppressWarnings("unchecked")
    private List<SalesTraceEntry> loadSalesTrace(UUID productId) {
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
                WHERE soi.product_id = :productId
                ORDER BY so.created_at DESC, so.order_number DESC
                """;
        List<Object[]> results = entityManager.createNativeQuery(sql)
                .setParameter("productId", productId)
                .getResultList();
        List<SalesTraceEntry> entries = new ArrayList<>(results.size());
        for (Object[] r : results) {
            entries.add(new SalesTraceEntry(
                    toUuid(r[0]),
                    toStringValue(r[1]),
                    toEnum(SalesOrderStatus.class, r[2]),
                    toUuid(r[3]),
                    toStringValue(r[4]),
                    toInt(r[5]),
                    MoneyUtils.orZero(toBigDecimal(r[6])),
                    MoneyUtils.orZero(toBigDecimal(r[7])),
                    MoneyUtils.orZero(toBigDecimal(r[8])),
                    toOffsetDateTime(r[9])));
        }
        return entries;
    }

    private long queryCount(String sql) {
        Object result = entityManager.createNativeQuery(sql).getSingleResult();
        return toLong(result);
    }

    private static BigDecimal computeMarginPct(BigDecimal topValue, BigDecimal costValue) {
        if (!MoneyUtils.isPositive(topValue)) {
            return MoneyUtils.ZERO;
        }
        return MoneyUtils.divide(topValue.subtract(costValue).multiply(MoneyUtils.ONE_HUNDRED), topValue);
    }

    private static UUID toUuid(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof UUID uuid) {
            return uuid;
        }
        return UUID.fromString(value.toString());
    }

    private static String toStringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal bd) {
            return MoneyUtils.scale(bd);
        }
        if (value instanceof Number num) {
            return MoneyUtils.scale(new BigDecimal(num.toString()));
        }
        return MoneyUtils.scale(new BigDecimal(value.toString()));
    }

    private static long toLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private static int toInt(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }

    private static boolean toBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return value != null && Boolean.parseBoolean(value.toString());
    }

    private static LocalDate toLocalDate(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate ld) {
            return ld;
        }
        if (value instanceof Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }

    private static OffsetDateTime toOffsetDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof OffsetDateTime odt) {
            return odt;
        }
        if (value instanceof Instant instant) {
            return instant.atOffset(ZoneOffset.UTC);
        }
        if (value instanceof Timestamp ts) {
            return ts.toInstant().atOffset(ZoneOffset.UTC);
        }
        return OffsetDateTime.parse(value.toString());
    }

    private static <E extends Enum<E>> E toEnum(Class<E> enumType, Object value) {
        return value == null ? null : Enum.valueOf(enumType, value.toString());
    }
}
