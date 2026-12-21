package com.driftify.auth.refreshtoken.service;

import com.driftify.auth.service.AuthenticatedSession;

public interface RefreshTokenService {
    AuthenticatedSession refresh(String rawRefreshToken);

    void logout(String rawRefreshToken);
}
