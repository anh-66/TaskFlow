package com.taskflow.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import reactor.core.publisher.Mono;

/**
 * Cấu hình bảo mật cho API Gateway (WebFlux).
 * - Xác thực JWT qua OAuth2 Resource Server (verify bằng public key RS256 từ Auth Service).
 * - /actuator/** được phép truy cập không cần token (để healthcheck).
 * - /internal/** bị từ chối hoàn toàn (không expose qua Gateway).
 * - Các route khác yêu cầu authenticated.
 *
 * Lưu ý: Claim JWT chỉ có sub (userId) và email. Không có role, do role gắn theo Organization/Project.
 */
@Configuration
@EnableWebFluxSecurity
@Profile("!test")
public class GatewaySecurityConfig {

    @Value("${jwt.public-key:}")
    private String publicKeyPem;

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http
            // CSRF không cần thiết cho stateless API gateway
            .csrf(csrf -> csrf.disable())
            // CORS sẽ được xử lý ở Gateway hoặc frontend
            .cors(cors -> cors.disable())
            .authorizeExchange(exchanges -> exchanges
                // Actuator cho phép tất cả (healthcheck)
                .pathMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                .pathMatchers("/actuator/**").permitAll()
                // Internal endpoints không được expose qua Gateway
                .pathMatchers("/internal/**").denyAll()
                // Bất kỳ request nào khác phải đã xác thực
                .anyExchange().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> {})
                // JwtDecoder bean (jwtDecoder) được Spring Boot auto-detect.
                // Dùng JwtAuthenticationConverter mặc định của Spring Boot.
            );
        return http.build();
    }

    /**
     * Tạo JwtDecoder từ public key PEM (biến môi trường JWT_PUBLIC_KEY).
     * Nếu không có public key, decoder sẽ ném lỗi khi cố verifying token.
     */
    @Bean
    public ReactiveJwtDecoder jwtDecoder() {
        if (publicKeyPem == null || publicKeyPem.isBlank()) {
            // Trả về decoder luôn ném lỗi để không bao giờ accept token nếu không cấu hình key
            return jwt -> Mono.error(new IllegalStateException("JWT public key không được cấu hình"));
        }

        try {
            // Loại bỏ header/footer PEM và decode Base64
            String pem = publicKeyPem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");

            byte[] encoded = Base64.getDecoder().decode(pem);
            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(encoded);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            RSAPublicKey publicKey = (RSAPublicKey) kf.generatePublic(keySpec);

            return NimbusReactiveJwtDecoder.withPublicKey(publicKey).build();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tạo JwtDecoder từ public key PEM", e);
        }
    }
}