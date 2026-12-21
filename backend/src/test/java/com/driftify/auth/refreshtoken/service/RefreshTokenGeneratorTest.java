package com.driftify.auth.refreshtoken.service;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenGeneratorTest {

    private final RefreshTokenGenerator refreshTokenGenerator = new RefreshTokenGenerator();

    @Test
    void shouldGenerateUrlSafeTokenWithThirtyTwoRandomBytes() {
        String token = refreshTokenGenerator.generate();

        byte[] decodedToken = Base64.getUrlDecoder().decode(token);

        assertAll(
                () -> assertEquals(43, token.length()),
                () -> assertEquals(32, decodedToken.length),
                () -> assertTrue(token.matches("^[A-Za-z0-9_-]+$"))
        );
    }

    @Test
    void shouldGenerateDifferentTokenForEveryInvocation() {
        String firstToken = refreshTokenGenerator.generate();
        String secondToken = refreshTokenGenerator.generate();

        assertNotEquals(firstToken, secondToken);
    }
}
