package com.driftify.auth.security.config;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "application.security.jwt")
public record JwtProperties(
        @NotBlank
        String secretKey,

        @NotNull
        Duration accessTokenExpiration,

        @NotBlank
        String issuer,

        @NotBlank
        String audience
) {

    private static final int MINIMUM_HS256_KEY_LENGTH_BYTES = 32;

    public JwtProperties {
        validateAccessTokenExpiration(accessTokenExpiration);
        validateSecretKey(secretKey);
    }

    private static void validateAccessTokenExpiration(Duration accessTokenExpiration) {
        if (accessTokenExpiration != null && (accessTokenExpiration.isZero() || accessTokenExpiration.isNegative())) {
            throw new IllegalArgumentException("JWT access token expiration must be greater than zero");
        }
    }

    private static void validateSecretKey(String secretKey) {
        if (secretKey == null || secretKey.isBlank()) {
            return;
        }

        try {
            byte[] decodedSecretKey = Decoders.BASE64.decode(secretKey);

            if (decodedSecretKey.length < MINIMUM_HS256_KEY_LENGTH_BYTES) {
                throw new IllegalArgumentException("JWT secret key must contain at least 32 decoded bytes for HS256");
            }
        } catch (DecodingException exception) {
            throw new IllegalArgumentException("JWT secret key must be valid Base64", exception);
        }
    }
}
