package com.driftify.auth.service;

import com.driftify.auth.security.config.JwtProperties;
import com.driftify.user.model.Role;
import com.driftify.user.model.User;
import com.driftify.user.model.enumeration.RoleName;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String USERNAME = "drift_user";

    private static final Duration TOKEN_EXPIRATION = Duration.ofHours(1);

    private static final String TOKEN_ISSUER = "driftify-api";

    private static final String TOKEN_AUDIENCE = "driftify-client";

    private static final Instant CURRENT_TIME = Instant.parse("2026-12-01T12:00:00Z");

    private static final String SECRET_KEY = Base64.getEncoder()
            .encodeToString(
                    "01234567890123456789012345678901"
                            .getBytes(StandardCharsets.UTF_8)
            );

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = createJwtProperties(TOKEN_EXPIRATION);
        Clock clock = Clock.fixed(CURRENT_TIME, ZoneOffset.UTC);

        jwtService = new JwtService(
                jwtProperties,
                clock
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
                () -> assertEquals(TOKEN_ISSUER, claims.getIssuer()),
                () -> assertEquals(List.of(TOKEN_AUDIENCE), claims.getAudience().stream().toList()),
                () -> assertNotNull(claims.getId()),
                () -> assertEquals("access", claims.get("token_type")),
                () -> assertEquals("John Doe", claims.get("fullName")),
                () -> assertEquals(
                        List.of(RoleName.ROLE_USER.name()),
                        claims.get("authorities", List.class)
                ),
                () -> assertEquals(CURRENT_TIME, claims.getIssuedAt().toInstant()),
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
    void shouldGenerateUniqueTokenIdentifierForEveryAccessToken() {
        User user = createUser(USERNAME);

        String firstToken = jwtService.generateToken(user);
        String secondToken = jwtService.generateToken(user);

        assertNotEquals(
                parseClaims(firstToken).getId(),
                parseClaims(secondToken).getId()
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
    void shouldRejectTokenFromUnexpectedIssuer() {
        String token = createToken("another-api", TOKEN_AUDIENCE, "access");

        assertThrows(
                JwtException.class,
                () -> jwtService.extractUsername(token)
        );
    }

    @Test
    void shouldRejectTokenForUnexpectedAudience() {
        String token = createToken(TOKEN_ISSUER, "another-client", "access");

        assertThrows(
                JwtException.class,
                () -> jwtService.extractUsername(token)
        );
    }

    @Test
    void shouldRejectTokenThatIsNotAnAccessToken() {
        String token = createToken(TOKEN_ISSUER, TOKEN_AUDIENCE, "refresh");

        assertThrows(
                JwtException.class,
                () -> jwtService.extractUsername(token)
        );
    }

    @Test
    void shouldRejectExpiredToken() {
        User user = createUser(USERNAME);
        String token = jwtService.generateToken(user);
        JwtService futureJwtService = new JwtService(
                createJwtProperties(TOKEN_EXPIRATION),
                Clock.fixed(CURRENT_TIME.plus(TOKEN_EXPIRATION).plusSeconds(1), ZoneOffset.UTC)
        );

        assertThrows(
                ExpiredJwtException.class,
                () -> futureJwtService.validateToken(token, user)
        );
    }

    private JwtProperties createJwtProperties(Duration accessTokenExpiration) {
        return new JwtProperties(
                SECRET_KEY,
                accessTokenExpiration,
                TOKEN_ISSUER,
                TOKEN_AUDIENCE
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
                .clock(() -> Date.from(CURRENT_TIME))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private String createToken(String issuer, String audience, String tokenType) {
        return Jwts.builder()
                .subject(USERNAME)
                .issuer(issuer)
                .audience()
                .add(audience)
                .and()
                .issuedAt(Date.from(CURRENT_TIME))
                .expiration(Date.from(CURRENT_TIME.plus(TOKEN_EXPIRATION)))
                .claim("token_type", tokenType)
                .signWith(signingKey(), Jwts.SIG.HS256)
                .compact();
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
