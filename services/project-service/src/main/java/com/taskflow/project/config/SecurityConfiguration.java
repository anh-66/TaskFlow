package com.taskflow.project.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.core.annotation.Order;

/**
 * Cấu hình bảo mật cho Project Service (MVP).
 *
 * Quyết định thiết kế MVP:
 *  - taskflow.security.enabled=false trong application.properties do chưa có file
 *    JWT public key path (JWT_PUBLIC_KEY_PATH) được cấu hình trong môi trường dev.
 *  - Auto-config JWT Resource Server từ taskflow-common do đó không nạp, tránh
 *    lỗi khởi động khi thiếu public key. Sẽ bật lại khi tích hợp Auth Service đầy đủ.
 *  - Tất cả endpoint API (trừ actuator, swagger) đang mở cho MVP. Phân quyền chi
 *    tiết sẽ được bổ sung trong task sau khi có JWT verification.
 */
@Configuration
public class SecurityConfiguration {

    @Bean
    @Order(1)
    SecurityFilterChain internalApiSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/internal/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .build();
    }
}