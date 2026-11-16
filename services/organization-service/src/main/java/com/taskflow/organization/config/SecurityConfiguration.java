package com.taskflow.organization.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableScheduling
public class SecurityConfiguration {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }
}
