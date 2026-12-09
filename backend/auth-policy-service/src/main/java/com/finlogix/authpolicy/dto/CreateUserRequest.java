package com.finlogix.authpolicy.dto;

import com.finlogix.common.enums.RoleCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Request DTO for creating a new single-shop staff account.
 */
public record CreateUserRequest(
        @NotBlank String fullName,
        @NotBlank String email,
        @NotBlank String phone,
        @NotBlank String rawPassword,
        @NotEmpty List<@NotNull RoleCode> roleCodes) {
}
