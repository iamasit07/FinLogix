package com.finlogix.util;

import com.finlogix.exceptions.ValidationException;

import java.security.SecureRandom;
import java.time.Year;

/**
 * Generates unique human-readable display codes (`PO-YYYY-XXXXXXXX`,
 * `SO-YYYY-XXXXXXXX`, max 30 chars).
 */
public final class CodeGenerator {

    private static final String ALPHANUM = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int RANDOM_SUFFIX_LENGTH = 8;
    private static final int MAX_DISPLAY_CODE_LENGTH = 30;
    private static final SecureRandom RANDOM = new SecureRandom();

    private CodeGenerator() {
    }

    public static String generatePurchaseOrderNumber() {
        return generateCode("PO");
    }

    public static String generateSalesOrderNumber() {
        return generateCode("SO");
    }

    /**
     * Validates a caller-supplied PO display code (if non-null) or generates a new
     * one when omitted.
     */
    public static String resolveOrGeneratePurchaseOrderNumber(String providedCode) {
        return resolveOrGenerate(providedCode, "PO", "poNumber");
    }

    /**
     * Validates a caller-supplied Sales Order display code (if non-null) or
     * generates a new one when omitted.
     */
    public static String resolveOrGenerateSalesOrderNumber(String providedCode) {
        return resolveOrGenerate(providedCode, "SO", "orderNumber");
    }

    private static String resolveOrGenerate(String providedCode, String prefix, String fieldName) {
        if (providedCode == null) {
            return generateCode(prefix);
        }
        String trimmed = ValidationUtils.requireNonBlank(providedCode, fieldName);
        if (trimmed.length() > MAX_DISPLAY_CODE_LENGTH) {
            throw new ValidationException(fieldName + " must not exceed " + MAX_DISPLAY_CODE_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static String generateCode(String prefix) {
        StringBuilder sb = new StringBuilder(prefix.length() + 1 + 4 + 1 + RANDOM_SUFFIX_LENGTH);
        sb.append(prefix)
                .append('-')
                .append(Year.now().getValue())
                .append('-');
        for (int i = 0; i < RANDOM_SUFFIX_LENGTH; i++) {
            sb.append(ALPHANUM.charAt(RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }
}
