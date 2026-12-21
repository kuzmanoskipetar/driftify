package com.driftify.auth.refreshtoken.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenHasherTest {

    private static final String RAW_TOKEN = "raw-refresh-token";

    private static final String EXPECTED_HASH =
            "0881b36898a91d864edaf39d2b2bd5801d5f873e3142a9ec5b3b574c4f6b51e5";

    private final RefreshTokenHasher refreshTokenHasher = new RefreshTokenHasher();

    @Test
    void shouldHashRefreshTokenUsingSha256LowercaseHex() {
        String tokenHash = refreshTokenHasher.hash(RAW_TOKEN);

        assertAll(
                () -> assertEquals(EXPECTED_HASH, tokenHash),
                () -> assertEquals(64, tokenHash.length()),
                () -> assertTrue(tokenHash.matches("^[0-9a-f]{64}$"))
        );
    }

    @Test
    void shouldGenerateSameHashForSameRefreshToken() {
        assertEquals(
                refreshTokenHasher.hash(RAW_TOKEN),
                refreshTokenHasher.hash(RAW_TOKEN)
        );
    }

    @Test
    void shouldRejectBlankRefreshToken() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> refreshTokenHasher.hash(" ")
        );

        assertEquals("Refresh token must not be blank", exception.getMessage());
    }
}
