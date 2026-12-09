package com.finlogix.authpolicy.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Login credentials request payload for {@code POST /api/v1/auth/login}.
 */
public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password) {
}
