package com.driftify.auth.refreshtoken.service;

import com.driftify.auth.refreshtoken.service.IssuedRefreshToken;

public interface RefreshTokenIssuanceService {

    IssuedRefreshToken issueToken(Long userId);
}
