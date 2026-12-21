package com.driftify.auth.passwordreset.service;

import com.driftify.auth.passwordreset.service.IssuedPasswordResetToken;

public interface PasswordResetTokenIssuanceService {

    IssuedPasswordResetToken issueToken(Long userId);
}
