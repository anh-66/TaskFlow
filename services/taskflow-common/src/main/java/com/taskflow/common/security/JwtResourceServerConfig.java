package com.taskflow.common.security;

import com.taskflow.common.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@AutoConfiguration
@ConditionalOnProperty(prefix = "taskflow.security", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(TaskflowSecurityProperties.class)
public class JwtResourceServerConfig {

    @Bean
    RSAPublicKey taskflowJwtPublicKey(@Value("${JWT_PUBLIC_KEY_PATH}") String publicKeyPath) {
        try {
            String encodedKey = Files.readString(Path.of(publicKeyPath), StandardCharsets.UTF_8)
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] keyBytes = Base64.getDecoder().decode(encodedKey);
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(keyBytes));
        } catch (IOException | java.security.GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("Unable to load RSA public key from JWT_PUBLIC_KEY_PATH", exception);
        }
    }

    @Bean
    JwtDecoder taskflowJwtDecoder(RSAPublicKey taskflowJwtPublicKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(taskflowJwtPublicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefault());
        return decoder;
    }

    @Bean
    SecurityFilterChain taskflowResourceServerFilterChain(
            HttpSecurity http,
            ObjectMapper objectMapper,
            TaskflowSecurityProperties properties) throws Exception {
        AuthenticationEntryPoint entryPoint = (request, response, exception) -> writeError(
                objectMapper, request, response, HttpServletResponse.SC_UNAUTHORIZED,
                "Unauthorized", "A valid access token is required");
        AccessDeniedHandler deniedHandler = (request, response, exception) -> writeError(
                objectMapper, request, response, HttpServletResponse.SC_FORBIDDEN,
                "Forbidden", "You do not have permission to access this resource");

        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers(
                            "/actuator/health", "/actuator/health/**",
                            "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                            "/swagger-ui/index.html").permitAll();
                    authorize.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    if (!properties.getPublicPaths().isEmpty()) {
                        authorize.requestMatchers(properties.getPublicPaths().toArray(String[]::new)).permitAll();
                    }
                    authorize.anyRequest().authenticated();
                })
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler));

        return http.build();
    }

    private void writeError(
            ObjectMapper objectMapper,
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String error,
            String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
                new ErrorResponse(status, error, message, request.getRequestURI()));
    }
}
