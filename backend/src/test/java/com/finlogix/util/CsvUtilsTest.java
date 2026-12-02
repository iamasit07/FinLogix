package com.finlogix.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvUtilsTest {

    @Test
    @DisplayName("Escapes nulls, plain text, commas, double quotes, and CR/LF per RFC-4180")
    void escapesIndividualFieldsPerRfc4180() {
        assertEquals("", CsvUtils.escapeField(null));
        assertEquals("SG-BAT-01", CsvUtils.escapeField("SG-BAT-01"));
        assertEquals("\"Bat, English Willow\"", CsvUtils.escapeField("Bat, English Willow"));
        assertEquals("\"Grade \"\"A\"\" Bat\"", CsvUtils.escapeField("Grade \"A\" Bat"));
        assertEquals("\"Line1\nLine2\"", CsvUtils.escapeField("Line1\nLine2"));
        assertEquals("\"Line1\r\nLine2\"", CsvUtils.escapeField("Line1\r\nLine2"));
    }

    @Test
    @DisplayName("Formats complete multi-column RFC-4180 rows")
    void formatsCompleteRows() {
        String row = CsvUtils.formatRow(List.of(
                "SKU-100",
                "Bat, \"Pro\" Series\n2026",
                "Cricket",
                "12",
                "1000.00"
        ));
        assertEquals("SKU-100,\"Bat, \"\"Pro\"\" Series\n2026\",Cricket,12,1000.00", row);
    }
}
