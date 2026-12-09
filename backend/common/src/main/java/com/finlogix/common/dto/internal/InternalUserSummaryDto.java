package com.finlogix.common.dto.internal;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import java.util.Set;
import java.util.UUID;

/**
 * Internal user summary returned by {@code auth-policy-service} via
 * {@code GET /internal/v1/users/{userId}}.
 */
public record InternalUserSummaryDto(
        UUID userId,
        String fullName,
        String email,
        UserStatus status,
        Set<RoleCode> roles) {

    public InternalUserSummaryDto {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
