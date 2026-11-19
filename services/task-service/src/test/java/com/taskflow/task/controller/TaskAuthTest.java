package com.taskflow.task.controller;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.File;
import java.io.FileWriter;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Xac thuc JWT cho Task Service (khong can MySQL/Docker, su dung H2 embedded DB).
 *
 * Su dung @SpringBootTest(webEnvironment = MOCK) de khoi dong toan bo application
 * context (bao gom JwtResourceServerConfig tu taskflow-common va SecurityConfiguration),
 * nhung:
 * - Su dung H2 embedded DB va tat Flyway/ddl-auto de khong can MySQL server.
 * - Ping endpoint khong goi service/repository, nen khong truy van DB trong test.
 *
 * - Khong token: 401
 * - Co token hop le (ky RS256 boi private key test, verify bang public key): 200
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class TaskAuthTest {

    static PrivateKey testPrivateKey;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        // Sinh RSA keypair tam thoi de test JWT
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair keyPair = keyGen.generateKeyPair();
        testPrivateKey = keyPair.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();

        // Luu public key vao file PEM tam thoi (JwtResourceServerConfig doc tu duong dan nay)
        File pubKeyFile = File.createTempFile("jwt-public-", ".pem");
        try (FileWriter writer = new FileWriter(pubKeyFile)) {
            writer.write("-----BEGIN PUBLIC KEY-----\n");
            String encoded = Base64.getEncoder().encodeToString(publicKey.getEncoded());
            for (int i = 0; i < encoded.length(); i += 64) {
                writer.write(encoded.substring(i, Math.min(i + 64, encoded.length())));
                writer.write("\n");
            }
            writer.write("-----END PUBLIC KEY-----\n");
        }
        pubKeyFile.deleteOnExit();

        registry.add("JWT_PUBLIC_KEY_PATH", () -> pubKeyFile.getAbsolutePath());
        registry.add("taskflow.internal-api-token", () -> "test-internal-token");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:taskdb;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/tasks/ping"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void withValidToken_returns200() throws Exception {
        String token = generateTestToken(UUID.randomUUID());
        mockMvc.perform(get("/api/v1/tasks/ping")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private String generateTestToken(UUID userId) throws JOSEException {
        SignedJWT signedJWT = new SignedJWT(
                new JWSHeader(JWSAlgorithm.RS256),
                new JWTClaimsSet.Builder()
                        .subject(userId.toString())
                        .claim("email", "test@example.com")
                        .build()
        );
        signedJWT.sign(new RSASSASigner(testPrivateKey));
        return signedJWT.serialize();
    }
}