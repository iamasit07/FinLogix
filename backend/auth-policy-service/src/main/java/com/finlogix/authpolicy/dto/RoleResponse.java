package com.finlogix.authpolicy.dto;

import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.common.enums.RoleCode;
import java.util.UUID;

/**
 * Response DTO representing an RBAC role catalog entry.
 */
public record RoleResponse(
        UUID roleId,
        RoleCode roleCode,
        String displayName,
        short authorityLevel) {

    public static RoleResponse from(RoleEntity entity) {
        return new RoleResponse(entity.getRoleId(), entity.getRoleCode(), entity.getDisplayName(),
                entity.getAuthorityLevel());
    }
}
