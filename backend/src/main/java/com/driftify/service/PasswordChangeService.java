package com.driftify.service;

import com.driftify.model.dto.PasswordChangeRequest;

public interface PasswordChangeService {

    void changePassword(Long userId, PasswordChangeRequest request);
}
