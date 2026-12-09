package com.finlogix.common.util;

import com.finlogix.common.exceptions.ValidationException;
import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Shared domain validation helpers for text, Indian phone numbers, Indian
 * GSTINs, emails, and numeric bounds.
 */
public final class ValidationUtils {

    public static final Pattern INDIAN_MOBILE_PATTERN = Pattern.compile("^[6-9]\\d{9}$");
    public static final Pattern INDIAN_GSTIN_PATTERN = Pattern
            .compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");
    public static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private ValidationUtils() {
    }

    public static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new ValidationException(fieldName + " must not be null.");
        }
        return value;
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(fieldName + " must not be blank.");
        }
        return value.trim();
    }

    public static String requireValidIndianPhone(String phone, String fieldName) {
        String trimmed = requireNonBlank(phone, fieldName);
        if (!INDIAN_MOBILE_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " must be a valid 10-digit Indian mobile number.");
        }
        return trimmed;
    }

    public static String requireValidGstin(String gstin, String fieldName) {
        String trimmed = requireNonBlank(gstin, fieldName);
        if (!INDIAN_GSTIN_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " must be a valid 15-character uppercase Indian GSTIN.");
        }
        return trimmed;
    }

    public static String requireValidEmail(String email, String fieldName) {
        String trimmed = requireNonBlank(email, fieldName);
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " must be a valid email address.");
        }
        return trimmed;
    }

    public static BigDecimal requireNonNegative(BigDecimal value, String fieldName) {
        requireNonNull(value, fieldName);
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException(fieldName + " must be >= 0.");
        }
        return value;
    }

    public static BigDecimal requirePositive(BigDecimal value, String fieldName) {
        requireNonNull(value, fieldName);
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException(fieldName + " must be > 0.");
        }
        return value;
    }

    public static BigDecimal requireRange(BigDecimal value, BigDecimal min, BigDecimal max, String fieldName) {
        requireNonNull(value, fieldName);
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new ValidationException(fieldName + " must be between " + min + " and " + max + ".");
        }
        return value;
    }

    public static int requireNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new ValidationException(fieldName + " must be >= 0.");
        }
        return value;
    }

    public static int requirePositive(int value, String fieldName) {
        if (value <= 0) {
            throw new ValidationException(fieldName + " must be > 0.");
        }
        return value;
    }
}
