package com.driftify.service;

import com.driftify.model.dto.AuthenticationRequest;
import com.driftify.model.dto.RegistrationRequest;
import com.driftify.service.auth.AuthenticatedSession;
import jakarta.validation.Valid;

public interface AuthService {
    Long register(RegistrationRequest request);

    AuthenticatedSession authenticate(@Valid AuthenticationRequest request);
}
