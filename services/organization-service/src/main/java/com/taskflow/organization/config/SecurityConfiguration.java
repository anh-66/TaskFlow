package com.taskflow.organization.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.common.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.time.Clock;

@Configuration
public class SecurityConfiguration {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    SecurityFilterChain orgSecurityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        // Internal endpoints: no JWT required (service-to-service behind network boundary)
                        .requestMatchers("/internal/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Accept/reject invitation: authenticated user required
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/organizations/invitations/*/accept",
                                "/api/v1/organizations/invitations/*/reject").authenticated()
                        // All other API endpoints require authentication
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> {})
                        .authenticationEntryPoint(
                                (request, response, exception) ->
                                        writeUnauthorized(objectMapper, response, request.getRequestURI())));
        return http.build();
    }

    private void writeUnauthorized(ObjectMapper objectMapper, HttpServletResponse response, String path)
            throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
                new ErrorResponse(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized",
                        "A valid access token is required", path));
    }
}
