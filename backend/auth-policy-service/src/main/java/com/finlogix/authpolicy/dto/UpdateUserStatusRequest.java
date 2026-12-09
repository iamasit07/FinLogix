package com.finlogix.authpolicy.dto;

import com.finlogix.common.enums.UserStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for updating a staff member's {@link UserStatus}.
 */
public record UpdateUserStatusRequest(@NotNull UserStatus status) {
}
