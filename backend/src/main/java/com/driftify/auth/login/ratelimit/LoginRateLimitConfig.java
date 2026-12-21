package com.driftify.auth.login.ratelimit;

import com.driftify.auth.login.ratelimit.LoginRateLimiter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(LoginRateLimitProperties.class)
public class LoginRateLimitConfig {

    @Bean
    public LoginRateLimitInterceptor loginRateLimitInterceptor(LoginRateLimiter loginRateLimiter) {
        return new LoginRateLimitInterceptor(loginRateLimiter);
    }
}
