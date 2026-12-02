package com.finlogix.dao.impl;

import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.VendorReliabilityDao;
import com.finlogix.dto.VendorComparisonOptionDto;
import com.finlogix.dto.VendorReliabilityDto;
import com.finlogix.enums.ReliabilityStatus;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation querying the PostgreSQL {@code v_vendor_reliability} view.
 */
public class JdbcVendorReliabilityDao extends BaseDao implements VendorReliabilityDao {

    private static final String SCORECARD_COLUMNS = """
            vendor_id, legal_name, delivered_orders, avg_late_days,
            on_time_rate_pct, defect_rate_pct, total_damage_loss_inr, reliability_status
            """;

    public JdbcVendorReliabilityDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public Optional<VendorReliabilityDto> findByVendorId(UUID vendorId) {
        String sql = "SELECT " + SCORECARD_COLUMNS + " FROM v_vendor_reliability WHERE vendor_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, vendorId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapScorecardRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<VendorReliabilityDto> findAll() {
        String sql = "SELECT " + SCORECARD_COLUMNS + """
                 FROM v_vendor_reliability
                ORDER BY reliability_status ASC, on_time_rate_pct DESC, legal_name ASC
                """;
        return withConnection(conn -> {
            List<VendorReliabilityDto> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapScorecardRow(rs));
                }
            }
            return results;
        });
    }

    @Override
    public List<VendorComparisonOptionDto> findComparisonOptionsForProduct(UUID productId) {
        String sql = """
                SELECT
                    p.product_id,
                    p.sku_code,
                    p.product_name,
                    v.vendor_id,
                    v.legal_name,
                    vpq.quoted_unit_price,
                    vpq.lead_time_days,
                    vr.on_time_rate_pct,
                    vr.defect_rate_pct,
                    vr.avg_late_days,
                    vr.reliability_status,
                    ROUND(
                        vpq.quoted_unit_price / NULLIF(1 - (vr.defect_rate_pct / 100.0), 0),
                        2
                    ) AS effective_unit_cost
                FROM vendor_product_quotes vpq
                JOIN products p ON p.product_id = vpq.product_id
                JOIN vendors v ON v.vendor_id = vpq.vendor_id
                JOIN v_vendor_reliability vr ON vr.vendor_id = v.vendor_id
                WHERE vpq.product_id = ?
                  AND v.is_active = TRUE
                ORDER BY effective_unit_cost ASC NULLS LAST, vr.on_time_rate_pct DESC
                """;
        return withConnection(conn -> {
            List<VendorComparisonOptionDto> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ReliabilityStatus status = getEnum(rs, "reliability_status", ReliabilityStatus.class);
                        BigDecimal effectiveCost = getBigDecimal(rs, "effective_unit_cost");
                        boolean requiresOwnerApproval = status == ReliabilityStatus.HIGH_RISK || effectiveCost == null;
                        results.add(new VendorComparisonOptionDto(
                                getUuid(rs, "product_id"),
                                rs.getString("sku_code"),
                                rs.getString("product_name"),
                                getUuid(rs, "vendor_id"),
                                rs.getString("legal_name"),
                                getBigDecimal(rs, "quoted_unit_price"),
                                rs.getInt("lead_time_days"),
                                getBigDecimal(rs, "on_time_rate_pct"),
                                getBigDecimal(rs, "defect_rate_pct"),
                                getBigDecimal(rs, "avg_late_days"),
                                status,
                                effectiveCost,
                                false,
                                requiresOwnerApproval
                        ));
                    }
                }
            }
            for (VendorComparisonOptionDto option : results) {
                if (option.getEffectiveUnitCost() != null) {
                    option.setRecommended(true);
                    break;
                }
            }
            return results;
        });
    }

    private VendorReliabilityDto mapScorecardRow(ResultSet rs) throws SQLException {
        return new VendorReliabilityDto(
                getUuid(rs, "vendor_id"),
                rs.getString("legal_name"),
                rs.getLong("delivered_orders"),
                getBigDecimal(rs, "avg_late_days"),
                getBigDecimal(rs, "on_time_rate_pct"),
                getBigDecimal(rs, "defect_rate_pct"),
                getBigDecimal(rs, "total_damage_loss_inr"),
                getEnum(rs, "reliability_status", ReliabilityStatus.class)
        );
    }
}
