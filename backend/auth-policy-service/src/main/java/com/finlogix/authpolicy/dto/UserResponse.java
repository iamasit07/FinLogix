package com.finlogix.authpolicy.dto;

import com.finlogix.authpolicy.entity.RoleEntity;
import com.finlogix.authpolicy.entity.UserEntity;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Safe staff response DTO omitting {@code password_hash}.
 */
public record UserResponse(
        UUID userId,
        String fullName,
        String email,
        String phone,
        UserStatus status,
        UUID createdBy,
        OffsetDateTime createdAt,
        List<RoleCode> roleCodes,
        List<String> roleDisplayNames,
        Integer authorityLevel) {

    public UserResponse {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
        roleDisplayNames = roleDisplayNames == null ? List.of() : List.copyOf(roleDisplayNames);
    }

    public static UserResponse from(UserEntity user) {
        List<RoleEntity> sortedRoles = user.getRoles() == null ? List.of()
                : user.getRoles().stream()
                        .sorted(Comparator.comparingInt(RoleEntity::getAuthorityLevel)
                                .thenComparing(r -> r.getRoleCode().name()))
                        .toList();

        List<RoleCode> codes = sortedRoles.stream().map(RoleEntity::getRoleCode).toList();
        List<String> names = sortedRoles.stream().map(RoleEntity::getDisplayName).toList();
        Integer minLevel = sortedRoles.stream()
                .map(r -> (int) r.getAuthorityLevel())
                .min(Integer::compareTo)
                .orElse(null);

        return new UserResponse(user.getUserId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus(), user.getCreatedBy(), user.getCreatedAt(), codes, names, minLevel);
    }
}
