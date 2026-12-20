package com.driftify.user.service;

import com.driftify.user.model.User;

public interface UserValidationService {
    User getUserOrThrow(Long userId);

    void verifyUserExists(Long userId);
}