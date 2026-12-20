package com.driftify.auth.email.service;

import com.driftify.auth.email.service.IssuedEmailVerificationToken;

public interface EmailVerificationTokenIssuanceService {

    IssuedEmailVerificationToken issueToken(Long userId);
}
