package com.driftify.auth.login.ratelimit;

import com.driftify.auth.login.ratelimit.LoginRateLimitProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class LoginRateLimiter {

    private final LoginRateLimitProperties properties;
    private final Clock clock;
    private final Cache<String, LoginRequestWindow> requestWindows;

    public LoginRateLimiter(LoginRateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.requestWindows = Caffeine.newBuilder()
                .maximumSize(properties.maxTrackedAddresses())
                .expireAfterAccess(properties.window().multipliedBy(2))
                .build();
    }

    public LoginRateLimitDecision checkRequest(String clientAddress) {
        String addressKey = normalizeAddress(clientAddress);
        AtomicReference<LoginRateLimitDecision> decision = new AtomicReference<>();

        requestWindows.asMap().compute(addressKey, (address, currentWindow) -> {
            Instant now = Instant.now(clock);

            if (currentWindow == null || !now.isBefore(currentWindow.resetsAt())) {
                decision.set(LoginRateLimitDecision.permitted());

                return new LoginRequestWindow(1, now.plus(properties.window()));
            }

            if (currentWindow.requestCount() >= properties.maxRequests()) {
                decision.set(LoginRateLimitDecision.rejected(calculateRetryAfterSeconds(now, currentWindow.resetsAt())));

                return currentWindow;
            }

            decision.set(LoginRateLimitDecision.permitted());

            return new LoginRequestWindow(
                    currentWindow.requestCount() + 1,
                    currentWindow.resetsAt()
            );
        });

        return decision.get();
    }

    private String normalizeAddress(String clientAddress) {
        if (clientAddress == null || clientAddress.isBlank()) {
            return "unknown";
        }

        return clientAddress;
    }

    private long calculateRetryAfterSeconds(Instant now, Instant resetsAt) {
        long remainingMillis = Duration.between(now, resetsAt).toMillis();

        return Math.max(1, (remainingMillis + 999) / 1000);
    }

    private record LoginRequestWindow(
            int requestCount,
            Instant resetsAt
    ) {
    }
}
