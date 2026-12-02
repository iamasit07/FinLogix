package com.finlogix.dao.impl;

import com.finlogix.beans.Vendor;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.VendorDao;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link VendorDao}.
 */
public class JdbcVendorDao extends BaseDao implements VendorDao {

    private static final String VENDOR_COLUMNS = """
            vendor_id, legal_name, gstin, contact_person, phone, email, payment_terms, is_active, created_at
            """;

    public JdbcVendorDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public Vendor create(Vendor vendor) {
        String sql = """
                INSERT INTO vendors (
                    vendor_id, legal_name, gstin, contact_person, phone, email, payment_terms, is_active
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?, ?, ?
                )
                RETURNING\s""" + VENDOR_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, vendor.getVendorId());
                ps.setString(2, vendor.getLegalName());
                ps.setString(3, vendor.getGstin());
                ps.setString(4, vendor.getContactPerson());
                ps.setString(5, vendor.getPhone());
                ps.setString(6, vendor.getEmail());
                ps.setString(7, vendor.getPaymentTerms());
                ps.setBoolean(8, vendor.isActive());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public Vendor update(Vendor vendor) {
        String sql = """
                UPDATE vendors
                SET legal_name = ?,
                    gstin = ?,
                    contact_person = ?,
                    phone = ?,
                    email = ?,
                    payment_terms = ?,
                    is_active = ?
                WHERE vendor_id = ?
                RETURNING\s""" + VENDOR_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, vendor.getLegalName());
                ps.setString(2, vendor.getGstin());
                ps.setString(3, vendor.getContactPerson());
                ps.setString(4, vendor.getPhone());
                ps.setString(5, vendor.getEmail());
                ps.setString(6, vendor.getPaymentTerms());
                ps.setBoolean(7, vendor.isActive());
                setUuid(ps, 8, vendor.getVendorId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("Vendor not found: " + vendor.getVendorId());
                    }
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public Optional<Vendor> findById(UUID vendorId) {
        String sql = "SELECT " + VENDOR_COLUMNS + " FROM vendors WHERE vendor_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, vendorId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Vendor> findByGstin(String gstin) {
        String sql = "SELECT " + VENDOR_COLUMNS + " FROM vendors WHERE gstin = ?";
        return findSingleByString(sql, gstin);
    }

    @Override
    public Optional<Vendor> findByPhone(String phone) {
        String sql = "SELECT " + VENDOR_COLUMNS + " FROM vendors WHERE phone = ?";
        return findSingleByString(sql, phone);
    }

    @Override
    public List<Vendor> findAll(boolean activeOnly) {
        String sql = activeOnly
                ? "SELECT " + VENDOR_COLUMNS + " FROM vendors WHERE is_active = TRUE ORDER BY legal_name ASC"
                : "SELECT " + VENDOR_COLUMNS + " FROM vendors ORDER BY legal_name ASC";
        return withConnection(conn -> {
            List<Vendor> results = new ArrayList<>();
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
    public boolean existsById(UUID vendorId) {
        String sql = "SELECT 1 FROM vendors WHERE vendor_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, vendorId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    private Optional<Vendor> findSingleByString(String sql, String value) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, value);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    private Vendor mapRow(ResultSet rs) throws SQLException {
        return new Vendor(
                getUuid(rs, "vendor_id"),
                rs.getString("legal_name"),
                rs.getString("gstin"),
                rs.getString("contact_person"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("payment_terms"),
                rs.getBoolean("is_active"),
                getOffsetDateTime(rs, "created_at")
        );
    }
}
