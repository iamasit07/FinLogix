package com.finlogix.authpolicy.dto;

/**
 * Stateless JWT login response containing the bearer token and safe user
 * profile.
 */
public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        UserResponse user) {
}
