package com.driftify.service;

import com.driftify.service.auth.IssuedEmailVerificationToken;

public interface EmailVerificationTokenIssuanceService {

    IssuedEmailVerificationToken issueToken(Long userId);
}
