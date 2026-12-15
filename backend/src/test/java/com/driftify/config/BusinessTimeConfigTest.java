package com.driftify.config;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BusinessTimeConfigTest {

    @Test
    void shouldCreateClockUsingConfiguredBusinessTimezone() {
        ZoneId businessZone = ZoneId.of("Europe/Skopje");
        BusinessTimeProperties properties = new BusinessTimeProperties(businessZone);
        BusinessTimeConfig configuration = new BusinessTimeConfig();

        Clock clock = configuration.clock(properties);

        assertEquals(businessZone, clock.getZone());
    }
}
