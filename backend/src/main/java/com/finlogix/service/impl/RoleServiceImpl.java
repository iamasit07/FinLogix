package com.finlogix.service.impl;

import com.finlogix.beans.Role;
import com.finlogix.dao.RoleDao;
import com.finlogix.enums.RoleCode;
import com.finlogix.exceptions.ResourceNotFoundException;
import com.finlogix.service.RoleService;
import com.finlogix.util.ValidationUtils;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Constructor-injected role lookup service.
 */
public class RoleServiceImpl implements RoleService {

    private final RoleDao roleDao;

    public RoleServiceImpl(RoleDao roleDao) {
        this.roleDao = Objects.requireNonNull(roleDao, "roleDao must not be null");
    }

    @Override
    public List<Role> getAllRoles() {
        return roleDao.findAll();
    }

    @Override
    public Role getRoleById(UUID roleId) {
        ValidationUtils.requireNonNull(roleId, "roleId");
        return roleDao.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleId));
    }

    @Override
    public Role getRoleByCode(RoleCode roleCode) {
        ValidationUtils.requireNonNull(roleCode, "roleCode");
        return roleDao.findByCode(roleCode)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleCode));
    }
}
