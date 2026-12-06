package com.taskflow.support.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class SupportConfiguration {
    @Bean
    Clock supportClock() {
        return Clock.systemUTC();
    }
}
