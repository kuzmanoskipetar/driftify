package com.driftify.auth.service;

import com.driftify.auth.dto.AuthenticationRequest;
import com.driftify.auth.dto.RegistrationRequest;
import com.driftify.auth.service.AuthenticatedSession;
import jakarta.validation.Valid;

public interface AuthService {
    Long register(RegistrationRequest request);

    AuthenticatedSession authenticate(@Valid AuthenticationRequest request);
}
