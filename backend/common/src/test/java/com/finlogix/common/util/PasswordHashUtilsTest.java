package com.finlogix.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finlogix.common.exceptions.ValidationException;
import org.junit.jupiter.api.Test;

class PasswordHashUtilsTest {

    @Test
    void hashesDeterministicallyAsLowercase64CharSha256Hex() {
        String hash = PasswordHashUtils.hashSha256("Victory@2026");
        assertEquals(64, hash.length());
        assertEquals(hash, PasswordHashUtils.hashSha256("Victory@2026"));
        assertNotEquals(hash, PasswordHashUtils.hashSha256("Other@2026"));
    }

    @Test
    void matchesExpectedDigestAndRejectsMismatches() {
        String hash = PasswordHashUtils.hashSha256("Secret123");
        assertTrue(PasswordHashUtils.matches("Secret123", hash));
        assertTrue(PasswordHashUtils.matches("Secret123", hash.toUpperCase()));
        assertFalse(PasswordHashUtils.matches("Wrong123", hash));
        assertFalse(PasswordHashUtils.matches(null, hash));
        assertFalse(PasswordHashUtils.matches("Secret123", "   "));
    }

    @Test
    void rejectsBlankRawPassword() {
        assertThrows(ValidationException.class, () -> PasswordHashUtils.hashSha256("   "));
        assertThrows(ValidationException.class, () -> PasswordHashUtils.hashSha256(null));
    }
}
