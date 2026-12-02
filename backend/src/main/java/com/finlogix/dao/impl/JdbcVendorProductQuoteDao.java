package com.finlogix.dao.impl;

import com.finlogix.beans.VendorProductQuote;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.VendorProductQuoteDao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link VendorProductQuoteDao} using PostgreSQL native upsert.
 */
public class JdbcVendorProductQuoteDao extends BaseDao implements VendorProductQuoteDao {

    private static final String QUOTE_COLUMNS = """
            quote_id, vendor_id, product_id, quoted_unit_price, lead_time_days, updated_at
            """;

    public JdbcVendorProductQuoteDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public VendorProductQuote create(VendorProductQuote quote) {
        String sql = """
                INSERT INTO vendor_product_quotes (
                    quote_id, vendor_id, product_id, quoted_unit_price, lead_time_days, updated_at
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, CURRENT_TIMESTAMP
                )
                RETURNING\s""" + QUOTE_COLUMNS;
        return executeInsertOrUpsert(sql, quote);
    }

    @Override
    public VendorProductQuote upsert(VendorProductQuote quote) {
        String sql = """
                INSERT INTO vendor_product_quotes (
                    quote_id, vendor_id, product_id, quoted_unit_price, lead_time_days, updated_at
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, CURRENT_TIMESTAMP
                )
                ON CONFLICT (vendor_id, product_id)
                DO UPDATE SET
                    quoted_unit_price = EXCLUDED.quoted_unit_price,
                    lead_time_days    = EXCLUDED.lead_time_days,
                    updated_at        = CURRENT_TIMESTAMP
                RETURNING\s""" + QUOTE_COLUMNS;
        return executeInsertOrUpsert(sql, quote);
    }

    @Override
    public Optional<VendorProductQuote> findById(UUID quoteId) {
        String sql = "SELECT " + QUOTE_COLUMNS + " FROM vendor_product_quotes WHERE quote_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, quoteId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<VendorProductQuote> findByVendorAndProduct(UUID vendorId, UUID productId) {
        String sql = "SELECT " + QUOTE_COLUMNS + " FROM vendor_product_quotes WHERE vendor_id = ? AND product_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, vendorId);
                setUuid(ps, 2, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<VendorProductQuote> findByProductId(UUID productId) {
        String sql = "SELECT " + QUOTE_COLUMNS + """
                 FROM vendor_product_quotes
                WHERE product_id = ?
                ORDER BY quoted_unit_price ASC, lead_time_days ASC
                """;
        return findListByUuid(sql, productId);
    }

    @Override
    public List<VendorProductQuote> findByVendorId(UUID vendorId) {
        String sql = "SELECT " + QUOTE_COLUMNS + """
                 FROM vendor_product_quotes
                WHERE vendor_id = ?
                ORDER BY updated_at DESC
                """;
        return findListByUuid(sql, vendorId);
    }

    private VendorProductQuote executeInsertOrUpsert(String sql, VendorProductQuote quote) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, quote.getQuoteId());
                setUuid(ps, 2, quote.getVendorId());
                setUuid(ps, 3, quote.getProductId());
                setBigDecimal(ps, 4, quote.getQuotedUnitPrice());
                ps.setInt(5, quote.getLeadTimeDays());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    private List<VendorProductQuote> findListByUuid(String sql, UUID id) {
        return withConnection(conn -> {
            List<VendorProductQuote> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        results.add(mapRow(rs));
                    }
                }
            }
            return results;
        });
    }

    private VendorProductQuote mapRow(ResultSet rs) throws SQLException {
        return new VendorProductQuote(
                getUuid(rs, "quote_id"),
                getUuid(rs, "vendor_id"),
                getUuid(rs, "product_id"),
                getBigDecimal(rs, "quoted_unit_price"),
                rs.getInt("lead_time_days"),
                getOffsetDateTime(rs, "updated_at")
        );
    }
}
