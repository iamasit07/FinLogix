package com.finlogix.common.security;

import com.finlogix.common.exceptions.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Protects {@code /internal/v1/**} endpoints using constant-time validation of
 * the {@code X-Internal-Service-Key} header.
 */
public class InternalServiceAuthInterceptor implements HandlerInterceptor {

    public static final String HEADER_NAME = "X-Internal-Service-Key";

    private final byte[] expectedKeyBytes;

    public InternalServiceAuthInterceptor(String expectedServiceKey) {
        if (expectedServiceKey == null || expectedServiceKey.trim().isEmpty()) {
            throw new IllegalArgumentException("finlogix.internal.service-key must not be blank.");
        }
        this.expectedKeyBytes = expectedServiceKey.trim().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String providedKey = request.getHeader(HEADER_NAME);
        if (providedKey == null || providedKey.trim().isEmpty()) {
            throw new UnauthorizedException("Missing " + HEADER_NAME + " header.");
        }
        byte[] providedBytes = providedKey.trim().getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expectedKeyBytes, providedBytes)) {
            throw new UnauthorizedException("Invalid " + HEADER_NAME + " header.");
        }
        return true;
    }
}
