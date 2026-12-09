package com.finlogix.authpolicy.service.impl;

import com.finlogix.authpolicy.dto.RoleResponse;
import com.finlogix.authpolicy.repository.RoleRepository;
import com.finlogix.authpolicy.service.RoleService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ResourceNotFoundException;
import com.finlogix.common.util.ValidationUtils;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only RBAC role catalog service.
 */
@Service
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;

    public RoleServiceImpl(RoleRepository roleRepository) {
        this.roleRepository = Objects.requireNonNull(roleRepository, "roleRepository must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> getAllRoles() {
        return roleRepository.findAllByOrderByAuthorityLevelAscRoleCodeAsc().stream()
                .map(RoleResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponse getRoleById(UUID roleId) {
        ValidationUtils.requireNonNull(roleId, "roleId");
        return roleRepository.findById(roleId)
                .map(RoleResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleId));
    }

    @Override
    @Transactional(readOnly = true)
    public RoleResponse getRoleByCode(RoleCode roleCode) {
        ValidationUtils.requireNonNull(roleCode, "roleCode");
        return roleRepository.findByRoleCode(roleCode)
                .map(RoleResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleCode));
    }
}
