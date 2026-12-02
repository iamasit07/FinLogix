package com.finlogix.dao.impl;

import com.finlogix.beans.ShopPolicy;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.ShopPolicyDao;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Plain JDBC implementation of {@link ShopPolicyDao} for the singleton {@code shop_policies} table.
 */
public class JdbcShopPolicyDao extends BaseDao implements ShopPolicyDao {

    private static final String POLICY_COLUMNS = """
            policy_id, is_singleton, shop_name, shop_gstin, shop_address, currency,
            po_approval_limit, max_discount_pct, price_spike_alert_pct,
            min_acceptable_margin_pct, max_vendor_defect_pct, min_vendor_ontime_pct,
            updated_by, updated_at
            """;

    public JdbcShopPolicyDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public Optional<ShopPolicy> findSingleton() {
        String sql = "SELECT " + POLICY_COLUMNS + " FROM shop_policies WHERE is_singleton = TRUE";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        });
    }

    @Override
    public ShopPolicy save(ShopPolicy policy) {
        String sql = """
                INSERT INTO shop_policies (
                    policy_id, is_singleton, shop_name, shop_gstin, shop_address, currency,
                    po_approval_limit, max_discount_pct, price_spike_alert_pct,
                    min_acceptable_margin_pct, max_vendor_defect_pct, min_vendor_ontime_pct,
                    updated_by, updated_at
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    ?, COALESCE(?, CURRENT_TIMESTAMP)
                )
                RETURNING\s""" + POLICY_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, policy.getPolicyId());
                ps.setBoolean(2, policy.isSingleton());
                ps.setString(3, policy.getShopName());
                ps.setString(4, policy.getShopGstin());
                ps.setString(5, policy.getShopAddress());
                ps.setString(6, policy.getCurrency());
                setBigDecimal(ps, 7, policy.getPoApprovalLimit());
                setBigDecimal(ps, 8, policy.getMaxDiscountPct());
                setBigDecimal(ps, 9, policy.getPriceSpikeAlertPct());
                setBigDecimal(ps, 10, policy.getMinAcceptableMarginPct());
                setBigDecimal(ps, 11, policy.getMaxVendorDefectPct());
                setBigDecimal(ps, 12, policy.getMinVendorOntimePct());
                setUuid(ps, 13, policy.getUpdatedBy());
                setOffsetDateTime(ps, 14, policy.getUpdatedAt());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public ShopPolicy updateSingleton(ShopPolicy policy) {
        String sql = """
                UPDATE shop_policies
                SET shop_name = ?,
                    shop_gstin = ?,
                    shop_address = ?,
                    currency = ?,
                    po_approval_limit = ?,
                    max_discount_pct = ?,
                    price_spike_alert_pct = ?,
                    min_acceptable_margin_pct = ?,
                    max_vendor_defect_pct = ?,
                    min_vendor_ontime_pct = ?,
                    updated_by = ?,
                    updated_at = COALESCE(?, CURRENT_TIMESTAMP)
                WHERE is_singleton = TRUE
                RETURNING\s""" + POLICY_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, policy.getShopName());
                ps.setString(2, policy.getShopGstin());
                ps.setString(3, policy.getShopAddress());
                ps.setString(4, policy.getCurrency());
                setBigDecimal(ps, 5, policy.getPoApprovalLimit());
                setBigDecimal(ps, 6, policy.getMaxDiscountPct());
                setBigDecimal(ps, 7, policy.getPriceSpikeAlertPct());
                setBigDecimal(ps, 8, policy.getMinAcceptableMarginPct());
                setBigDecimal(ps, 9, policy.getMaxVendorDefectPct());
                setBigDecimal(ps, 10, policy.getMinVendorOntimePct());
                setUuid(ps, 11, policy.getUpdatedBy());
                setOffsetDateTime(ps, 12, policy.getUpdatedAt());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("Singleton shop_policies row does not exist.");
                    }
                    return mapRow(rs);
                }
            }
        });
    }

    private ShopPolicy mapRow(ResultSet rs) throws SQLException {
        return new ShopPolicy(
                getUuid(rs, "policy_id"),
                rs.getBoolean("is_singleton"),
                rs.getString("shop_name"),
                rs.getString("shop_gstin"),
                rs.getString("shop_address"),
                rs.getString("currency"),
                getBigDecimal(rs, "po_approval_limit"),
                getBigDecimal(rs, "max_discount_pct"),
                getBigDecimal(rs, "price_spike_alert_pct"),
                getBigDecimal(rs, "min_acceptable_margin_pct"),
                getBigDecimal(rs, "max_vendor_defect_pct"),
                getBigDecimal(rs, "min_vendor_ontime_pct"),
                getUuid(rs, "updated_by"),
                getOffsetDateTime(rs, "updated_at")
        );
    }
}
