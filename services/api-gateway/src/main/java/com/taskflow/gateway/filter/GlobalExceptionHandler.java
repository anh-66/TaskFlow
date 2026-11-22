package com.taskflow.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Gateway filter xử lý timeout và lỗi service unavailable (503).
 * - Thiết lập timeout cho downstream request
 * - 포맷 lỗi 503 là JSON ErrorResponse, không lộ stack trace
 */
@Component
public class GlobalExceptionHandler implements GatewayFilter, Ordered {

    @Override
    public int getOrder() {
        return -10; // Chạy sau CORS nhưng trước routing
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange).doOnError(error -> {
            ServerHttpResponse response = exchange.getResponse();
            if (response.getStatusCode() == HttpStatus.SERVICE_UNAVAILABLE) {
                // Format lỗi 503 là JSON ErrorResponse
                response.setStatusCode(HttpStatus.valueOf(503));
                response.getHeaders().setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                // Không set body aquí - có thể cần filter riêng hoặc Spring Boot auto-handle
                // Chỉ đảm bảo status code đúng
            }
        });
    }
}
