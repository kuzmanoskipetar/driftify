package com.driftify.auth.passwordreset.service.impl;

import com.driftify.auth.passwordreset.config.PasswordResetProperties;
import com.driftify.user.exception.UserNotFoundException;
import com.driftify.auth.passwordreset.model.PasswordResetToken;
import com.driftify.user.model.User;
import com.driftify.auth.passwordreset.repository.PasswordResetTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.passwordreset.service.PasswordResetTokenIssuanceService;
import com.driftify.auth.passwordreset.service.IssuedPasswordResetToken;
import com.driftify.auth.passwordreset.service.PasswordResetTokenGenerator;
import com.driftify.auth.passwordreset.service.PasswordResetTokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PasswordResetTokenIssuanceServiceImpl implements PasswordResetTokenIssuanceService {

    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final UserRepository userRepository;
    private final PasswordResetTokenGenerator tokenGenerator;
    private final PasswordResetTokenHasher tokenHasher;
    private final PasswordResetProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public IssuedPasswordResetToken issueToken(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        LocalDateTime createdAt = LocalDateTime.now(clock);
        passwordResetTokenRepository.invalidateOutstandingUserTokens(userId, createdAt);

        String rawToken = tokenGenerator.generate();
        String tokenHash = tokenHasher.hash(rawToken);
        LocalDateTime expiresAt = createdAt.plus(properties.expiration());

        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .createdAt(createdAt)
                .expiresAt(expiresAt)
                .build();

        passwordResetTokenRepository.save(resetToken);

        return new IssuedPasswordResetToken(rawToken, expiresAt);
    }
}
