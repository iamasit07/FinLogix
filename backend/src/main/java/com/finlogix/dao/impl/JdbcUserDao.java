package com.finlogix.dao.impl;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.config.TransactionManager;
import com.finlogix.dao.BaseDao;
import com.finlogix.dao.UserDao;
import com.finlogix.enums.RoleCode;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.ResourceNotFoundException;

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
 * Plain JDBC implementation of {@link UserDao} managing {@code users} and {@code user_roles}.
 */
public class JdbcUserDao extends BaseDao implements UserDao {

    public JdbcUserDao(TransactionManager transactionManager) {
        super(transactionManager);
    }

    @Override
    public User create(User user, List<UUID> roleIds) {
        String insertSql = """
                INSERT INTO users (user_id, full_name, email, phone, password_hash, status, created_by)
                VALUES (COALESCE(?, gen_random_uuid()), ?, ?, ?, ?, ?, ?)
                RETURNING user_id, full_name, email, phone, password_hash, status, created_by, created_at
                """;
        return transactionManager.executeInTransaction(() -> withConnection(conn -> {
            User created;
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                setUuid(ps, 1, user.getUserId());
                ps.setString(2, user.getFullName());
                ps.setString(3, user.getEmail());
                ps.setString(4, user.getPhone());
                ps.setString(5, user.getPasswordHash());
                ps.setString(6, user.getStatus().name());
                setUuid(ps, 7, user.getCreatedBy());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    created = mapUserRow(rs);
                }
            }
            if (roleIds != null && !roleIds.isEmpty()) {
                insertUserRoles(conn, created.getUserId(), roleIds);
            }
            created.setRoles(fetchRolesForUser(conn, created.getUserId()));
            return created;
        }));
    }

    @Override
    public User update(User user, List<UUID> roleIds) {
        String updateSql = """
                UPDATE users
                SET full_name = ?,
                    email = ?,
                    phone = ?,
                    password_hash = ?,
                    status = ?
                WHERE user_id = ?
                RETURNING user_id, full_name, email, phone, password_hash, status, created_by, created_at
                """;
        return transactionManager.executeInTransaction(() -> withConnection(conn -> {
            User updated;
            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setString(1, user.getFullName());
                ps.setString(2, user.getEmail());
                ps.setString(3, user.getPhone());
                ps.setString(4, user.getPasswordHash());
                ps.setString(5, user.getStatus().name());
                setUuid(ps, 6, user.getUserId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ResourceNotFoundException("User not found: " + user.getUserId());
                    }
                    updated = mapUserRow(rs);
                }
            }
            if (roleIds != null) {
                deleteUserRoles(conn, updated.getUserId());
                if (!roleIds.isEmpty()) {
                    insertUserRoles(conn, updated.getUserId(), roleIds);
                }
            }
            updated.setRoles(fetchRolesForUser(conn, updated.getUserId()));
            return updated;
        }));
    }

    @Override
    public Optional<User> findById(UUID userId) {
        String sql = """
                SELECT user_id, full_name, email, phone, password_hash, status, created_by, created_at
                FROM users
                WHERE user_id = ?
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    User user = mapUserRow(rs);
                    user.setRoles(fetchRolesForUser(conn, user.getUserId()));
                    return Optional.of(user);
                }
            }
        });
    }

    @Override
    public Optional<User> findByEmail(String email) {
        String sql = """
                SELECT user_id, full_name, email, phone, password_hash, status, created_by, created_at
                FROM users
                WHERE LOWER(email) = LOWER(?)
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    User user = mapUserRow(rs);
                    user.setRoles(fetchRolesForUser(conn, user.getUserId()));
                    return Optional.of(user);
                }
            }
        });
    }

    @Override
    public Optional<User> findByPhone(String phone) {
        String sql = """
                SELECT user_id, full_name, email, phone, password_hash, status, created_by, created_at
                FROM users
                WHERE phone = ?
                """;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, phone);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    User user = mapUserRow(rs);
                    user.setRoles(fetchRolesForUser(conn, user.getUserId()));
                    return Optional.of(user);
                }
            }
        });
    }

    @Override
    public List<User> findAll() {
        String usersSql = """
                SELECT user_id, full_name, email, phone, password_hash, status, created_by, created_at
                FROM users
                ORDER BY created_at ASC, full_name ASC
                """;
        String rolesSql = """
                SELECT ur.user_id, r.role_id, r.role_code, r.display_name, r.authority_level
                FROM user_roles ur
                JOIN roles r ON r.role_id = ur.role_id
                ORDER BY r.authority_level ASC, r.role_code ASC
                """;
        return withConnection(conn -> {
            List<User> users = new ArrayList<>();
            Map<UUID, List<Role>> rolesByUser = new HashMap<>();

            try (PreparedStatement ps = conn.prepareStatement(rolesSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID userId = getUuid(rs, "user_id");
                    rolesByUser.computeIfAbsent(userId, ignored -> new ArrayList<>()).add(mapRoleRow(rs));
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(usersSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    User user = mapUserRow(rs);
                    user.setRoles(rolesByUser.getOrDefault(user.getUserId(), List.of()));
                    users.add(user);
                }
            }
            return users;
        });
    }

    @Override
    public boolean existsById(UUID userId) {
        String sql = "SELECT 1 FROM users WHERE user_id = ?";
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    @Override
    public void assignRole(UUID userId, UUID roleId) {
        String sql = "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?) ON CONFLICT (user_id, role_id) DO NOTHING";
        withConnectionVoid(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, userId);
                setUuid(ps, 2, roleId);
                ps.executeUpdate();
            }
        });
    }

    @Override
    public void revokeRole(UUID userId, UUID roleId) {
        String sql = "DELETE FROM user_roles WHERE user_id = ? AND role_id = ?";
        withConnectionVoid(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                setUuid(ps, 1, userId);
                setUuid(ps, 2, roleId);
                ps.executeUpdate();
            }
        });
    }

    private void insertUserRoles(Connection conn, UUID userId, List<UUID> roleIds) throws SQLException {
        String sql = "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (UUID roleId : roleIds) {
                setUuid(ps, 1, userId);
                setUuid(ps, 2, roleId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void deleteUserRoles(Connection conn, UUID userId) throws SQLException {
        String sql = "DELETE FROM user_roles WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, userId);
            ps.executeUpdate();
        }
    }

    private List<Role> fetchRolesForUser(Connection conn, UUID userId) throws SQLException {
        String sql = """
                SELECT r.role_id, r.role_code, r.display_name, r.authority_level
                FROM user_roles ur
                JOIN roles r ON r.role_id = ur.role_id
                WHERE ur.user_id = ?
                ORDER BY r.authority_level ASC, r.role_code ASC
                """;
        List<Role> roles = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setUuid(ps, 1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roles.add(mapRoleRow(rs));
                }
            }
        }
        return roles;
    }

    private User mapUserRow(ResultSet rs) throws SQLException {
        return new User(
                getUuid(rs, "user_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("password_hash"),
                getEnum(rs, "status", UserStatus.class),
                getUuid(rs, "created_by"),
                getOffsetDateTime(rs, "created_at"),
                List.of()
        );
    }

    private Role mapRoleRow(ResultSet rs) throws SQLException {
        return new Role(
                getUuid(rs, "role_id"),
                getEnum(rs, "role_code", RoleCode.class),
                rs.getString("display_name"),
                rs.getInt("authority_level")
        );
    }
}
