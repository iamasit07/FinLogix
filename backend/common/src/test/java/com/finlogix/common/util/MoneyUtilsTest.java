package com.finlogix.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.common.exceptions.ValidationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class MoneyUtilsTest {

    @Nested
    @DisplayName("Scale and Rounding")
    class ScaleAndRounding {
        @Test
        void scalesHalfUpToTwoDecimals() {
            assertEquals(new BigDecimal("12.35"), MoneyUtils.scale(new BigDecimal("12.345")));
            assertEquals(new BigDecimal("12.34"), MoneyUtils.scale(new BigDecimal("12.344")));
            assertNull(MoneyUtils.scale(null));
        }

        @Test
        void orZeroNormalizesNullAndZero() {
            assertEquals(new BigDecimal("0.00"), MoneyUtils.orZero(null));
            assertEquals(new BigDecimal("0.00"), MoneyUtils.orZero(BigDecimal.ZERO));
            assertEquals(new BigDecimal("42.50"), MoneyUtils.orZero(new BigDecimal("42.5")));
        }

        @Test
        void scalesIntermediateToSixDecimals() {
            assertEquals(new BigDecimal("1.234568"), MoneyUtils.scaleIntermediate(new BigDecimal("1.2345678")));
            assertNull(MoneyUtils.scaleIntermediate(null));
        }
    }

    @Nested
    @DisplayName("Division, Multiplication & Percentages")
    class Arithmetic {
        @Test
        void dividesWithSixDecimalIntermediatePrecision() {
            assertEquals(new BigDecimal("33.33"), MoneyUtils.divide(new BigDecimal("100"), new BigDecimal("3")));
            assertEquals(new BigDecimal("33.333333"),
                    MoneyUtils.divideIntermediate(new BigDecimal("100"), new BigDecimal("3")));
        }

        @Test
        void computesPercentageHalfUp() {
            assertEquals(new BigDecimal("12.50"),
                    MoneyUtils.percentageOf(new BigDecimal("250.00"), new BigDecimal("5.00")));
            assertEquals(new BigDecimal("0.00"), MoneyUtils.percentageOf(new BigDecimal("250.00"), BigDecimal.ZERO));
        }

        @Test
        void multipliesAndScales() {
            assertEquals(new BigDecimal("25.05"), MoneyUtils.multiply(new BigDecimal("10.02"), new BigDecimal("2.5")));
        }

        @Test
        void rejectsNullOrZeroDivisor() {
            assertThrows(ValidationException.class, () -> MoneyUtils.divide(BigDecimal.TEN, BigDecimal.ZERO));
            assertThrows(ValidationException.class, () -> MoneyUtils.divide(BigDecimal.TEN, null));
            assertThrows(ValidationException.class, () -> MoneyUtils.divide(null, BigDecimal.ONE));
            assertThrows(ValidationException.class, () -> MoneyUtils.multiply(null, BigDecimal.ONE));
            assertThrows(ValidationException.class, () -> MoneyUtils.percentageOf(BigDecimal.TEN, null));
        }
    }

    @Nested
    @DisplayName("Predicates & Max")
    class Predicates {
        @Test
        void evaluatesSignHelpersAndMax() {
            assertTrue(MoneyUtils.isZero(null));
            assertTrue(MoneyUtils.isZero(new BigDecimal("0.00")));
            assertFalse(MoneyUtils.isZero(new BigDecimal("0.01")));

            assertTrue(MoneyUtils.isNegative(new BigDecimal("-0.01")));
            assertFalse(MoneyUtils.isNegative(BigDecimal.ZERO));

            assertTrue(MoneyUtils.isPositive(new BigDecimal("0.01")));
            assertFalse(MoneyUtils.isPositive(BigDecimal.ZERO));

            assertEquals(new BigDecimal("50.00"), MoneyUtils.max(new BigDecimal("10"), new BigDecimal("50")));
            assertEquals(new BigDecimal("10.00"), MoneyUtils.max(new BigDecimal("10"), null));
        }
    }
}
