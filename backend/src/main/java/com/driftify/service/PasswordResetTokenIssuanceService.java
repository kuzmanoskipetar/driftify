package com.driftify.service;

import com.driftify.service.auth.IssuedPasswordResetToken;

public interface PasswordResetTokenIssuanceService {

    IssuedPasswordResetToken issueToken(Long userId);
}
