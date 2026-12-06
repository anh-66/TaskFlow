package com.taskflow.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SupportGatewayRouteTest {
    private static final WireMockServer SUPPORT_BACKEND = new WireMockServer(0);

    @Autowired
    private WebTestClient webTestClient;

    @BeforeAll
    static void startBackend() {
        SUPPORT_BACKEND.start();
        SUPPORT_BACKEND.stubFor(get(urlPathMatching("/api/v1/(reports|admin/reports|admin/stats/reports).*"))
                .willReturn(aResponse().withStatus(200).withBody("support-service")));
    }

    @AfterAll
    static void stopBackend() {
        SUPPORT_BACKEND.stop();
    }

    @DynamicPropertySource
    static void routeProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.gateway.server.webflux.routes[0].uri",
                () -> "http://localhost:" + SUPPORT_BACKEND.port());
        registry.add("spring.cloud.gateway.server.webflux.routes[0].predicates[0]",
                () -> "Path=/api/v1/reports/**, /api/v1/admin/reports/**, /api/v1/admin/stats/reports/**");
    }

    @Test
    void forwardsUserAndAdminReportPathsToSupportService() {
        webTestClient.get().uri("/api/v1/reports")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("support-service");

        webTestClient.get().uri("/api/v1/admin/reports")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("support-service");

        webTestClient.get().uri("/api/v1/admin/stats/reports")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("support-service");
    }
}
