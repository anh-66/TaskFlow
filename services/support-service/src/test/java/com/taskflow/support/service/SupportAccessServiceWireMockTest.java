package com.taskflow.support.service;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.taskflow.support.client.AuthClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.configureFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(
        classes = SupportAccessServiceWireMockTest.TestApplication.class,
        properties = {
                "taskflow.security.enabled=false",
                "taskflow.internal-api-token=test-internal-token",
                "spring.cloud.openfeign.client.config.auth-service.connectTimeout=2000",
                "spring.cloud.openfeign.client.config.auth-service.readTimeout=3000"
        })
class SupportAccessServiceWireMockTest {
    private static final WireMockServer AUTH_SERVER = new WireMockServer(0);

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            FlywayAutoConfiguration.class
    })
    @EnableFeignClients(clients = AuthClient.class)
    @Import(SupportAccessService.class)
    static class TestApplication {
    }

    @Autowired
    private SupportAccessService supportAccessService;

    @BeforeAll
    static void startAuthServer() {
        AUTH_SERVER.start();
        configureFor("localhost", AUTH_SERVER.port());
    }

    @AfterAll
    static void stopAuthServer() {
        AUTH_SERVER.stop();
    }

    @DynamicPropertySource
    static void authServiceProperties(DynamicPropertyRegistry registry) {
        registry.add("auth-service.url", () -> "http://localhost:" + AUTH_SERVER.port());
    }

    @BeforeEach
    void resetStubs() {
        AUTH_SERVER.resetAll();
    }

    @Test
    void permitsActiveAdminAndSendsInternalToken() {
        UUID userId = UUID.randomUUID();
        stubRole(userId, "SYSTEM_ADMIN", "ACTIVE");

        supportAccessService.requireAdmin(userId);

        verify(getRequestedFor(urlEqualTo("/internal/users/" + userId + "/platform-role"))
                .withHeader("X-Internal-Token", equalTo("test-internal-token")));
    }

    @Test
    void rejectsRegularOrLockedUsers() {
        UUID regularUser = UUID.randomUUID();
        UUID lockedAdmin = UUID.randomUUID();
        stubRole(regularUser, "USER", "ACTIVE");
        stubRole(lockedAdmin, "SYSTEM_ADMIN", "LOCKED");

        assertThatThrownBy(() -> supportAccessService.requireAdmin(regularUser))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(() -> supportAccessService.requireAdmin(lockedAdmin))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void mapsAuthServiceNetworkFailureToServiceUnavailable() {
        UUID userId = UUID.randomUUID();
        AUTH_SERVER.stubFor(get(urlEqualTo("/internal/users/" + userId + "/platform-role"))
                .willReturn(aResponse().withFault(
                        com.github.tomakehurst.wiremock.http.Fault.CONNECTION_RESET_BY_PEER)));

        assertThatThrownBy(() -> supportAccessService.requireAdmin(userId))
                .isInstanceOf(com.taskflow.common.exception.ServiceUnavailableException.class);
    }

    @Test
    void cachesTheRoleForSixtySeconds() {
        UUID userId = UUID.randomUUID();
        stubRole(userId, "SYSTEM_ADMIN", "ACTIVE");

        supportAccessService.requireAdmin(userId);
        supportAccessService.requireAdmin(userId);

        verify(1, getRequestedFor(urlEqualTo("/internal/users/" + userId + "/platform-role")));
    }

    private void stubRole(UUID userId, String role, String status) {
        stubFor(get(urlEqualTo("/internal/users/" + userId + "/platform-role"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"userId":"%s","platformRole":"%s","status":"%s"}
                                """.formatted(userId, role, status))));
    }
}
