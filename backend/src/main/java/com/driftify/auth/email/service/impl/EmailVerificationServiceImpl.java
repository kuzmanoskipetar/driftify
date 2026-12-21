package com.driftify.auth.email.service.impl;

import com.driftify.auth.email.exception.InvalidEmailVerificationTokenException;
import com.driftify.auth.email.model.EmailVerificationToken;
import com.driftify.user.model.User;
import com.driftify.auth.email.repository.EmailVerificationTokenRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.email.service.EmailVerificationService;
import com.driftify.auth.email.service.EmailVerificationTokenIssuanceService;
import com.driftify.auth.email.service.EmailVerificationRequestedEvent;
import com.driftify.auth.email.service.EmailVerificationTokenHasher;
import com.driftify.auth.email.service.IssuedEmailVerificationToken;
import com.driftify.util.IdentityNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final UserRepository userRepository;
    private final EmailVerificationTokenHasher tokenHasher;
    private final EmailVerificationTokenIssuanceService tokenIssuanceService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Override
    @Transactional
    public void verify(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidToken();
        }

        String tokenHash = tokenHasher.hash(rawToken);

        EmailVerificationToken token = emailVerificationTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(this::invalidToken);

        LocalDateTime verifiedAt = LocalDateTime.now(clock);

        if (token.getVerifiedAt() != null
                || token.getInvalidatedAt() != null
                || !token.getExpiresAt().isAfter(verifiedAt)
                || token.getUser().isEmailVerified()) {
            throw invalidToken();
        }

        token.setVerifiedAt(verifiedAt);
        token.getUser().setEmailVerified(true);
    }

    @Override
    @Transactional
    public void resend(String email) {
        String normalizedEmail = IdentityNormalizer.normalizeEmail(email);

        User user = userRepository.findUserByEmailIgnoreCase(normalizedEmail)
                .orElse(null);

        if (user == null || user.isEmailVerified()) {
            return;
        }

        IssuedEmailVerificationToken verificationToken = tokenIssuanceService.issueToken(user.getId());

        eventPublisher.publishEvent(new EmailVerificationRequestedEvent(
                user.getEmail(),
                user.getFirstName(),
                verificationToken.value(),
                verificationToken.expiresAt()
        ));
    }

    private InvalidEmailVerificationTokenException invalidToken() {
        return new InvalidEmailVerificationTokenException("Invalid or expired email verification token");
    }
}
