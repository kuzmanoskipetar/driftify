package com.driftify.service;

import com.driftify.model.dto.AuthenticationRequest;
import com.driftify.model.dto.AuthenticationResponse;
import com.driftify.model.dto.RegistrationRequest;
import jakarta.validation.Valid;

public interface AuthService {
    Long register(RegistrationRequest request);

    AuthenticationResponse authenticate(@Valid AuthenticationRequest request);
}
