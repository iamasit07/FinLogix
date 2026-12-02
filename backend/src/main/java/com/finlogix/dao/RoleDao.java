package com.finlogix.dao;

import com.finlogix.beans.Role;
import com.finlogix.enums.RoleCode;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code roles}.
 */
public interface RoleDao {

    Optional<Role> findById(UUID roleId);

    Optional<Role> findByCode(RoleCode roleCode);

    List<Role> findAll();

    Role save(Role role);
}
