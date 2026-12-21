package com.driftify.auth.tokenmaintenance.service.impl;

import com.driftify.auth.tokenmaintenance.config.OneTimeTokenCleanupProperties;
import com.driftify.auth.email.repository.EmailVerificationTokenRepository;
import com.driftify.auth.passwordreset.repository.PasswordResetTokenRepository;
import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupService;
import com.driftify.auth.tokenmaintenance.service.OneTimeTokenCleanupResult;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OneTimeTokenCleanupServiceImpl implements OneTimeTokenCleanupService {

    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final OneTimeTokenCleanupProperties cleanupProperties;
    private final Clock clock;

    @Override
    @Transactional
    public OneTimeTokenCleanupResult deleteTokensPastRetention() {
        LocalDateTime cleanupCutoff = LocalDateTime.now(clock)
                .minus(cleanupProperties.retentionPeriod());

        PageRequest batchLimit = PageRequest.of(0, cleanupProperties.batchSize());

        List<Long> emailVerificationTokenIds = emailVerificationTokenRepository
                .findCleanupCandidateIds(cleanupCutoff, batchLimit);

        List<Long> passwordResetTokenIds = passwordResetTokenRepository
                .findCleanupCandidateIds(cleanupCutoff, batchLimit);

        if (!emailVerificationTokenIds.isEmpty()) {
            emailVerificationTokenRepository.deleteAllByIdInBatch(emailVerificationTokenIds);
        }

        if (!passwordResetTokenIds.isEmpty()) {
            passwordResetTokenRepository.deleteAllByIdInBatch(passwordResetTokenIds);
        }

        return new OneTimeTokenCleanupResult(
                emailVerificationTokenIds.size(),
                passwordResetTokenIds.size()
        );
    }
}
