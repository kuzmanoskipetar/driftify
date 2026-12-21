package com.driftify.auth.login.ratelimit.exception;

import lombok.Getter;

@Getter
public class LoginRateLimitExceededException extends RuntimeException {

    private final long retryAfterSeconds;

    public LoginRateLimitExceededException(long retryAfterSeconds) {
        super("Too many login requests");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
