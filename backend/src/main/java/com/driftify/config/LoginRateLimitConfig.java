package com.driftify.config;

import com.driftify.service.auth.LoginRateLimiter;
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
