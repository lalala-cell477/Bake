package com.project.app.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
@RequiredArgsConstructor
public class ClockConfig {

    private final BakeryProperties bakeryProperties;

    @Bean
    public Clock clock() {
        String tz = bakeryProperties.getTimeZone();
        ZoneId zoneId = (tz == null || tz.isBlank()) ? ZoneId.systemDefault() : ZoneId.of(tz.trim());
        return Clock.system(zoneId);
    }
}
