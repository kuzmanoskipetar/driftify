package com.driftify.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(BusinessTimeProperties.class)
public class BusinessTimeConfig {

    @Bean
    public Clock clock(BusinessTimeProperties properties) {
        return Clock.system(properties.zone());
    }
}
