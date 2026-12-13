package com.driftify.service.imple;

import com.driftify.exception.InvalidRefreshTokenException;
import com.driftify.model.Role;
import com.driftify.model.User;
import com.driftify.model.enumeration.RoleName;
import com.driftify.service.JwtService;
import com.driftify.service.auth.AuthenticatedSession;
import com.driftify.service.auth.IssuedRefreshToken;
import com.driftify.service.auth.RefreshTokenHasher;
import com.driftify.service.auth.RefreshTokenRotationOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceImplTest {

    private static final String RAW_REFRESH_TOKEN = "raw-refresh-token";
    private static final String TOKEN_HASH = "a".repeat(64);
    private static final String ACCESS_TOKEN = "refreshed.jwt.token";

    @Mock
    private RefreshTokenHasher refreshTokenHasher;

    @Mock
    private RefreshTokenRotationPersistenceService rotationPersistenceService;

    @Mock
    private RefreshTokenRevocationPersistenceService revocationPersistenceService;

    @Mock
    private JwtService jwtService;

    private RefreshTokenServiceImpl refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenServiceImpl(
                refreshTokenHasher,
                rotationPersistenceService,
                revocationPersistenceService,
                jwtService
        );
    }

    @Test
    void shouldRotateRefreshTokenAndIssueNewAccessToken() {
        User user = User.builder()
                .id(1L)
                .username("drift_user")
                .firstName("John")
                .lastName("Doe")
                .roles(List.of(Role.builder().name(RoleName.ROLE_USER).build()))
                .build();

        IssuedRefreshToken replacementRefreshToken = new IssuedRefreshToken(
                "replacement-refresh-token",
                LocalDateTime.of(2027, 1, 1, 12, 0)
        );

        when(refreshTokenHasher.hash(RAW_REFRESH_TOKEN))
                .thenReturn(TOKEN_HASH);

        when(rotationPersistenceService.rotate(TOKEN_HASH))
                .thenReturn(RefreshTokenRotationOutcome.rotated(
                        user,
                        replacementRefreshToken
                ));

        when(jwtService.generateToken(anyMap(), org.mockito.ArgumentMatchers.same(user)))
                .thenReturn(ACCESS_TOKEN);

        AuthenticatedSession authenticatedSession = refreshTokenService.refresh(RAW_REFRESH_TOKEN);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> claimsCaptor = ArgumentCaptor.forClass(Map.class);

        verify(jwtService).generateToken(
                claimsCaptor.capture(),
                org.mockito.ArgumentMatchers.same(user)
        );

        assertAll(
                () -> assertEquals(ACCESS_TOKEN, authenticatedSession.response().getToken()),
                () -> assertSame(replacementRefreshToken, authenticatedSession.refreshToken()),
                () -> assertEquals("John Doe", claimsCaptor.getValue().get("fullName"))
        );
    }

    @Test
    void shouldRejectMissingRefreshTokenBeforeHashing() {
        InvalidRefreshTokenException exception = assertThrows(
                InvalidRefreshTokenException.class,
                () -> refreshTokenService.refresh(" ")
        );

        assertEquals("Refresh token is required", exception.getMessage());

        verifyNoInteractions(
                refreshTokenHasher,
                rotationPersistenceService,
                jwtService
        );
    }

    @Test
    void shouldRejectInvalidRotationOutcomeWithoutIssuingAccessToken() {
        when(refreshTokenHasher.hash(RAW_REFRESH_TOKEN))
                .thenReturn(TOKEN_HASH);

        when(rotationPersistenceService.rotate(TOKEN_HASH))
                .thenReturn(RefreshTokenRotationOutcome.invalid());

        InvalidRefreshTokenException exception = assertThrows(
                InvalidRefreshTokenException.class,
                () -> refreshTokenService.refresh(RAW_REFRESH_TOKEN)
        );

        assertEquals("Refresh token is invalid or expired", exception.getMessage());

        verify(jwtService, never()).generateToken(
                anyMap(),
                org.mockito.ArgumentMatchers.any(User.class)
        );
    }

    @Test
    void shouldRejectDetectedRefreshTokenReuseWithoutIssuingAccessToken() {
        User user = User.builder()
                .id(1L)
                .build();

        UUID familyId = UUID.randomUUID();

        when(refreshTokenHasher.hash(RAW_REFRESH_TOKEN))
                .thenReturn(TOKEN_HASH);

        when(rotationPersistenceService.rotate(TOKEN_HASH))
                .thenReturn(RefreshTokenRotationOutcome.reuseDetected(
                        user,
                        familyId,
                        1
                ));

        InvalidRefreshTokenException exception = assertThrows(
                InvalidRefreshTokenException.class,
                () -> refreshTokenService.refresh(RAW_REFRESH_TOKEN)
        );

        assertEquals("Refresh token reuse detected", exception.getMessage());

        verify(jwtService, never()).generateToken(
                anyMap(),
                org.mockito.ArgumentMatchers.any(User.class)
        );
    }

    @Test
    void shouldRejectRefreshForUnverifiedAccountWithoutIssuingAccessToken() {
        when(refreshTokenHasher.hash(RAW_REFRESH_TOKEN))
                .thenReturn(TOKEN_HASH);

        when(rotationPersistenceService.rotate(TOKEN_HASH))
                .thenReturn(RefreshTokenRotationOutcome.accountDisabled());

        DisabledException exception = assertThrows(
                DisabledException.class,
                () -> refreshTokenService.refresh(RAW_REFRESH_TOKEN)
        );

        assertEquals("Email verification is required", exception.getMessage());

        verify(jwtService, never()).generateToken(
                anyMap(),
                org.mockito.ArgumentMatchers.any(User.class)
        );
    }

    @Test
    void shouldRevokeRefreshTokenFamilyOnLogout() {
        when(refreshTokenHasher.hash(RAW_REFRESH_TOKEN))
                .thenReturn(TOKEN_HASH);

        refreshTokenService.logout(RAW_REFRESH_TOKEN);

        verify(refreshTokenHasher).hash(RAW_REFRESH_TOKEN);
        verify(revocationPersistenceService).revokeForLogout(TOKEN_HASH);

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldTreatLogoutWithoutRefreshTokenAsSuccessfulNoOp() {
        refreshTokenService.logout(null);

        verifyNoInteractions(
                refreshTokenHasher,
                rotationPersistenceService,
                revocationPersistenceService,
                jwtService
        );
    }
}
