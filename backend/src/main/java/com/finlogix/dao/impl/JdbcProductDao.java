package com.finlogix.dao.impl;

import com.finlogix.beans.Product;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.ProductDao;
import com.finlogix.exceptions.InsufficientStockException;
import com.finlogix.exceptions.InvalidStateTransitionException;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link ProductDao}.
 */
public class JdbcProductDao extends BaseDao implements ProductDao {

    private static final String PRODUCT_COLUMNS = """
            product_id, sku_code, product_name, brand, sport_category, size_spec,
            unit_of_measure, available_qty, safety_buffer, reorder_point,
            landed_cost, selling_price, version, is_active, updated_at
            """;

    public JdbcProductDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public Product create(Product product) {
        String sql = """
                INSERT INTO products (
                    product_id, sku_code, product_name, brand, sport_category, size_spec,
                    unit_of_measure, available_qty, safety_buffer, reorder_point,
                    landed_cost, selling_price, version, is_active
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?
                )
                RETURNING\s""" + PRODUCT_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, product.getProductId());
                ps.setString(2, product.getSkuCode());
                ps.setString(3, product.getProductName());
                ps.setString(4, product.getBrand());
                ps.setString(5, product.getSportCategory());
                ps.setString(6, product.getSizeSpec());
                ps.setString(7, product.getUnitOfMeasure());
                ps.setInt(8, product.getAvailableQty());
                ps.setInt(9, product.getSafetyBuffer());
                ps.setInt(10, product.getReorderPoint());
                setBigDecimal(ps, 11, product.getLandedCost());
                setBigDecimal(ps, 12, product.getSellingPrice());
                ps.setLong(13, product.getVersion());
                ps.setBoolean(14, product.isActive());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public Product update(Product product) {
        String sql = """
                UPDATE products
                SET sku_code = ?,
                    product_name = ?,
                    brand = ?,
                    sport_category = ?,
                    size_spec = ?,
                    unit_of_measure = ?,
                    safety_buffer = ?,
                    reorder_point = ?,
                    landed_cost = ?,
                    selling_price = ?,
                    is_active = ?,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE product_id = ? AND version = ?
                RETURNING\s""" + PRODUCT_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, product.getSkuCode());
                ps.setString(2, product.getProductName());
                ps.setString(3, product.getBrand());
                ps.setString(4, product.getSportCategory());
                ps.setString(5, product.getSizeSpec());
                ps.setString(6, product.getUnitOfMeasure());
                ps.setInt(7, product.getSafetyBuffer());
                ps.setInt(8, product.getReorderPoint());
                setBigDecimal(ps, 9, product.getLandedCost());
                setBigDecimal(ps, 10, product.getSellingPrice());
                ps.setBoolean(11, product.isActive());
                setUuid(ps, 12, product.getProductId());
                ps.setLong(13, product.getVersion());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapRow(rs);
                    }
                }
            }
            if (!existsById(conn, product.getProductId())) {
                throw new ResourceNotFoundException("Product not found: " + product.getProductId());
            }
            throw new InvalidStateTransitionException(
                    "Optimistic lock conflict updating product " + product.getProductId()
                            + " at version " + product.getVersion() + ".");
        });
    }

    @Override
    public Product adjustStock(UUID productId, int delta) {
        String sql = """
                UPDATE products
                SET available_qty = available_qty + ?,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE product_id = ? AND available_qty + ? >= 0
                RETURNING\s""" + PRODUCT_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, delta);
                setUuid(ps, 2, productId);
                ps.setInt(3, delta);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapRow(rs);
                    }
                }
            }
            if (!existsById(conn, productId)) {
                throw new ResourceNotFoundException("Product not found: " + productId);
            }
            throw new InsufficientStockException(
                    "Insufficient stock to apply delta " + delta + " for product: " + productId);
        });
    }

    @Override
    public Optional<Product> findById(UUID productId) {
        String sql = "SELECT " + PRODUCT_COLUMNS + " FROM products WHERE product_id = ?";
        return withConnection(conn -> findSingleByUuid(conn, sql, productId));
    }

    @Override
    public Optional<Product> findByIdForUpdate(UUID productId) {
        String sql = "SELECT " + PRODUCT_COLUMNS + " FROM products WHERE product_id = ? FOR UPDATE";
        return withConnection(conn -> findSingleByUuid(conn, sql, productId));
    }

    @Override
    public Optional<Product> findBySkuCode(String skuCode) {
        String sql = "SELECT " + PRODUCT_COLUMNS + " FROM products WHERE sku_code = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, skuCode);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Product> findAll(boolean activeOnly, String sportCategory) {
        StringBuilder sql = new StringBuilder("SELECT ").append(PRODUCT_COLUMNS).append(" FROM products WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (activeOnly) {
            sql.append(" AND is_active = TRUE");
        }
        if (sportCategory != null && !sportCategory.isBlank()) {
            sql.append(" AND LOWER(sport_category) = LOWER(?)");
            params.add(sportCategory.trim());
        }
        sql.append(" ORDER BY sku_code ASC");

        return withConnection(conn -> {
            List<Product> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setString(i + 1, (String) params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        results.add(mapRow(rs));
                    }
                }
            }
            return results;
        });
    }

    @Override
    public List<Product> findShortfalls() {
        String sql = "SELECT " + PRODUCT_COLUMNS + """
                 FROM products
                WHERE is_active = TRUE AND available_qty < reorder_point
                ORDER BY available_qty ASC, sku_code ASC
                """;
        return withConnection(conn -> {
            List<Product> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
            return results;
        });
    }

    @Override
    public boolean existsById(UUID productId) {
        return withConnection(conn -> existsById(conn, productId));
    }

    private Optional<Product> findSingleByUuid(Connection conn, String sql, UUID productId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    private boolean existsById(Connection conn, UUID productId) throws SQLException {
        String sql = "SELECT 1 FROM products WHERE product_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Product mapRow(ResultSet rs) throws SQLException {
        return new Product(
                getUuid(rs, "product_id"),
                rs.getString("sku_code"),
                rs.getString("product_name"),
                rs.getString("brand"),
                rs.getString("sport_category"),
                rs.getString("size_spec"),
                rs.getString("unit_of_measure"),
                rs.getInt("available_qty"),
                rs.getInt("safety_buffer"),
                rs.getInt("reorder_point"),
                getBigDecimal(rs, "landed_cost"),
                getBigDecimal(rs, "selling_price"),
                rs.getLong("version"),
                rs.getBoolean("is_active"),
                getOffsetDateTime(rs, "updated_at")
        );
    }
}
