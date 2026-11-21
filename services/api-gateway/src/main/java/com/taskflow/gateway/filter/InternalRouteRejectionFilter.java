package com.taskflow.gateway.filter;

import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;

/**
 * WebFilter chặn mọi request tới /internal/** từ bên ngoài Gateway.
 * Chạy ở cấp WebFlux (trước Spring Cloud Gateway routing), trả về 403 FORBIDDEN rõ ràng.
 * Endpoint nội bộ chỉ được gọi trực tiếp bởi các service backend, không qua Gateway.
 */
@Component
public class InternalRouteRejectionFilter implements WebFilter, Ordered {

    @Override
    public int getOrder() {
        // Chạy sớm nhất (trước Gateway routing) để chặn /internal/**
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (path != null && path.startsWith("/internal/")) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange);
    }
}