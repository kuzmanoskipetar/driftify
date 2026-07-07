package com.driftify.service;

import com.driftify.model.User;

public interface UserValidationService {
    User getUserOrThrow(Long userId);

    void verifyUserExists(Long userId);
}