package com.driftify.auth.passwordreset.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordResetTokenHasherTest {

    private final PasswordResetTokenHasher tokenHasher = new PasswordResetTokenHasher();

    @Test
    void shouldCreateStableSha256HashWithoutStoringRawToken() {
        String firstHash = tokenHasher.hash("password-reset-token");
        String secondHash = tokenHasher.hash("password-reset-token");

        assertAll(
                () -> assertEquals(firstHash, secondHash),
                () -> assertEquals(64, firstHash.length()),
                () -> assertTrue(firstHash.matches("^[0-9a-f]{64}$")),
                () -> assertNotEquals("password-reset-token", firstHash)
        );
    }

    @Test
    void shouldRejectBlankToken() {
        assertThrows(
                IllegalArgumentException.class,
                () -> tokenHasher.hash(" ")
        );
    }
}
