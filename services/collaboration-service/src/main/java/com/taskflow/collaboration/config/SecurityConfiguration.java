package com.taskflow.collaboration.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.common.security.InternalApiTokenFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfiguration {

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
