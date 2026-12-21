package com.driftify.auth.refreshtoken.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
        RefreshTokenProperties.class,
        RefreshTokenCookieProperties.class,
        RefreshTokenCleanupProperties.class
})
public class RefreshTokenConfig {
}
