package com.finlogix.dao;

import com.finlogix.beans.User;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code users} and {@code user_roles}.
 */
public interface UserDao {

    User create(User user, List<UUID> roleIds);

    User update(User user, List<UUID> roleIds);

    Optional<User> findById(UUID userId);

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);

    List<User> findAll();

    boolean existsById(UUID userId);

    void assignRole(UUID userId, UUID roleId);

    void revokeRole(UUID userId, UUID roleId);
}
