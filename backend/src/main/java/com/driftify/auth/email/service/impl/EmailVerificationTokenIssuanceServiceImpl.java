package com.driftify.auth.email.service.impl;

import com.driftify.auth.email.config.EmailVerificationProperties;
import com.driftify.exception.InvalidOperationException;
import com.driftify.user.exception.UserNotFoundException;
import com.driftify.auth.email.model.EmailVerificationToken;
import com.driftify.user.model.User;
import com.driftify.auth.email.repository.EmailVerificationTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.email.service.EmailVerificationTokenIssuanceService;
import com.driftify.auth.email.service.EmailVerificationTokenGenerator;
import com.driftify.auth.email.service.EmailVerificationTokenHasher;
import com.driftify.auth.email.service.IssuedEmailVerificationToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class EmailVerificationTokenIssuanceServiceImpl implements EmailVerificationTokenIssuanceService {

    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final UserRepository userRepository;
    private final EmailVerificationTokenGenerator tokenGenerator;
    private final EmailVerificationTokenHasher tokenHasher;
    private final EmailVerificationProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public IssuedEmailVerificationToken issueToken(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        if (user.isEmailVerified()) {
            throw new InvalidOperationException("Email address is already verified");
        }

        LocalDateTime createdAt = LocalDateTime.now(clock);
        emailVerificationTokenRepository.invalidateOutstandingUserTokens(userId, createdAt);

        String rawToken = tokenGenerator.generate();
        String tokenHash = tokenHasher.hash(rawToken);
        LocalDateTime expiresAt = createdAt.plus(properties.expiration());

        EmailVerificationToken verificationToken = EmailVerificationToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .createdAt(createdAt)
                .expiresAt(expiresAt)
                .build();

        emailVerificationTokenRepository.save(verificationToken);

        return new IssuedEmailVerificationToken(rawToken, expiresAt);
    }
}
