package com.driftify.auth.service;

import com.driftify.auth.dto.AuthenticationResponse;
import com.driftify.auth.refreshtoken.service.IssuedRefreshToken;

public record AuthenticatedSession(
        AuthenticationResponse response,
        IssuedRefreshToken refreshToken
) {}
