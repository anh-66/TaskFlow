package com.taskflow.gateway.filter;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory rate limiting cho {@code POST /api/v1/auth/login} và {@code /api/v1/auth/register}.
 *
 * <p>Giới hạn: tối đa 10 request/phút/IP. Vượt quá => trả 429 kèm header {@code Retry-After}.
 *
 * <p><b>Lấy IP client:</b>
 * <ul>
 *   <li>Ưu tiên {@code X-Forwarded-For} (phần đầu tiên) nếu header có mặt.</li>
 *   <li>Ngược lại dùng {@code remoteAddress} của kết nối.</li>
 * </ul>
 *
 * <p><b>Hạn chế (MVP):</b> Bộ đếm lưu trong bộ nhớ của instance gateway này.
 * Chỉ đúng khi chạy 1 instance gateway. Khi scale đa instance cần chuyển sang Redis
 * (ví dụ Bucket4j + JCache/Redis Proxy) để chia sẻ trạng thái bucket.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100) // chạy sớm, trước SecurityWebFilterChain
public class RateLimitFilter implements WebFilter {

    /** Số request tối đa trong cửa sổ thời gian. */
    private static final int MAX_REQUESTS = 10;

    /** Cửa sổ thời gian = 1 phút. */
    private static final Duration WINDOW = Duration.ofMinutes(1);

    /** Danh sách path cần rate limit (chỉ áp dụng POST). */
    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String REGISTER_PATH = "/api/v1/auth/register";

    /** Bucket per IP (in-memory). */
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();

        // Chỉ áp dụng cho POST login / register
        if (!HttpMethod.POST.equals(request.getMethod())
                || (!LOGIN_PATH.equals(path) && !REGISTER_PATH.equals(path))) {
            return chain.filter(exchange);
        }

        String clientIp = resolveClientIp(request);
        Bucket bucket = buckets.computeIfAbsent(clientIp, k -> createBucket());

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        ServerHttpResponse response = exchange.getResponse();

        if (probe.isConsumed()) {
            response.getHeaders().add("X-RateLimit-Limit", String.valueOf(MAX_REQUESTS));
            response.getHeaders().add("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
            return chain.filter(exchange);
        }

        // Vượt quota: trả 429, không gọi chain
        long retryAfterSeconds = Math.max(1, probe.getNanosToWaitForRefill() / 1_000_000_000L);
        response.getHeaders().add("X-RateLimit-Limit", String.valueOf(MAX_REQUESTS));
        response.getHeaders().add("X-RateLimit-Remaining", "0");
        response.getHeaders().add("Retry-After", String.valueOf(retryAfterSeconds));
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        return response.setComplete();
    }

    /**
     * Giải quyết IP client một cách an toàn.
     * <p>X-Forwarded-For có thể bị giả mạo bởi client trực tiếp, nhưng trong mô hình
     * chạy phía sau proxy đã Known (Gateway ingress / LB) thì phần đầu tiên là IP client gốc.
     * Nếu không có header này, fallback về remoteAddress của kết nối TCP.
     */
    private String resolveClientIp(ServerHttpRequest request) {
        String xff = request.getHeaders().getFirst("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            // Lấy IP đầu tiên (client gốc gần nhất trong chuỗi proxy)
            return xff.split(",")[0].trim();
        }
        if (request.getRemoteAddress() != null) {
            return request.getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }

    private Bucket createBucket() {
        Bandwidth limit = Bandwidth.simple(MAX_REQUESTS, WINDOW);
        return Bucket.builder().addLimit(limit).build();
    }
}
