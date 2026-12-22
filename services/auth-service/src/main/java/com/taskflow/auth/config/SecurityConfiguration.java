package com.taskflow.auth.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.auth.dto.ErrorResponse;
import com.taskflow.auth.security.InternalApiTokenFilter;
import com.taskflow.auth.security.GoogleOAuthFailureHandler;
import com.taskflow.auth.security.GoogleOAuthSuccessHandler;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.core.annotation.Order;
import java.time.Clock;

import java.io.IOException;

@Configuration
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
            @org.springframework.beans.factory.annotation.Value("${taskflow.internal-api-token:}") String internalApiToken)
            throws Exception {
        InternalApiTokenFilter tokenFilter = new InternalApiTokenFilter(internalApiToken, objectMapper);
        return http
                .securityMatcher("/internal/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .addFilterBefore(tokenFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain authSecurityFilterChain(
            HttpSecurity http,
            ObjectMapper objectMapper,
            GoogleOAuthSuccessHandler googleOAuthSuccessHandler,
            GoogleOAuthFailureHandler googleOAuthFailureHandler) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/register",
                                "/api/v1/auth/register/otp",
                                "/api/v1/auth/forgot-password/otp",
                                "/api/v1/auth/forgot-password/reset",
                                "/api/v1/auth/login",
                                "/api/v1/auth/google/exchange",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/google").permitAll()
                        .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/.well-known/jwks.json").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .oauth2Login(oauth2 -> oauth2
                        .successHandler(googleOAuthSuccessHandler)
                        .failureHandler(googleOAuthFailureHandler))
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(
                        (request, response, exception) -> writeUnauthorized(objectMapper, response, request.getRequestURI())));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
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
