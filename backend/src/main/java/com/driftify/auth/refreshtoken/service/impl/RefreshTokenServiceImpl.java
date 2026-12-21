package com.driftify.auth.refreshtoken.service.impl;

import com.driftify.auth.refreshtoken.exception.InvalidRefreshTokenException;
import com.driftify.user.model.User;
import com.driftify.auth.dto.AuthenticationResponse;
import com.driftify.auth.service.JwtService;
import com.driftify.auth.refreshtoken.service.RefreshTokenService;
import com.driftify.auth.service.AuthenticatedSession;
import com.driftify.auth.refreshtoken.service.RefreshTokenHasher;
import com.driftify.auth.refreshtoken.service.RefreshTokenRotationOutcome;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenHasher refreshTokenHasher;
    private final RefreshTokenRotationPersistenceService rotationPersistenceService;
    private final RefreshTokenRevocationPersistenceService revocationPersistenceService;
    private final JwtService jwtService;

    @Override
    public AuthenticatedSession refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidRefreshTokenException("Refresh token is required");
        }

        String tokenHash = refreshTokenHasher.hash(rawRefreshToken);
        RefreshTokenRotationOutcome outcome = rotationPersistenceService.rotate(tokenHash);

        if (outcome.status() == RefreshTokenRotationOutcome.Status.REUSE_DETECTED) {
            log.warn(
                    "Refresh token reuse detected for userId={}, familyId={}; revoked {} active family token(s)",
                    outcome.user().getId(),
                    outcome.familyId(),
                    outcome.revokedTokenCount()
            );

            throw new InvalidRefreshTokenException("Refresh token reuse detected");
        }

        if (outcome.status() == RefreshTokenRotationOutcome.Status.ACCOUNT_DISABLED) {
            throw new DisabledException("Email verification is required");
        }

        if (outcome.status() != RefreshTokenRotationOutcome.Status.ROTATED) {
            throw new InvalidRefreshTokenException("Refresh token is invalid or expired");
        }

        User user = outcome.user();
        String accessToken = jwtService.generateToken(user);
        AuthenticationResponse response = AuthenticationResponse.builder()
                .token(accessToken)
                .build();

        return new AuthenticatedSession(response, outcome.refreshToken());
    }

    @Override
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }

        String tokenHash = refreshTokenHasher.hash(rawRefreshToken);
        revocationPersistenceService.revokeForLogout(tokenHash);
    }
}
