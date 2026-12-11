package com.driftify.service.imple;

import com.driftify.exception.InvalidEmailVerificationTokenException;
import com.driftify.model.EmailVerificationToken;
import com.driftify.repository.EmailVerificationTokenRepository;
import com.driftify.service.EmailVerificationService;
import com.driftify.service.auth.EmailVerificationTokenHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final EmailVerificationTokenHasher tokenHasher;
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

    private InvalidEmailVerificationTokenException invalidToken() {
        return new InvalidEmailVerificationTokenException("Invalid or expired email verification token");
    }
}
