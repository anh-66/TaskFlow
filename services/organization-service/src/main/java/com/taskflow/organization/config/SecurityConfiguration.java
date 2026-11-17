package com.taskflow.organization.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.organization.security.InternalApiTokenFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.core.annotation.Order;

import java.time.Clock;

@Configuration
@EnableScheduling
public class SecurityConfiguration {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    @Order(1)
    SecurityFilterChain internalApiSecurityFilterChain(
            HttpSecurity http,
            ObjectMapper objectMapper,
            @Value("${taskflow.internal-api-token:}") String internalApiToken) throws Exception {
        InternalApiTokenFilter tokenFilter = new InternalApiTokenFilter(internalApiToken, objectMapper);

        return http
                .securityMatcher("/internal/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .addFilterBefore(tokenFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
