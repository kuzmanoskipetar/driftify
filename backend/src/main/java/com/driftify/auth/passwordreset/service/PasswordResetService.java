package com.driftify.auth.passwordreset.service;

import com.driftify.auth.passwordreset.dto.PasswordResetConfirmRequest;

public interface PasswordResetService {

    void requestReset(String email);

    void resetPassword(PasswordResetConfirmRequest request);
}
