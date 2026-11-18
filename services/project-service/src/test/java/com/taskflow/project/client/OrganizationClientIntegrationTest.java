package com.taskflow.project.client;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.taskflow.common.exception.ServiceUnavailableException;
import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.gateway.OrganizationGateway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.File;
import java.io.FileWriter;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end test của OrganizationClient qua WireMock (tập lệnh bên ngoài).
 *
 * <p>Sử dụng port cố định 18082 để tránh mâu thuẫn giữa port của WireMockServer
 * và property {@code organization-service.url} đã đặt ở {@link org.springframework.test.context.TestPropertySource}
 * (hoặc được giải quyết trong lúc Spring context khởi tạo).</p>
 */
@Testcontainers
@SpringBootTest(
        properties = {
                "organization-service.url=http://localhost:18082",
                "spring.cloud.openfeign.client.config.organization-service.connectTimeout=2000",
                "spring.cloud.openfeign.client.config.organization-service.readTimeout=3000"
        }
)
class OrganizationClientIntegrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>(DockerImageName.parse("mysql:8.0.36"))
            .withDatabaseName("project_db")
            .withUsername("project_user")
            .withPassword("project_pass_2026");

    static PrivateKey testPrivateKey;

    private static final String ORG_ID = "550e8400-e29b-41d4-a716-446655440000";
    private static final String USER_ID = "550e8400-e29b-41d4-a716-446655440001";
    private static final int WIREMOCK_PORT = 18082;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        // Sinh RSA keypair tạm để verify JWT trong test (giống ProjectAuthTest).
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair keyPair = keyGen.generateKeyPair();
        testPrivateKey = keyPair.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();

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

        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("taskflow.internal-api-token", () -> "test-internal-token");
        registry.add("JWT_PUBLIC_KEY_PATH", () -> pubKeyFile.getAbsolutePath());
    }

    private static WireMockServer wireMockServer;

    @Autowired
    private OrganizationGateway organizationGateway;

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(WireMockConfiguration.options().port(WIREMOCK_PORT));
        wireMockServer.start();
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    private StubMapping stub(String path, int status, String body) {
        return wireMockServer.stubFor(
                get(urlPathEqualTo(path))
                        .willReturn(aResponse()
                                .withStatus(status)
                                .withHeader("Content-Type", "application/json")
                                .withBody(body)));
    }

    @Test
    void getMember_whenMemberExists_returnsOrgMembership() {
        stub("/internal/organizations/" + ORG_ID + "/members/" + USER_ID,
                200,
                "{\"organizationId\":\"" + ORG_ID + "\",\"userId\":\"" + USER_ID + "\",\"role\":\"ADMIN\",\"status\":\"ACTIVE\"}");

        Optional<OrgMembership> result = organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID));

        assertThat(result).isPresent();
        assertThat(result.get().role()).isEqualTo("ADMIN");
        assertThat(result.get().status()).isEqualTo("ACTIVE");
    }

    @Test
    void getMember_whenMemberNotExist_returnsEmpty() {
        stub("/internal/organizations/" + ORG_ID + "/members/" + USER_ID,
                404,
                "{\"timestamp\":0,\"status\":404,\"error\":\"Not Found\",\"message\":\"Not Found\",\"path\":\"/internal/organizations/\" + ORG_ID + \"/members/\" + USER_ID}");

        Optional<OrgMembership> result = organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID));

        assertThat(result).isEmpty();
    }

    @Test
    void getMember_whenService500_throwsServiceUnavailable() {
        stub("/internal/organizations/" + ORG_ID + "/members/" + USER_ID,
                500,
                "{\"timestamp\":0,\"status\":500,\"error\":\"Internal Server Error\",\"message\":\"boom\",\"path\":\"/internal/organizations/xyz\"}");

        assertThatThrownBy(() -> organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID)))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void getMember_whenTimeout_throwsServiceUnavailable() {
        // Deliberately delay response more than readTimeout (3 giây).
        wireMockServer.stubFor(
                get(urlPathEqualTo("/internal/organizations/" + ORG_ID + "/members/" + USER_ID))
                        .willReturn(aResponse()
                                .withStatus(200)
                                .withFixedDelay(5000)));

        assertThatThrownBy(() -> organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID)))
                .isInstanceOf(ServiceUnavailableException.class);
    }
}
