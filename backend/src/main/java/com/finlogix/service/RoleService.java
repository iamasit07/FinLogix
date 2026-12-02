package com.finlogix.service;

import com.finlogix.beans.Role;
import com.finlogix.enums.RoleCode;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for reading the 5 single-shop authority roles.
 */
public interface RoleService {

    List<Role> getAllRoles();

    Role getRoleById(UUID roleId);

    Role getRoleByCode(RoleCode roleCode);
}
