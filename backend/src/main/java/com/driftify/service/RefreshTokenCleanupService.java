package com.driftify.service;

public interface RefreshTokenCleanupService {
    int deleteExpiredTokensPastRetention();
}
