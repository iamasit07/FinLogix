package com.finlogix.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Pure-JDK SHA-256 hex password hashing and constant-time verification
 * utility (used without Spring Security).
 */
public final class PasswordHashUtils {

    private PasswordHashUtils() {
    }

    /**
     * Computes the lowercase 64-character SHA-256 hex digest of a non-blank
     * password.
     */
    public static String hashSha256(String rawPassword) {
        String nonBlank = ValidationUtils.requireNonBlank(rawPassword, "password");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(nonBlank.getBytes(StandardCharsets.UTF_8));
            return toHex(encoded);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 MessageDigest algorithm is unavailable", e);
        }
    }

    /**
     * Verifies a raw password against a stored SHA-256 hex digest using
     * constant-time comparison.
     */
    public static boolean matches(String rawPassword, String expectedHexHash) {
        if (rawPassword == null || rawPassword.trim().isEmpty() || expectedHexHash == null
                || expectedHexHash.trim().isEmpty()) {
            return false;
        }
        String actualHash = hashSha256(rawPassword);
        return MessageDigest.isEqual(actualHash.getBytes(StandardCharsets.UTF_8),
                expectedHexHash.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
