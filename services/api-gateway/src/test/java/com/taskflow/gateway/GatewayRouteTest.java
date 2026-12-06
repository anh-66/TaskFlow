package com.taskflow.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;



/**
 * Test routing của API Gateway bằng WebTestClient + WireMock.
 * Mỗi WireMock Server mô phỏng một backend service (auth, organization, project, task).
 * Route URIs được override qua @DynamicPropertySource để trỏ tới WireMock ports.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayRouteTest {

    private static WireMockServer authMock;
    private static WireMockServer orgMock;
    private static WireMockServer projectMock;
    private static WireMockServer taskMock;

    @Autowired
    private WebTestClient webTestClient;

    @BeforeAll
    static void startMocks() {
        authMock = new WireMockServer(0);
        orgMock = new WireMockServer(0);
        projectMock = new WireMockServer(0);
        taskMock = new WireMockServer(0);
        authMock.start();
        orgMock.start();
        projectMock.start();
        taskMock.start();

        com.github.tomakehurst.wiremock.client.WireMock.configureFor(authMock.port());
        com.github.tomakehurst.wiremock.client.WireMock.stubFor(
            com.github.tomakehurst.wiremock.client.WireMock.get(com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching("/api/v1/.*"))
                .willReturn(com.github.tomakehurst.wiremock.client.WireMock.aResponse()
                    .withStatus(200).withBody("auth-service")));

        com.github.tomakehurst.wiremock.client.WireMock.configureFor(orgMock.port());
        com.github.tomakehurst.wiremock.client.WireMock.stubFor(
            com.github.tomakehurst.wiremock.client.WireMock.get(com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching("/api/v1/.*"))
                .willReturn(com.github.tomakehurst.wiremock.client.WireMock.aResponse()
                    .withStatus(200).withBody("organization-service")));

        com.github.tomakehurst.wiremock.client.WireMock.configureFor(projectMock.port());
        com.github.tomakehurst.wiremock.client.WireMock.stubFor(
            com.github.tomakehurst.wiremock.client.WireMock.get(com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching("/api/v1/.*"))
                .willReturn(com.github.tomakehurst.wiremock.client.WireMock.aResponse()
                    .withStatus(200).withBody("project-service")));

        com.github.tomakehurst.wiremock.client.WireMock.configureFor(taskMock.port());
        com.github.tomakehurst.wiremock.client.WireMock.stubFor(
            com.github.tomakehurst.wiremock.client.WireMock.get(com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching("/api/v1/.*"))
                .willReturn(com.github.tomakehurst.wiremock.client.WireMock.aResponse()
                    .withStatus(200).withBody("task-service")));
    }

    @AfterAll
    static void stopMocks() {
        if (authMock != null) authMock.stop();
        if (orgMock != null) orgMock.stop();
        if (projectMock != null) projectMock.stop();
        if (taskMock != null) taskMock.stop();
    }

    @DynamicPropertySource
    static void overrideRouteUris(DynamicPropertyRegistry registry) {
        // Set BOTH uri and predicates for each route (predicates required by GatewayProperties validation)
        registry.add("spring.cloud.gateway.server.webflux.routes[0].uri", () -> "http://localhost:" + authMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[0].predicates[0]", () -> "Path=/api/v1/admin/users/**, /api/v1/admin/audit-logs/**, /api/v1/admin/stats/users, /api/v1/admin/ping");
        registry.add("spring.cloud.gateway.server.webflux.routes[1].uri", () -> "http://localhost:" + authMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[1].predicates[0]", () -> "Path=/api/v1/auth/**, /api/v1/users/**");
        registry.add("spring.cloud.gateway.server.webflux.routes[2].uri", () -> "http://localhost:" + projectMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[2].predicates[0]", () -> "Path=/api/v1/organizations/*/projects/**");
        registry.add("spring.cloud.gateway.server.webflux.routes[2].predicates[1]", () -> "Method=GET,POST");
        registry.add("spring.cloud.gateway.server.webflux.routes[3].uri", () -> "http://localhost:" + taskMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[3].predicates[0]", () -> "Path=/api/v1/organizations/*/dashboard");
        registry.add("spring.cloud.gateway.server.webflux.routes[4].uri", () -> "http://localhost:" + orgMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[4].predicates[0]", () -> "Path=/api/v1/organizations/**, /api/v1/invitations/**");
        registry.add("spring.cloud.gateway.server.webflux.routes[5].uri", () -> "http://localhost:" + taskMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[5].predicates[0]", () -> "Path=/api/v1/projects/*/tasks/**, /api/v1/projects/*/board");
        registry.add("spring.cloud.gateway.server.webflux.routes[6].uri", () -> "http://localhost:" + taskMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[6].predicates[0]", () -> "Path=/api/v1/projects/*/dashboard");
        registry.add("spring.cloud.gateway.server.webflux.routes[7].uri", () -> "http://localhost:" + projectMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[7].predicates[0]", () -> "Path=/api/v1/projects/**");
        registry.add("spring.cloud.gateway.server.webflux.routes[8].uri", () -> "http://localhost:" + taskMock.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[8].predicates[0]", () -> "Path=/api/v1/tasks/**, /api/v1/me/dashboard");
    }

    @Test
    void testAuthRoute() {
        webTestClient.get().uri("/api/v1/auth/token")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("auth-service");
    }

    @Test
    void testUsersRoute() {
        webTestClient.get().uri("/api/v1/users/me")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("auth-service");
    }

    @Test
    void testAdminAuthRoute() {
        webTestClient.get().uri("/api/v1/admin/ping")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("auth-service");
    }

    @Test
    void testOrganizationProjectsRoute() {
        webTestClient.get().uri("/api/v1/organizations/1/projects")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("project-service");
    }

    @Test
    void testOrganizationRoute() {
        webTestClient.get().uri("/api/v1/organizations/1")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("organization-service");
    }

    @Test
    void testInvitationsRoute() {
        webTestClient.get().uri("/api/v1/invitations/1")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("organization-service");
    }

    @Test
    void testProjectTasksRoute() {
        webTestClient.get().uri("/api/v1/projects/1/tasks")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("task-service");
    }

    @Test
    void testProjectBoardRoute() {
        webTestClient.get().uri("/api/v1/projects/1/board")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("task-service");
    }

    @Test
    void testProjectRoute() {
        webTestClient.get().uri("/api/v1/projects/1")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("project-service");
    }

    @Test
    void testTaskRoute() {
        webTestClient.get().uri("/api/v1/tasks/1")
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class).isEqualTo("task-service");
    }

    @Test
    void testInternalRouteBlocked() {
        webTestClient.get().uri("/internal/admin")
            .exchange()
            .expectStatus().isForbidden();
    }
}
