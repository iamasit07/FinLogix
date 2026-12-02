package com.finlogix.dao.impl;

import com.finlogix.beans.Customer;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.CustomerDao;
import com.finlogix.enums.CustomerStatus;
import com.finlogix.enums.CustomerType;
import com.finlogix.exceptions.ResourceNotFoundException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link CustomerDao}.
 */
public class JdbcCustomerDao extends BaseDao implements CustomerDao {

    private static final String CUSTOMER_COLUMNS = """
            customer_id, customer_type, company_name, contact_person, phone, city, gstin, credit_limit, status, created_at
            """;

    public JdbcCustomerDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public Customer create(Customer customer) {
        String sql = """
                INSERT INTO customers (
                    customer_id, customer_type, company_name, contact_person, phone, city, gstin, credit_limit, status
                )
                VALUES (
                    COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?, ?, ?, ?
                )
                RETURNING\s""" + CUSTOMER_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, customer.getCustomerId());
                ps.setString(2, customer.getCustomerType().name());
                ps.setString(3, customer.getCompanyName());
                ps.setString(4, customer.getContactPerson());
                ps.setString(5, customer.getPhone());
                ps.setString(6, customer.getCity());
                ps.setString(7, customer.getGstin());
                setBigDecimal(ps, 8, customer.getCreditLimit());
                ps.setString(9, customer.getStatus().name());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public Customer update(Customer customer) {
        String sql = """
                UPDATE customers
                SET customer_type = ?,
                    company_name = ?,
                    contact_person = ?,
                    phone = ?,
                    city = ?,
                    gstin = ?,
                    credit_limit = ?,
                    status = ?
                WHERE customer_id = ?
                RETURNING\s""" + CUSTOMER_COLUMNS;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, customer.getCustomerType().name());
                ps.setString(2, customer.getCompanyName());
                ps.setString(3, customer.getContactPerson());
                ps.setString(4, customer.getPhone());
                ps.setString(5, customer.getCity());
                ps.setString(6, customer.getGstin());
                setBigDecimal(ps, 7, customer.getCreditLimit());
                ps.setString(8, customer.getStatus().name());
                setUuid(ps, 9, customer.getCustomerId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("Customer not found: " + customer.getCustomerId());
                    }
                    return mapRow(rs);
                }
            }
        });
    }

    @Override
    public Optional<Customer> findById(UUID customerId) {
        String sql = "SELECT " + CUSTOMER_COLUMNS + " FROM customers WHERE customer_id = ?";
        return findSingleByUuid(sql, customerId);
    }

    @Override
    public Optional<Customer> findByIdForUpdate(UUID customerId) {
        String sql = "SELECT " + CUSTOMER_COLUMNS + " FROM customers WHERE customer_id = ? FOR UPDATE";
        return findSingleByUuid(sql, customerId);
    }

    private Optional<Customer> findSingleByUuid(String sql, UUID customerId) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, customerId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Customer> findByGstin(String gstin) {
        String sql = "SELECT " + CUSTOMER_COLUMNS + " FROM customers WHERE gstin = ?";
        return findSingleByString(sql, gstin);
    }

    @Override
    public Optional<Customer> findByPhone(String phone) {
        String sql = "SELECT " + CUSTOMER_COLUMNS + " FROM customers WHERE phone = ?";
        return findSingleByString(sql, phone);
    }

    @Override
    public List<Customer> findAll(boolean activeOnly, CustomerType customerType) {
        StringBuilder sql = new StringBuilder("SELECT ").append(CUSTOMER_COLUMNS).append(" FROM customers WHERE 1 = 1");
        List<String> params = new ArrayList<>();
        if (activeOnly) {
            sql.append(" AND status = 'ACTIVE'");
        }
        if (customerType != null) {
            sql.append(" AND customer_type = ?");
            params.add(customerType.name());
        }
        sql.append(" ORDER BY company_name ASC");

        return withConnection(conn -> {
            List<Customer> results = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setString(i + 1, params.get(i));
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
    public boolean existsById(UUID customerId) {
        String sql = "SELECT 1 FROM customers WHERE customer_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, customerId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    private Optional<Customer> findSingleByString(String sql, String value) {
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, value);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    private Customer mapRow(ResultSet rs) throws SQLException {
        return new Customer(
                getUuid(rs, "customer_id"),
                getEnum(rs, "customer_type", CustomerType.class),
                rs.getString("company_name"),
                rs.getString("contact_person"),
                rs.getString("phone"),
                rs.getString("city"),
                rs.getString("gstin"),
                getBigDecimal(rs, "credit_limit"),
                getEnum(rs, "status", CustomerStatus.class),
                getOffsetDateTime(rs, "created_at")
        );
    }
}
