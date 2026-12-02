package com.driftify.service;

import com.driftify.service.auth.AuthenticatedSession;

public interface RefreshTokenService {
    AuthenticatedSession refresh(String rawRefreshToken);

    void logout(String rawRefreshToken);
}
