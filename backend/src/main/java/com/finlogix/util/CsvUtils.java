package com.finlogix.util;

import java.util.List;

/**
 * RFC-4180 compliant CSV formatting helper with proper quoting and escaping.
 */
public final class CsvUtils {

    private CsvUtils() {
    }

    /**
     * Escapes a single CSV field according to RFC-4180 rules:
     * encloses fields containing commas, double quotes, CR, or LF in double quotes,
     * doubling any internal double quote characters.
     */
    public static String escapeField(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuoting = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!needsQuoting) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    /**
     * Formats one CSV record from raw field values without trailing line terminator.
     */
    public static String formatRow(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escapeField(fields.get(i)));
        }
        return sb.toString();
    }
}
