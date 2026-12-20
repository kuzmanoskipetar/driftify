package com.driftify.auth.service;

import com.driftify.auth.dto.AuthenticationResponse;
import com.driftify.service.auth.IssuedRefreshToken;

public record AuthenticatedSession(
        AuthenticationResponse response,
        IssuedRefreshToken refreshToken
) {}
