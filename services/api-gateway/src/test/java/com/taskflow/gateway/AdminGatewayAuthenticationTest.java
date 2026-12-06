package com.taskflow.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.configureFor;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.matching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("admin-security-test")
class AdminGatewayAuthenticationTest {
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final KeyPair JWT_KEYS = generateKeyPair();
    private static final Path PUBLIC_KEY_PATH = writePublicKey();
    private static final WireMockServer AUTH_BACKEND = startAuthBackend();

    @Autowired
    private WebTestClient webTestClient;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("jwt.public-key-path", () -> PUBLIC_KEY_PATH.toString());
        registry.add("spring.cloud.gateway.server.webflux.routes[0].uri",
                () -> "http://localhost:" + AUTH_BACKEND.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[0].predicates[0]",
                () -> "Path=/api/v1/admin/users/**, /api/v1/admin/audit-logs/**, /api/v1/admin/stats/users, /api/v1/admin/ping");
    }

    @AfterAll
    static void cleanUp() throws Exception {
        AUTH_BACKEND.stop();
        Files.deleteIfExists(PUBLIC_KEY_PATH);
    }

    @Test
    void forwardsAuthorizedAdminRequestToAuthService() throws Exception {
        String token = adminAccessToken();
        webTestClient.get()
                .uri("/api/v1/admin/ping")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("auth-service-admin");

        AUTH_BACKEND.verify(1, getRequestedFor(urlPathEqualTo("/api/v1/admin/ping"))
                .withHeader("Authorization", matching("Bearer .+")));
    }

    @Test
    void rejectsAdminRequestWithoutAccessToken() {
        webTestClient.get()
                .uri("/api/v1/admin/ping")
                .exchange()
                .expectStatus().isUnauthorized();
        AUTH_BACKEND.verify(0, getRequestedFor(urlPathEqualTo("/api/v1/admin/ping")));
    }

    private String adminAccessToken() throws Exception {
        Instant now = Instant.now();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test-admin-key").build(),
                new JWTClaimsSet.Builder()
                        .subject(ADMIN_ID.toString())
                        .claim("userId", ADMIN_ID.toString())
                        .claim("email", "admin@example.invalid")
                        .issueTime(Date.from(now))
                        .expirationTime(Date.from(now.plusSeconds(300)))
                        .build());
        jwt.sign(new RSASSASigner((RSAPrivateKey) JWT_KEYS.getPrivate()));
        return jwt.serialize();
    }

    private static WireMockServer startAuthBackend() {
        WireMockServer backend = new WireMockServer(0);
        backend.start();
        configureFor("localhost", backend.port());
        backend.stubFor(get(urlPathEqualTo("/api/v1/admin/ping"))
                .withHeader("Authorization", matching("Bearer .+"))
                .willReturn(aResponse().withStatus(200).withBody("auth-service-admin")));
        return backend;
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (java.security.GeneralSecurityException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static Path writePublicKey() {
        try {
            String encoded = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                    .encodeToString(JWT_KEYS.getPublic().getEncoded());
            Path file = Files.createTempFile("taskflow-gateway-test-key-", ".pem");
            Files.writeString(file, "-----BEGIN PUBLIC KEY-----\n" + encoded
                    + "\n-----END PUBLIC KEY-----\n", StandardCharsets.US_ASCII);
            return file;
        } catch (java.io.IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
