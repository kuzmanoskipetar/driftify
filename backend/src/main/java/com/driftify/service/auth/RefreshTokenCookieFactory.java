package com.driftify.service.auth;

import com.driftify.config.RefreshTokenCookieProperties;
import com.driftify.config.RefreshTokenProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RefreshTokenCookieFactory {

    private final RefreshTokenProperties refreshTokenProperties;
    private final RefreshTokenCookieProperties cookieProperties;

    public ResponseCookie create(IssuedRefreshToken refreshToken) {
        return ResponseCookie.from(
                        cookieProperties.name(),
                        refreshToken.value()
                )
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(cookieProperties.path())
                .maxAge(refreshTokenProperties.expiration())
                .build();
    }
}
