package com.finlogix.dao.impl;

import com.finlogix.beans.Role;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.RoleDao;
import com.finlogix.enums.RoleCode;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Plain JDBC implementation of {@link RoleDao}.
 */
public class JdbcRoleDao extends BaseDao implements RoleDao {

    public JdbcRoleDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public Optional<Role> findById(UUID roleId) {
        String sql = """
                SELECT role_id, role_code, display_name, authority_level
                FROM roles
                WHERE role_id = ?
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, roleId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Role> findByCode(RoleCode roleCode) {
        String sql = """
                SELECT role_id, role_code, display_name, authority_level
                FROM roles
                WHERE role_code = ?
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, roleCode.name());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Role> findAll() {
        String sql = """
                SELECT role_id, role_code, display_name, authority_level
                FROM roles
                ORDER BY authority_level ASC, role_code ASC
                """;
        return withConnection(conn -> {
            List<Role> roles = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roles.add(mapRow(rs));
                }
            }
            return roles;
        });
    }

    @Override
    public Role save(Role role) {
        String sql = """
                INSERT INTO roles (role_id, role_code, display_name, authority_level)
                VALUES (COALESCE(?, gen_random_uuid()), ?, ?, ?)
                RETURNING role_id, role_code, display_name, authority_level
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, role.getRoleId());
                ps.setString(2, role.getRoleCode().name());
                ps.setString(3, role.getDisplayName());
                ps.setInt(4, role.getAuthorityLevel());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return mapRow(rs);
                }
            }
        });
    }

    private Role mapRow(ResultSet rs) throws SQLException {
        return new Role(
                getUuid(rs, "role_id"),
                getEnum(rs, "role_code", RoleCode.class),
                rs.getString("display_name"),
                rs.getInt("authority_level")
        );
    }
}
