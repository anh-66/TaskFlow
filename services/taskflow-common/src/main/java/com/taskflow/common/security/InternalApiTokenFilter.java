package com.taskflow.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.common.dto.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Bo filter xac thuc token noi bo (X-Internal-Token) cho cac endpoint /internal/**.
 * Duoc chia se giua tat ca cac service qua taskflow-common.
 */
public class InternalApiTokenFilter extends OncePerRequestFilter {

    private static final String TOKEN_HEADER = "X-Internal-Token";

    private final byte[] expectedToken;
    private final ObjectMapper objectMapper;

    public InternalApiTokenFilter(String expectedToken, ObjectMapper objectMapper) {
        if (expectedToken == null || expectedToken.isBlank()) {
            throw new IllegalStateException("INTERNAL_API_TOKEN must be configured");
        }
        this.expectedToken = expectedToken.getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String suppliedToken = request.getHeader(TOKEN_HEADER);
        byte[] suppliedBytes = suppliedToken == null
                ? new byte[0]
                : suppliedToken.getBytes(StandardCharsets.UTF_8);
        boolean matches = MessageDigest.isEqual(expectedToken, suppliedBytes);

        if (suppliedToken == null || !matches) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType("application/json");
            objectMapper.writeValue(response.getOutputStream(), new ErrorResponse(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Unauthorized",
                    "A valid X-Internal-Token header is required",
                    request.getRequestURI()));
            return;
        }

        filterChain.doFilter(request, response);
    }
}