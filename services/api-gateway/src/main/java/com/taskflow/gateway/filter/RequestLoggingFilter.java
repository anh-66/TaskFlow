package com.taskflow.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;

/**
 * Log request info: method, path, status, thời gian xử lý.
 * KHÔG log header Authorization hay body.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class RequestLoggingFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        Instant start = Instant.now();

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            Instant end = Instant.now();
            long durationMillis = Duration.between(start, end).toMillis();

            String method = exchange.getRequest().getMethod() == null
                    ? "UNKNOWN"
                    : exchange.getRequest().getMethod().name();
            String path = exchange.getRequest().getURI().getPath();
            int statusCode = exchange.getResponse().getStatusCode() == null
                    ? HttpStatus.OK.value()
                    : exchange.getResponse().getStatusCode().value();
            HttpStatus status = HttpStatus.resolve(statusCode);

            // Chỉ log method, path, status, thời gian - KHÔG log header hay body
            log.info("{} {} {} {}ms", method, path, status, durationMillis);
        }));
    }
}
