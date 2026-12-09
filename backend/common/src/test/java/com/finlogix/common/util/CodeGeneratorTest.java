package com.finlogix.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.common.exceptions.ValidationException;
import java.time.Year;
import org.junit.jupiter.api.Test;

class CodeGeneratorTest {

    @Test
    void generatesValidPoAndSoDisplayCodes() {
        String year = String.valueOf(Year.now().getValue());
        String po = CodeGenerator.generatePurchaseOrderNumber();
        String so = CodeGenerator.generateSalesOrderNumber();

        assertTrue(po.matches("^PO-" + year + "-[0-9A-Z]{8}$"), "Unexpected PO code: " + po);
        assertTrue(so.matches("^SO-" + year + "-[0-9A-Z]{8}$"), "Unexpected SO code: " + so);
        assertTrue(po.length() <= 30);
        assertTrue(so.length() <= 30);
        assertNotEquals(po, CodeGenerator.generatePurchaseOrderNumber());
    }

    @Test
    void resolvesProvidedCodeOrGeneratesWhenNull() {
        assertEquals("PO-2026-001", CodeGenerator.resolveOrGeneratePurchaseOrderNumber("  PO-2026-001  "));
        assertEquals("SO-2026-101", CodeGenerator.resolveOrGenerateSalesOrderNumber("SO-2026-101"));

        String generatedPo = CodeGenerator.resolveOrGeneratePurchaseOrderNumber(null);
        assertTrue(generatedPo.startsWith("PO-"));

        String generatedSo = CodeGenerator.resolveOrGenerateSalesOrderNumber(null);
        assertTrue(generatedSo.startsWith("SO-"));
    }

    @Test
    void rejectsBlankOrOversizedProvidedCode() {
        assertThrows(ValidationException.class, () -> CodeGenerator.resolveOrGeneratePurchaseOrderNumber("   "));
        assertThrows(ValidationException.class,
                () -> CodeGenerator.resolveOrGenerateSalesOrderNumber("SO-" + "X".repeat(30)));
    }
}
