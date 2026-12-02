package com.driftify.service;

import com.driftify.service.auth.IssuedRefreshToken;

public interface RefreshTokenIssuanceService {

    IssuedRefreshToken issueToken(Long userId);
}
