package com.driftify.auth.login.ratelimit;

import com.driftify.auth.login.ratelimit.LoginRateLimitProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginRateLimiterTest {

    private static final String CLIENT_ADDRESS = "192.0.2.10";
    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");

    @Mock
    private Clock clock;

    private LoginRateLimiter loginRateLimiter;

    @BeforeEach
    void setUp() {
        LoginRateLimitProperties properties = new LoginRateLimitProperties(
                2,
                Duration.ofMinutes(1),
                100
        );

        loginRateLimiter = new LoginRateLimiter(properties, clock);
    }

    @Test
    void shouldAllowRequestsUpToConfiguredLimitAndRejectNextRequest() {
        when(clock.instant()).thenReturn(NOW);

        LoginRateLimitDecision firstDecision = loginRateLimiter.checkRequest(CLIENT_ADDRESS);
        LoginRateLimitDecision secondDecision = loginRateLimiter.checkRequest(CLIENT_ADDRESS);
        LoginRateLimitDecision rejectedDecision = loginRateLimiter.checkRequest(CLIENT_ADDRESS);

        assertAll(
                () -> assertTrue(firstDecision.allowed()),
                () -> assertTrue(secondDecision.allowed()),
                () -> assertFalse(rejectedDecision.allowed()),
                () -> assertEquals(60, rejectedDecision.retryAfterSeconds())
        );
    }

    @Test
    void shouldAllowClientAgainAfterRateLimitWindowResets() {
        when(clock.instant()).thenReturn(
                NOW,
                NOW,
                NOW.plusSeconds(30),
                NOW.plusSeconds(60)
        );

        loginRateLimiter.checkRequest(CLIENT_ADDRESS);
        loginRateLimiter.checkRequest(CLIENT_ADDRESS);
        LoginRateLimitDecision rejectedDecision = loginRateLimiter.checkRequest(CLIENT_ADDRESS);
        LoginRateLimitDecision resetDecision = loginRateLimiter.checkRequest(CLIENT_ADDRESS);

        assertAll(
                () -> assertFalse(rejectedDecision.allowed()),
                () -> assertEquals(30, rejectedDecision.retryAfterSeconds()),
                () -> assertTrue(resetDecision.allowed()),
                () -> assertEquals(0, resetDecision.retryAfterSeconds())
        );
    }

    @Test
    void shouldTrackClientAddressesIndependently() {
        when(clock.instant()).thenReturn(NOW);

        loginRateLimiter.checkRequest(CLIENT_ADDRESS);
        loginRateLimiter.checkRequest(CLIENT_ADDRESS);

        LoginRateLimitDecision otherClientDecision =
                loginRateLimiter.checkRequest("198.51.100.20");

        assertTrue(otherClientDecision.allowed());
    }
}
