package com.driftify.auth.email.service;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class EmailVerificationTokenGeneratorTest {

    private final EmailVerificationTokenGenerator tokenGenerator =
            new EmailVerificationTokenGenerator();

    @Test
    void shouldGenerateUrlSafeTokenWithThirtyTwoRandomBytes() {
        String token = tokenGenerator.generate();

        byte[] decodedToken = Base64.getUrlDecoder().decode(token);

        assertEquals(32, decodedToken.length);
    }

    @Test
    void shouldGenerateDifferentTokens() {
        String firstToken = tokenGenerator.generate();
        String secondToken = tokenGenerator.generate();

        assertNotEquals(firstToken, secondToken);
    }
}
