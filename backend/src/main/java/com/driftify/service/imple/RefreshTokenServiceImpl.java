package com.driftify.service.imple;

import com.driftify.exception.InvalidRefreshTokenException;
import com.driftify.model.User;
import com.driftify.model.dto.AuthenticationResponse;
import com.driftify.service.JwtService;
import com.driftify.service.RefreshTokenService;
import com.driftify.service.auth.AuthenticatedSession;
import com.driftify.service.auth.RefreshTokenHasher;
import com.driftify.service.auth.RefreshTokenRotationOutcome;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;

import java.util.HashMap;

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
        HashMap<String, Object> claims = new HashMap<>();
        claims.put("fullName", user.getFirstName() + " " + user.getLastName());

        String accessToken = jwtService.generateToken(claims, user);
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
