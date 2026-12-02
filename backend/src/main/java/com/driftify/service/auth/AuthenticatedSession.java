package com.driftify.service.auth;

import com.driftify.model.dto.AuthenticationResponse;

public record AuthenticatedSession(
        AuthenticationResponse response,
        IssuedRefreshToken refreshToken
) {}
