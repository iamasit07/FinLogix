package com.finlogix.common.util;

import com.finlogix.common.exceptions.ValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Monetary and percentage arithmetic helpers enforcing {@link BigDecimal}
 * precision. Final persisted/returned values use scale 2
 * ({@link RoundingMode#HALF_UP}); intermediate division uses scale 6
 * ({@link RoundingMode#HALF_UP}).
 */
public final class MoneyUtils {

    public static final int MONEY_SCALE = 2;
    public static final int INTERMEDIATE_SCALE = 6;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING);
    public static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private MoneyUtils() {
    }

    /**
     * Rounds a non-null {@link BigDecimal} to scale 2 using
     * {@link RoundingMode#HALF_UP}. Returns {@code null} when input is
     * {@code null}.
     */
    public static BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(MONEY_SCALE, ROUNDING);
    }

    /**
     * Returns {@link #ZERO} (`0.00`) when {@code value} is {@code null}, otherwise
     * scales to 2 decimals.
     */
    public static BigDecimal orZero(BigDecimal value) {
        return value == null ? ZERO : value.setScale(MONEY_SCALE, ROUNDING);
    }

    /**
     * Rounds a non-null {@link BigDecimal} to intermediate scale 6 using
     * {@link RoundingMode#HALF_UP}.
     */
    public static BigDecimal scaleIntermediate(BigDecimal value) {
        return value == null ? null : value.setScale(INTERMEDIATE_SCALE, ROUNDING);
    }

    /**
     * Divides {@code numerator} by {@code denominator} at intermediate scale 6
     * (`HALF_UP`).
     */
    public static BigDecimal divideIntermediate(BigDecimal numerator, BigDecimal denominator) {
        if (numerator == null) {
            throw new ValidationException("Numerator must not be null.");
        }
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            throw new ValidationException("Denominator must be non-null and non-zero.");
        }
        return numerator.divide(denominator, INTERMEDIATE_SCALE, ROUNDING);
    }

    /**
     * Divides {@code numerator} by {@code denominator} using scale 6 intermediate
     * precision, then rounds the final result to scale 2 (`HALF_UP`).
     */
    public static BigDecimal divide(BigDecimal numerator, BigDecimal denominator) {
        return divideIntermediate(numerator, denominator).setScale(MONEY_SCALE, ROUNDING);
    }

    /**
     * Multiplies two values and rounds to scale 2 (`HALF_UP`).
     */
    public static BigDecimal multiply(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            throw new ValidationException("Multiplication operands must not be null.");
        }
        return left.multiply(right).setScale(MONEY_SCALE, ROUNDING);
    }

    /**
     * Computes {@code (base * pct) / 100} via intermediate scale 6 and returns
     * scale 2 (`HALF_UP`).
     */
    public static BigDecimal percentageOf(BigDecimal base, BigDecimal pct) {
        if (base == null || pct == null) {
            throw new ValidationException("Base amount and percentage must not be null.");
        }
        BigDecimal numerator = base.multiply(pct);
        return divide(numerator, ONE_HUNDRED);
    }

    public static boolean isZero(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) == 0;
    }

    public static boolean isNegative(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) < 0;
    }

    public static boolean isPositive(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0;
    }

    public static BigDecimal max(BigDecimal a, BigDecimal b) {
        BigDecimal left = orZero(a);
        BigDecimal right = orZero(b);
        return left.compareTo(right) >= 0 ? left : right;
    }
}
