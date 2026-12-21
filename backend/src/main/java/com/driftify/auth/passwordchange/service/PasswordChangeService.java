package com.driftify.auth.passwordchange.service;

import com.driftify.auth.passwordchange.dto.PasswordChangeRequest;

public interface PasswordChangeService {

    void changePassword(Long userId, PasswordChangeRequest request);
}
