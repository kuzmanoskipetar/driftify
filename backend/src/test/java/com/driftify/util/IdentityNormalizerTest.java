package com.driftify.util;

import com.driftify.exception.InvalidPhoneNumberException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IdentityNormalizerTest {

    @Test
    void shouldNormalizeUsernameByStrippingWhitespaceAndLowercasing() {
        String normalizedUsername = IdentityNormalizer.normalizeUsername(
                "  DRIFT_User  "
        );

        assertEquals("drift_user", normalizedUsername);
    }

    @Test
    void shouldNormalizeEmailByStrippingWhitespaceAndLowercasing() {
        String normalizedEmail = IdentityNormalizer.normalizeEmail(
                "  Drift.User@Example.COM  "
        );

        assertEquals("drift.user@example.com", normalizedEmail);
    }

    @Test
    void shouldNormalizeNameWithoutChangingLetterCase() {
        String normalizedName = IdentityNormalizer.normalizeName(
                "  John McDonald  "
        );

        assertEquals("John McDonald", normalizedName);
    }

    @Test
    void shouldNormalizeInternationalPhoneNumberToE164() {
        String normalizedPhoneNumber = IdentityNormalizer.normalizePhoneNumber(
                "  +389 (70) 123-456  "
        );

        assertEquals("+38970123456", normalizedPhoneNumber);
    }

    @Test
    void shouldRejectPhoneNumberWithoutInternationalCountryCode() {
        InvalidPhoneNumberException exception = assertThrows(
                InvalidPhoneNumberException.class,
                () -> IdentityNormalizer.normalizePhoneNumber("070 123 456")
        );

        assertEquals("Phone number must be a valid international number", exception.getMessage());
    }

    @Test
    void shouldRejectInvalidInternationalPhoneNumber() {
        InvalidPhoneNumberException exception = assertThrows(
                InvalidPhoneNumberException.class,
                () -> IdentityNormalizer.normalizePhoneNumber("+389123")
        );

        assertEquals("Phone number must be a valid international number", exception.getMessage());
    }

    @Test
    void shouldRejectPhoneNumberExtension() {
        InvalidPhoneNumberException exception = assertThrows(
                InvalidPhoneNumberException.class,
                () -> IdentityNormalizer.normalizePhoneNumber("+38970123456 ext. 12")
        );

        assertEquals("Phone number must be a valid international number", exception.getMessage());
    }

    @Test
    void shouldStripUnicodeWhitespace() {
        String normalizedName = IdentityNormalizer.normalizeName(
                "\u2003John Doe\u2003"
        );

        assertEquals("John Doe", normalizedName);
    }

    @Test
    void shouldPreserveNullValues() {
        assertAll(
                () -> assertNull(IdentityNormalizer.normalizeUsername(null)),
                () -> assertNull(IdentityNormalizer.normalizeEmail(null)),
                () -> assertNull(IdentityNormalizer.normalizeName(null)),
                () -> assertNull(IdentityNormalizer.normalizePhoneNumber(null))
        );
    }

    @Test
    void shouldNormalizeWhitespaceOnlyValueToEmptyString() {
        assertAll(
                () -> assertEquals("", IdentityNormalizer.normalizeUsername("   ")),
                () -> assertEquals("", IdentityNormalizer.normalizeEmail("   ")),
                () -> assertEquals("", IdentityNormalizer.normalizeName("   "))
        );
    }

    @Test
    void shouldRejectWhitespaceOnlyPhoneNumber() {
        assertThrows(
                InvalidPhoneNumberException.class,
                () -> IdentityNormalizer.normalizePhoneNumber("   ")
        );
    }
}
