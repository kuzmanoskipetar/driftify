package com.driftify.auth.refreshtoken.repository;

import com.driftify.auth.refreshtoken.model.RefreshToken;
import com.driftify.user.model.User;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class RefreshTokenRepositoryTest {

    private static final String TOKEN_HASH = "a".repeat(64);

    private static final String SECOND_TOKEN_HASH = "b".repeat(64);

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 1, 12, 0);

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldPersistAndFindActiveRefreshTokenForUpdate() {
        User user = saveUser();
        UUID familyId = UUID.randomUUID();

        RefreshToken savedToken = refreshTokenRepository.saveAndFlush(
                buildToken(user, TOKEN_HASH, familyId)
        );

        entityManager.clear();

        RefreshToken foundToken = refreshTokenRepository
                .findByTokenHashForUpdate(TOKEN_HASH)
                .orElseThrow();

        assertAll(
                () -> assertEquals(savedToken.getId(), foundToken.getId()),
                () -> assertEquals(user.getId(), foundToken.getUser().getId()),
                () -> assertEquals(TOKEN_HASH, foundToken.getTokenHash()),
                () -> assertEquals(familyId, foundToken.getFamilyId()),
                () -> assertEquals(CREATED_AT, foundToken.getCreatedAt()),
                () -> assertEquals(CREATED_AT.plusDays(30), foundToken.getExpiresAt()),
                () -> assertNull(foundToken.getRevokedAt()),
                () -> assertNull(foundToken.getRevocationReason()),
                () -> assertEquals(0L, foundToken.getVersion())
        );
    }

    @Test
    void shouldAllowMultipleActiveRefreshTokensForSameUser() {
        User user = saveUser();

        RefreshToken firstToken = refreshTokenRepository.saveAndFlush(
                buildToken(user, TOKEN_HASH, UUID.randomUUID())
        );
        RefreshToken secondToken = refreshTokenRepository.saveAndFlush(
                buildToken(user, SECOND_TOKEN_HASH, UUID.randomUUID())
        );

        assertNotEquals(firstToken.getId(), secondToken.getId());
    }

    @Test
    void shouldRejectDuplicateRefreshTokenHash() {
        User user = saveUser();

        refreshTokenRepository.saveAndFlush(
                buildToken(user, TOKEN_HASH, UUID.randomUUID())
        );

        RefreshToken duplicateToken = buildToken(
                user,
                TOKEN_HASH,
                UUID.randomUUID()
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> refreshTokenRepository.saveAndFlush(duplicateToken)
        );
    }

    @Test
    void shouldRejectRevokedTokenWithoutRevocationReason() {
        User user = saveUser();
        RefreshToken token = buildToken(user, TOKEN_HASH, UUID.randomUUID());
        token.setRevokedAt(CREATED_AT.plusHours(1));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> refreshTokenRepository.saveAndFlush(token)
        );
    }

    @Test
    void shouldPersistRevokedRefreshTokenWithReason() {
        User user = saveUser();
        RefreshToken token = buildToken(user, TOKEN_HASH, UUID.randomUUID());
        token.setRevokedAt(CREATED_AT.plusHours(1));
        token.setRevocationReason(RefreshTokenRevocationReason.LOGOUT);

        RefreshToken savedToken = refreshTokenRepository.saveAndFlush(token);

        assertAll(
                () -> assertEquals(CREATED_AT.plusHours(1), savedToken.getRevokedAt()),
                () -> assertEquals(RefreshTokenRevocationReason.LOGOUT, savedToken.getRevocationReason())
        );
    }

    private RefreshToken buildToken(User user, String tokenHash, UUID familyId) {
        return RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .familyId(familyId)
                .createdAt(CREATED_AT)
                .expiresAt(CREATED_AT.plusDays(30))
                .build();
    }

    private User saveUser() {
        User user = User.builder()
                .username("refresh_token_user")
                .firstName("Test")
                .lastName("User")
                .password("password")
                .email("refresh-token-user@driftify.com")
                .phoneNumber("+38970000501")
                .build();

        return entityManager.persistAndFlush(user);
    }
}
