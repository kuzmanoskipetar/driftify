package com.driftify.auth.login.ratelimit;

import com.driftify.auth.login.ratelimit.exception.LoginRateLimitExceededException;
import com.driftify.auth.login.ratelimit.LoginRateLimitDecision;
import com.driftify.auth.login.ratelimit.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@RequiredArgsConstructor
public class LoginRateLimitInterceptor implements HandlerInterceptor {

    private final LoginRateLimiter loginRateLimiter;

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler
    ) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }

        LoginRateLimitDecision decision = loginRateLimiter.checkRequest(request.getRemoteAddr());

        if (!decision.allowed()) {
            throw new LoginRateLimitExceededException(decision.retryAfterSeconds());
        }

        return true;
    }
}
