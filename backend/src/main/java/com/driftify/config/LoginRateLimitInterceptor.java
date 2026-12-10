package com.driftify.config;

import com.driftify.exception.LoginRateLimitExceededException;
import com.driftify.service.auth.LoginRateLimitDecision;
import com.driftify.service.auth.LoginRateLimiter;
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
