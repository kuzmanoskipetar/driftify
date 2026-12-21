package com.driftify.auth.tokenmaintenance.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(OneTimeTokenCleanupProperties.class)
public class OneTimeTokenCleanupConfig {
}
