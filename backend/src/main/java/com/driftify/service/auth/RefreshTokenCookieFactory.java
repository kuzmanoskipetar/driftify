package com.driftify.service.auth;

import com.driftify.config.RefreshTokenCookieProperties;
import com.driftify.config.RefreshTokenProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RefreshTokenCookieFactory {

    private final RefreshTokenProperties refreshTokenProperties;
    private final RefreshTokenCookieProperties cookieProperties;

    public ResponseCookie create(IssuedRefreshToken refreshToken) {
        return baseCookie(refreshToken.value())
                .maxAge(refreshTokenProperties.expiration())
                .build();
    }

    public ResponseCookie clear() {
        return baseCookie("")
                .maxAge(Duration.ZERO)
                .build();
    }

    private ResponseCookie.ResponseCookieBuilder baseCookie(String value) {
        return ResponseCookie.from(
                cookieProperties.name(), value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(cookieProperties.path());
    }
}
