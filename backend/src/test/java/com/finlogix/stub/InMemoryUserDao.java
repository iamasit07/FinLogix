package com.finlogix.stub;

import com.finlogix.beans.Role;
import com.finlogix.beans.User;
import com.finlogix.dao.RoleDao;
import com.finlogix.dao.UserDao;
import com.finlogix.enums.UserStatus;
import com.finlogix.exceptions.DuplicateResourceException;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.exceptions.ValidationException;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link UserDao}.
 */
public class InMemoryUserDao implements UserDao {

    private final Map<UUID, User> usersById = new LinkedHashMap<>();
    private final Map<UUID, List<UUID>> roleIdsByUser = new LinkedHashMap<>();
    private final RoleDao roleDao;

    public InMemoryUserDao(RoleDao roleDao) {
        this.roleDao = roleDao;
    }

    public void clear() {
        usersById.clear();
        roleIdsByUser.clear();
    }

    @Override
    public User create(User user, List<UUID> roleIds) {
        if (user.getCreatedBy() != null && !usersById.containsKey(user.getCreatedBy())) {
            throw new ValidationException("Referenced created_by user does not exist: " + user.getCreatedBy());
        }
        assertUniqueEmail(user.getEmail(), null);

        UUID id = user.getUserId() != null ? user.getUserId() : UUID.randomUUID();
        OffsetDateTime createdAt = user.getCreatedAt() != null ? user.getCreatedAt() : OffsetDateTime.now();
        UserStatus status = user.getStatus() != null ? user.getStatus() : UserStatus.ACTIVE;

        List<UUID> resolvedRoleIds = validateRoleIds(roleIds);
        User stored = new User(
                id,
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getPasswordHash(),
                status,
                user.getCreatedBy(),
                createdAt,
                List.of()
        );
        usersById.put(id, stored);
        roleIdsByUser.put(id, resolvedRoleIds);
        return copyWithRoles(stored);
    }

    @Override
    public User update(User user, List<UUID> roleIds) {
        User existing = usersById.get(user.getUserId());
        if (existing == null) {
            throw new ResourceNotFoundException("User not found: " + user.getUserId());
        }
        assertUniqueEmail(user.getEmail(), user.getUserId());

        List<UUID> updatedRoleIds = roleIds != null
                ? validateRoleIds(roleIds)
                : roleIdsByUser.getOrDefault(user.getUserId(), List.of());

        User updated = new User(
                existing.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getPasswordHash(),
                user.getStatus(),
                existing.getCreatedBy(),
                existing.getCreatedAt(),
                List.of()
        );
        usersById.put(existing.getUserId(), updated);
        roleIdsByUser.put(existing.getUserId(), updatedRoleIds);
        return copyWithRoles(updated);
    }

    @Override
    public Optional<User> findById(UUID userId) {
        User user = usersById.get(userId);
        return user == null ? Optional.empty() : Optional.of(copyWithRoles(user));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return usersById.values().stream()
                .filter(u -> u.getEmail() != null && u.getEmail().equalsIgnoreCase(email))
                .findFirst()
                .map(this::copyWithRoles);
    }

    @Override
    public Optional<User> findByPhone(String phone) {
        if (phone == null) {
            return Optional.empty();
        }
        return usersById.values().stream()
                .filter(u -> phone.equals(u.getPhone()))
                .findFirst()
                .map(this::copyWithRoles);
    }

    @Override
    public List<User> findAll() {
        return usersById.values().stream()
                .sorted(Comparator.comparing(User::getCreatedAt).thenComparing(User::getFullName))
                .map(this::copyWithRoles)
                .toList();
    }

    @Override
    public boolean existsById(UUID userId) {
        return userId != null && usersById.containsKey(userId);
    }

    @Override
    public void assignRole(UUID userId, UUID roleId) {
        if (userId == null || !usersById.containsKey(userId)) {
            throw new ValidationException("Referenced user does not exist: " + userId);
        }
        if (roleId == null || roleDao.findById(roleId).isEmpty()) {
            throw new ValidationException("Referenced role does not exist: " + roleId);
        }
        List<UUID> ids = roleIdsByUser.computeIfAbsent(userId, ignored -> new ArrayList<>());
        if (!ids.contains(roleId)) {
            ids.add(roleId);
        }
    }

    @Override
    public void revokeRole(UUID userId, UUID roleId) {
        if (userId == null || roleId == null) {
            return;
        }
        List<UUID> ids = roleIdsByUser.get(userId);
        if (ids != null) {
            ids.remove(roleId);
        }
    }

    private void assertUniqueEmail(String email, UUID excludeUserId) {
        boolean exists = usersById.values().stream()
                .anyMatch(u -> !u.getUserId().equals(excludeUserId)
                        && u.getEmail() != null
                        && u.getEmail().equalsIgnoreCase(email));
        if (exists) {
            throw new DuplicateResourceException("Duplicate email: " + email);
        }
    }

    private List<UUID> validateRoleIds(List<UUID> roleIds) {
        if (roleIds == null) {
            return new ArrayList<>();
        }
        List<UUID> valid = new ArrayList<>();
        for (UUID roleId : roleIds) {
            if (roleDao.findById(roleId).isEmpty()) {
                throw new ValidationException("Referenced role does not exist: " + roleId);
            }
            if (!valid.contains(roleId)) {
                valid.add(roleId);
            }
        }
        return valid;
    }

    private User copyWithRoles(User user) {
        List<UUID> ids = roleIdsByUser.getOrDefault(user.getUserId(), List.of());
        List<Role> roles = ids.stream()
                .map(id -> roleDao.findById(id).orElseThrow())
                .sorted(Comparator.comparingInt(Role::getAuthorityLevel).thenComparing(r -> r.getRoleCode().name()))
                .toList();
        return new User(
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getPasswordHash(),
                user.getStatus(),
                user.getCreatedBy(),
                user.getCreatedAt(),
                roles
        );
    }
}
