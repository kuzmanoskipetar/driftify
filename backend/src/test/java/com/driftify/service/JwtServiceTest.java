package com.driftify.service;

import com.driftify.model.Role;
import com.driftify.model.User;
import com.driftify.model.enumeration.RoleName;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String USERNAME = "drift_user";

    private static final Duration TOKEN_EXPIRATION = Duration.ofHours(1);

    private static final String SECRET_KEY = Base64.getEncoder()
            .encodeToString(
                    "01234567890123456789012345678901"
                            .getBytes(StandardCharsets.UTF_8)
            );

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();

        ReflectionTestUtils.setField(
                jwtService,
                "secretKey",
                SECRET_KEY
        );

        ReflectionTestUtils.setField(
                jwtService,
                "tokenExpiration",
                TOKEN_EXPIRATION
        );
    }

    @Test
    void shouldGenerateSignedTokenWithSubjectAuthoritiesAndCustomClaims() {
        User user = createUser(USERNAME);

        String token = jwtService.generateToken(
                Map.of("fullName", "John Doe"),
                user
        );

        Claims claims = parseClaims(token);

        assertAll(
                () -> assertEquals(USERNAME, claims.getSubject()),
                () -> assertEquals("John Doe", claims.get("fullName")),
                () -> assertEquals(
                        List.of(RoleName.ROLE_USER.name()),
                        claims.get("authorities", List.class)
                ),
                () -> assertNotNull(claims.getIssuedAt()),
                () -> assertNotNull(claims.getExpiration()),
                () -> assertEquals(
                        TOKEN_EXPIRATION,
                        Duration.between(
                                claims.getIssuedAt().toInstant(),
                                claims.getExpiration().toInstant()
                        )
                )
        );
    }

    @Test
    void shouldGenerateTokenWithoutAdditionalClaims() {
        User user = createUser(USERNAME);

        String token = jwtService.generateToken(user);

        Claims claims = parseClaims(token);

        assertAll(
                () -> assertEquals(USERNAME, claims.getSubject()),
                () -> assertNull(claims.get("fullName")),
                () -> assertEquals(
                        List.of(RoleName.ROLE_USER.name()),
                        claims.get("authorities", List.class)
                )
        );
    }

    @Test
    void shouldExtractUsernameFromValidToken() {
        User user = createUser(USERNAME);

        String token = jwtService.generateToken(user);

        String extractedUsername = jwtService.extractUsername(token);

        assertEquals(USERNAME, extractedUsername);
    }

    @Test
    void shouldValidateTokenForMatchingUser() {
        User user = createUser(USERNAME);

        String token = jwtService.generateToken(user);

        boolean validToken = jwtService.validateToken(token, user);

        assertTrue(validToken);
    }

    @Test
    void shouldRejectTokenForDifferentUser() {
        User tokenOwner = createUser(USERNAME);
        User differentUser = createUser("different_user");

        String token = jwtService.generateToken(tokenOwner);

        boolean validToken = jwtService.validateToken(token, differentUser);

        assertFalse(validToken);
    }

    @Test
    void shouldRejectTokenWithModifiedSignature() {
        User user = createUser(USERNAME);

        String token = jwtService.generateToken(user);
        String modifiedToken = modifyLastCharacter(token);

        assertThrows(
                JwtException.class,
                () -> jwtService.extractUsername(modifiedToken)
        );
    }

    @Test
    void shouldRejectExpiredToken() {
        ReflectionTestUtils.setField(
                jwtService,
                "tokenExpiration",
                Duration.ofSeconds(-1)
        );

        User user = createUser(USERNAME);

        String expiredToken = jwtService.generateToken(user);

        assertThrows(
                ExpiredJwtException.class,
                () -> jwtService.validateToken(expiredToken, user)
        );
    }

    private User createUser(String username) {
        Role userRole = Role.builder()
                .id(1L)
                .name(RoleName.ROLE_USER)
                .build();

        return User.builder()
                .id(1L)
                .username(username)
                .roles(List.of(userRole))
                .build();
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey signingKey() {
        byte[] decodedSecretKey = Decoders.BASE64.decode(SECRET_KEY);

        return Keys.hmacShaKeyFor(decodedSecretKey);
    }

    private String modifyLastCharacter(String token) {
        char lastCharacter = token.charAt(token.length() - 1);
        char replacementCharacter = lastCharacter == 'a'
                ? 'b'
                : 'a';

        return token.substring(0, token.length() - 1) + replacementCharacter;
    }
}