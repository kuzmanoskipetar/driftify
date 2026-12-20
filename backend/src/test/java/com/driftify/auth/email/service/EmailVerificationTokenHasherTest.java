package com.driftify.auth.email.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailVerificationTokenHasherTest {

    private final EmailVerificationTokenHasher tokenHasher =
            new EmailVerificationTokenHasher();

    @Test
    void shouldProduceStableSha256Hash() {
        String firstHash = tokenHasher.hash("email-verification-token");
        String secondHash = tokenHasher.hash("email-verification-token");

        assertEquals(firstHash, secondHash);
        assertEquals(64, firstHash.length());
    }

    @Test
    void shouldProduceDifferentHashesForDifferentTokens() {
        String firstHash = tokenHasher.hash("first-token");
        String secondHash = tokenHasher.hash("second-token");

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void shouldRejectBlankToken() {
        assertThrows(
                IllegalArgumentException.class,
                () -> tokenHasher.hash(" ")
        );
    }
}
