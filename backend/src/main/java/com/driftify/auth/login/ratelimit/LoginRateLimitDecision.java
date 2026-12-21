package com.driftify.auth.login.ratelimit;

public record LoginRateLimitDecision(
        boolean allowed,
        long retryAfterSeconds
) {

    public static LoginRateLimitDecision permitted() {
        return new LoginRateLimitDecision(true, 0);
    }

    public static LoginRateLimitDecision rejected(long retryAfterSeconds) {
        return new LoginRateLimitDecision(false, retryAfterSeconds);
    }
}
