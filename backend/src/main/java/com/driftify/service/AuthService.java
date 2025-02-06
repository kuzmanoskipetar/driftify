package com.driftify.service;

import com.driftify.model.dto.RegistrationRequest;

public interface AuthService {
    void register(RegistrationRequest request);
}
