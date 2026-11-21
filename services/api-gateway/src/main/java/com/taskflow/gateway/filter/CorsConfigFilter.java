package com.taskflow.gateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.Arrays;

/**
 * CORS filter cho API Gateway.
 * - Allowed origin đọc từ biến môi trường CORS_ORIGIN (mặc định http://localhost:5173)
 * - Allowed methods: GET POST PUT PATCH DELETE OPTIONS
 * - Allowed headers: Authorization, Content-Type
 * - Expose headers: Authorization
 * - Cho phép credentials (theo đúng origin, không dùng wildcard)
 * - Timeout response cho route (thiết lập quaexchange)
 */
@Component
public class CorsConfigFilter implements WebFilter, Ordered {

    @Value("${cors.origin:http://localhost:5173}")
    private String allowedOrigin;

    @Value("${cors.timeout-seconds:10}")
    private int timeoutSeconds;

    @Override
    public int getOrder() {
        // Chạy sớm nhất để headers được set trước routing
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        exchange.getResponse().getHeaders().add("Access-Control-Allow-Origin", allowedOrigin);
        exchange.getResponse().getHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        exchange.getResponse().getHeaders().add("Access-Control-Allow-Headers", "Authorization, Content-Type");
        exchange.getResponse().getHeaders().add("Access-Control-Expose-Headers", "Authorization");
        exchange.getResponse().getHeaders().add("Access-Control-Allow-Credentials", "true");

        // Handle OPTIONS preflight request
        if (exchange.getRequest().getMethod().name().equals(HttpMethod.OPTIONS.name())) {
            exchange.getResponse().setStatusCode(org.springframework.http.HttpStatus.OK);
            return exchange.getResponse().setComplete();
        }

        return chain.filter(exchange);
    }
}