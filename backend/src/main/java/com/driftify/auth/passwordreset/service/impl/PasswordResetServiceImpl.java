package com.driftify.auth.passwordreset.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.auth.passwordreset.exception.InvalidPasswordResetTokenException;
import com.driftify.auth.exception.NewPasswordDoesNotMatchException;
import com.driftify.auth.passwordreset.model.PasswordResetToken;
import com.driftify.user.model.User;
import com.driftify.auth.passwordreset.dto.PasswordResetConfirmRequest;
import com.driftify.auth.refreshtoken.model.enumeration.RefreshTokenRevocationReason;
import com.driftify.auth.passwordreset.repository.PasswordResetTokenRepository;
import com.driftify.auth.refreshtoken.repository.RefreshTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.passwordreset.service.PasswordResetService;
import com.driftify.auth.passwordreset.service.PasswordResetTokenIssuanceService;
import com.driftify.auth.passwordreset.service.IssuedPasswordResetToken;
import com.driftify.auth.passwordreset.service.PasswordResetRequestedEvent;
import com.driftify.auth.passwordreset.service.PasswordResetTokenHasher;
import com.driftify.util.IdentityNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PasswordResetServiceImpl implements PasswordResetService {

    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final PasswordResetTokenHasher tokenHasher;
    private final PasswordResetTokenIssuanceService tokenIssuanceService;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Override
    @Transactional
    public void requestReset(String email) {
        String normalizedEmail = IdentityNormalizer.normalizeEmail(email);

        User user = userRepository.findUserByEmailIgnoreCase(normalizedEmail)
                .orElse(null);

        if (user == null || !user.isEmailVerified()) {
            return;
        }

        IssuedPasswordResetToken resetToken = tokenIssuanceService.issueToken(user.getId());

        eventPublisher.publishEvent(new PasswordResetRequestedEvent(
                user.getEmail(),
                user.getFirstName(),
                resetToken.value(),
                resetToken.expiresAt()
        ));
    }

    @Override
    @Transactional
    public void resetPassword(PasswordResetConfirmRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmNewPassword())) {
            throw new NewPasswordDoesNotMatchException("The new password and confirmation do not match");
        }

        String tokenHash = tokenHasher.hash(request.getToken());

        Long userId = passwordResetTokenRepository.findUserIdByTokenHash(tokenHash)
                .orElseThrow(this::invalidToken);

        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(this::invalidToken);

        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(this::invalidToken);

        LocalDateTime resetAt = LocalDateTime.now(clock);

        if (resetToken.getUsedAt() != null
                || resetToken.getInvalidatedAt() != null
                || !resetToken.getExpiresAt().isAfter(resetAt)) {
            throw invalidToken();
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new InvalidOperationException("The new password must be different from the current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        resetToken.setUsedAt(resetAt);

        passwordResetTokenRepository.invalidateOutstandingUserTokens(userId, resetAt);
        refreshTokenRepository.lockActiveUserTokens(userId);
        refreshTokenRepository.revokeActiveUserTokens(
                userId,
                resetAt,
                RefreshTokenRevocationReason.PASSWORD_CHANGED
        );
    }

    private InvalidPasswordResetTokenException invalidToken() {
        return new InvalidPasswordResetTokenException("Invalid or expired password reset token");
    }
}
