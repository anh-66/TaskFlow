package com.taskflow.common.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = JwtResourceServerConfigTest.SecurityTestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "taskflow.security.enabled=true",
                "taskflow.security.public-paths=/test-public/**",
                "spring.autoconfigure.exclude=" +
                        "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration," +
                        "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration," +
                        "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration"
        })
@AutoConfigureMockMvc
class JwtResourceServerConfigTest {

    private static final KeyPair TEST_KEY_PAIR = generateKeyPair();
    private static final Path PUBLIC_KEY_FILE = writePublicKey(TEST_KEY_PAIR);
    private static final String TEST_EMAIL = "security-test@example.com";

    @Autowired
    private org.springframework.test.web.servlet.MockMvc mockMvc;

    @DynamicPropertySource
    static void publicKeyPath(DynamicPropertyRegistry registry) {
        registry.add("JWT_PUBLIC_KEY_PATH", () -> PUBLIC_KEY_FILE.toString());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void requestWithoutTokenReturnsJson401() throws Exception {
        mockMvc.perform(get("/secured"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value("/secured"));
    }

    @Test
    void validTokenAuthenticatesAndCurrentUserReadsSubject() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = signedToken(userId, TEST_EMAIL, Instant.now().plusSeconds(300));

        mockMvc.perform(get("/secured").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.email").value(TEST_EMAIL));
    }

    @Test
    void expiredTokenReturnsJson401() throws Exception {
        String token = signedToken(UUID.randomUUID(), TEST_EMAIL, Instant.now().minusSeconds(300));

        mockMvc.perform(get("/secured").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/secured"));
    }

    @Test
    void deniedAccessReturnsJson403() throws Exception {
        String token = signedToken(UUID.randomUUID(), TEST_EMAIL, Instant.now().plusSeconds(300));

        mockMvc.perform(get("/forbidden").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/forbidden"));
    }

    @Test
    void serviceConfiguredPublicPathDoesNotRequireToken() throws Exception {
        mockMvc.perform(get("/test-public/ping"))
                .andExpect(status().isOk());
    }

    @Test
    void currentUserReadsUserIdFromSecurityContext() {
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject(userId.toString())
                .claim("email", TEST_EMAIL)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        org.assertj.core.api.Assertions.assertThat(CurrentUser.userId()).isEqualTo(userId);
        org.assertj.core.api.Assertions.assertThat(CurrentUser.email()).isEqualTo(TEST_EMAIL);
    }

    @Test
    void currentUserAcceptsExistingAuthServiceUserIdClaimWhenSubjectIsAbsent() {
        UUID userId = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("userId", userId.toString())
                .claim("email", TEST_EMAIL)
                .build();

        org.assertj.core.api.Assertions.assertThat(CurrentUser.userId(jwt)).isEqualTo(userId);
    }

    private String signedToken(UUID userId, String email, Instant expiresAt) {
        RSAKey signingKey = new RSAKey.Builder((RSAPublicKey) TEST_KEY_PAIR.getPublic())
                .privateKey((RSAPrivateKey) TEST_KEY_PAIR.getPrivate())
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .keyID("taskflow-test")
                .build();
        JwtEncoder encoder = new org.springframework.security.oauth2.jwt.NimbusJwtEncoder(
                new ImmutableJWKSet<>(new JWKSet(signingKey)));
        Instant issuedAt = expiresAt.isBefore(Instant.now())
                ? expiresAt.minusSeconds(60)
                : Instant.now().minusSeconds(10);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(userId.toString())
                .claim("email", email)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        JwsHeader headers = JwsHeader.with(SignatureAlgorithm.RS256).keyId("taskflow-test").build();
        return encoder.encode(JwtEncoderParameters.from(headers, claims)).getTokenValue();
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

    private static Path writePublicKey(KeyPair keyPair) {
        try {
            Path path = Files.createTempFile("taskflow-public-key-test-", ".pem");
            String encoded = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                    .encodeToString(keyPair.getPublic().getEncoded());
            Files.writeString(path, "-----BEGIN PUBLIC KEY-----\n" + encoded +
                    "\n-----END PUBLIC KEY-----\n", StandardCharsets.UTF_8);
            path.toFile().deleteOnExit();
            return path;
        } catch (java.io.IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({ProbeController.class, MethodSecurityTestConfiguration.class})
    static class SecurityTestApplication {
    }

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityTestConfiguration {
    }

    @RestController
    static class ProbeController {

        @GetMapping("/secured")
        Map<String, String> secured() {
            return Map.of(
                    "userId", CurrentUser.userId().toString(),
                    "email", CurrentUser.email());
        }

        @GetMapping("/forbidden")
        @PreAuthorize("hasAuthority('probe:read')")
        String forbidden() {
            return "not reachable";
        }

        @GetMapping("/test-public/ping")
        String publicPing() {
            return "ok";
        }
    }
}
