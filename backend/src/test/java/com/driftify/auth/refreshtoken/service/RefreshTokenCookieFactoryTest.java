package com.driftify.auth.refreshtoken.service;

import com.driftify.auth.refreshtoken.config.RefreshTokenCookieProperties;
import com.driftify.auth.refreshtoken.config.RefreshTokenProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RefreshTokenCookieFactoryTest {

    private static final Duration REFRESH_TOKEN_EXPIRATION = Duration.ofDays(30);
    private static final String RAW_REFRESH_TOKEN = "raw-refresh-token";

    @Test
    void shouldCreateProtectedRefreshTokenCookie() {
        RefreshTokenProperties refreshTokenProperties = new RefreshTokenProperties(
                REFRESH_TOKEN_EXPIRATION
        );

        RefreshTokenCookieProperties cookieProperties = new RefreshTokenCookieProperties(
                "driftify_refresh_token",
                "/api/v1/auth",
                true,
                "Strict"
        );

        RefreshTokenCookieFactory cookieFactory = new RefreshTokenCookieFactory(
                refreshTokenProperties,
                cookieProperties
        );

        IssuedRefreshToken refreshToken = new IssuedRefreshToken(
                RAW_REFRESH_TOKEN,
                LocalDateTime.of(2027, 1, 1, 12, 0)
        );

        ResponseCookie cookie = cookieFactory.create(refreshToken);

        assertAll(
                () -> assertEquals("driftify_refresh_token", cookie.getName()),
                () -> assertEquals(RAW_REFRESH_TOKEN, cookie.getValue()),
                () -> assertEquals("/api/v1/auth", cookie.getPath()),
                () -> assertEquals("Strict", cookie.getSameSite()),
                () -> assertEquals(REFRESH_TOKEN_EXPIRATION, cookie.getMaxAge()),
                () -> assertTrue(cookie.isHttpOnly()),
                () -> assertTrue(cookie.isSecure()),
                () -> assertFalse(cookie.toString().contains("Domain="))
        );
    }

    @Test
    void shouldCreateExpiredCookieForLogout() {
        RefreshTokenProperties refreshTokenProperties = new RefreshTokenProperties(
                REFRESH_TOKEN_EXPIRATION
        );

        RefreshTokenCookieProperties cookieProperties = new RefreshTokenCookieProperties(
                "driftify_refresh_token",
                "/api/v1/auth",
                true,
                "Strict"
        );

        RefreshTokenCookieFactory cookieFactory = new RefreshTokenCookieFactory(
                refreshTokenProperties,
                cookieProperties
        );

        ResponseCookie cookie = cookieFactory.clear();

        assertAll(
                () -> assertEquals("driftify_refresh_token", cookie.getName()),
                () -> assertEquals("", cookie.getValue()),
                () -> assertEquals("/api/v1/auth", cookie.getPath()),
                () -> assertEquals("Strict", cookie.getSameSite()),
                () -> assertEquals(Duration.ZERO, cookie.getMaxAge()),
                () -> assertTrue(cookie.isHttpOnly()),
                () -> assertTrue(cookie.isSecure())
        );
    }
}
