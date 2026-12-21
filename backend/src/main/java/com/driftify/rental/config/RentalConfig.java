package com.driftify.rental.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RentalNoShowProperties.class)
public class RentalConfig {
}
