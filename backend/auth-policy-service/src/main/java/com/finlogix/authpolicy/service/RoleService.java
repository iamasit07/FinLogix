package com.finlogix.authpolicy.service;

import com.finlogix.authpolicy.dto.RoleResponse;
import com.finlogix.common.enums.RoleCode;
import java.util.List;
import java.util.UUID;

/**
 * Role catalog lookup operations.
 */
public interface RoleService {

    List<RoleResponse> getAllRoles();

    RoleResponse getRoleById(UUID roleId);

    RoleResponse getRoleByCode(RoleCode roleCode);
}
