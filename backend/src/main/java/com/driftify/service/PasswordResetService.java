package com.driftify.service;

import com.driftify.model.dto.PasswordResetConfirmRequest;

public interface PasswordResetService {

    void requestReset(String email);

    void resetPassword(PasswordResetConfirmRequest request);
}
