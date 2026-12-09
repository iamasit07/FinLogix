package com.finlogix.authpolicy.dto;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.enums.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Request DTO for updating an existing staff account and its role assignments.
 */
public record UpdateUserRequest(
        @NotBlank String fullName,
        @NotBlank String email,
        @NotBlank String phone,
        String rawPassword,
        @NotNull UserStatus status,
        @NotEmpty List<@NotNull RoleCode> roleCodes) {
}
