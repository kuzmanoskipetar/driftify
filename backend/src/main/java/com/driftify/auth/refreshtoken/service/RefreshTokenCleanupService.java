package com.driftify.auth.refreshtoken.service;

public interface RefreshTokenCleanupService {
    int deleteExpiredTokensPastRetention();
}
