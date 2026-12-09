package com.finlogix.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finlogix.common.exceptions.ValidationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ValidationUtilsTest {

    @Nested
    @DisplayName("String, Phone, GSTIN & Email Checks")
    class StringFormats {
        @Test
        void trimsValidNonBlankStrings() {
            assertEquals("Victory Sports", ValidationUtils.requireNonBlank("  Victory Sports  ", "shopName"));
            assertThrows(ValidationException.class, () -> ValidationUtils.requireNonBlank("   ", "shopName"));
            assertThrows(ValidationException.class, () -> ValidationUtils.requireNonBlank(null, "shopName"));
        }

        @Test
        void validatesIndianMobileNumbers() {
            assertEquals("9876543210", ValidationUtils.requireValidIndianPhone(" 9876543210 ", "phone"));
            assertEquals("6000000000", ValidationUtils.requireValidIndianPhone("6000000000", "phone"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireValidIndianPhone("5876543210", "phone"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireValidIndianPhone("987654321", "phone"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireValidIndianPhone("98765432101", "phone"));
        }

        @Test
        void validatesIndianGstins() {
            assertEquals("27AABCV1234K1Z5", ValidationUtils.requireValidGstin("27AABCV1234K1Z5", "gstin"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireValidGstin("27aabcv1234k1z5", "gstin"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireValidGstin("27AABCV1234K1A5", "gstin"));
            assertThrows(ValidationException.class, () -> ValidationUtils.requireValidGstin("INVALID", "gstin"));
        }

        @Test
        void validatesEmails() {
            assertEquals("owner@victorysports.in",
                    ValidationUtils.requireValidEmail(" owner@victorysports.in ", "email"));
            assertThrows(ValidationException.class, () -> ValidationUtils.requireValidEmail("bad-email", "email"));
        }
    }

    @Nested
    @DisplayName("Numeric Bounds")
    class NumericBounds {
        @Test
        void enforcesZeroAndPositiveBoundaries() {
            assertEquals(BigDecimal.ZERO, ValidationUtils.requireNonNegative(BigDecimal.ZERO, "limit"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireNonNegative(new BigDecimal("-0.01"), "limit"));

            assertEquals(new BigDecimal("0.01"), ValidationUtils.requirePositive(new BigDecimal("0.01"), "price"));
            assertThrows(ValidationException.class, () -> ValidationUtils.requirePositive(BigDecimal.ZERO, "price"));

            assertEquals(0, ValidationUtils.requireNonNegative(0, "qty"));
            assertThrows(ValidationException.class, () -> ValidationUtils.requireNonNegative(-1, "qty"));

            assertEquals(1, ValidationUtils.requirePositive(1, "qty"));
            assertThrows(ValidationException.class, () -> ValidationUtils.requirePositive(0, "qty"));
        }

        @Test
        void enforcesInclusiveRange() {
            BigDecimal hundred = new BigDecimal("100.00");
            assertEquals(BigDecimal.ZERO,
                    ValidationUtils.requireRange(BigDecimal.ZERO, BigDecimal.ZERO, hundred, "pct"));
            assertEquals(hundred, ValidationUtils.requireRange(hundred, BigDecimal.ZERO, hundred, "pct"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireRange(new BigDecimal("100.01"), BigDecimal.ZERO, hundred, "pct"));
            assertThrows(ValidationException.class,
                    () -> ValidationUtils.requireRange(new BigDecimal("-0.01"), BigDecimal.ZERO, hundred, "pct"));
        }
    }
}
