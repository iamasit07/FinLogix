package com.finlogix.stub;

import com.finlogix.beans.Role;
import com.finlogix.dao.RoleDao;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.BusinessRuleException;
import com.finlogix.exceptions.DuplicateResourceException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Manual in-memory fake implementation of {@link RoleDao}.
 */
public class InMemoryRoleDao implements RoleDao {

    private final Map<UUID, Role> rolesById = new LinkedHashMap<>();

    public InMemoryRoleDao() {
        seedDefaultRoles();
    }

    public final void seedDefaultRoles() {
        rolesById.clear();
        save(new Role(UUID.fromString("10000000-0000-4000-8000-000000000001"), RoleCode.ROLE_SHOP_OWNER, "Shop Owner",
                1));
        save(new Role(UUID.fromString("10000000-0000-4000-8000-000000000002"), RoleCode.ROLE_ACCOUNTANT, "Accountant",
                2));
        save(new Role(UUID.fromString("10000000-0000-4000-8000-000000000003"), RoleCode.ROLE_STOREKEEPER, "Storekeeper",
                3));
        save(new Role(UUID.fromString("10000000-0000-4000-8000-000000000004"), RoleCode.ROLE_PROCUREMENT_CLERK,
                "Procurement Clerk", 3));
        save(new Role(UUID.fromString("10000000-0000-4000-8000-000000000005"), RoleCode.ROLE_SALES_OFFICER,
                "Sales Officer", 3));
    }

    public void clear() {
        rolesById.clear();
    }

    @Override
    public Optional<Role> findById(UUID roleId) {
        Role role = rolesById.get(roleId);
        return role == null ? Optional.empty() : Optional.of(copy(role));
    }

    @Override
    public Optional<Role> findByCode(RoleCode roleCode) {
        return rolesById.values().stream().filter(r -> r.getRoleCode() == roleCode).findFirst()
                .map(InMemoryRoleDao::copy);
    }

    @Override
    public List<Role> findAll() {
        return rolesById.values().stream()
                .sorted(Comparator.comparingInt(Role::getAuthorityLevel).thenComparing(r -> r.getRoleCode().name()))
                .map(InMemoryRoleDao::copy).toList();
    }

    @Override
    public Role save(Role role) {
        if (role.getAuthorityLevel() < 1 || role.getAuthorityLevel() > 3) {
            throw new BusinessRuleException("authority_level must be between 1 and 3.");
        }
        boolean duplicateCode = rolesById.values().stream()
                .anyMatch(existing -> existing.getRoleCode() == role.getRoleCode()
                        && !existing.getRoleId().equals(role.getRoleId()));
        if (duplicateCode) {
            throw new DuplicateResourceException("Duplicate role_code: " + role.getRoleCode());
        }
        UUID id = role.getRoleId() != null ? role.getRoleId() : UUID.randomUUID();
        Role stored = new Role(id, role.getRoleCode(), role.getDisplayName(), role.getAuthorityLevel());
        rolesById.put(id, stored);
        return copy(stored);
    }

    private static Role copy(Role source) {
        return new Role(source.getRoleId(), source.getRoleCode(), source.getDisplayName(), source.getAuthorityLevel());
    }
}
