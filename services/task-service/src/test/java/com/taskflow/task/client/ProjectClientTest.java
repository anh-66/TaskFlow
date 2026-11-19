package com.taskflow.task.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.taskflow.common.exception.ServiceUnavailableException;
import com.taskflow.task.dto.ProjectAccessResponse;
import com.taskflow.task.dto.ProjectMemberResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Test ProjectClient (OpenFeign) voi WireMock mo phong Project Service.
 * Tat Flyway va su dung H2 de khong can MySQL server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class ProjectClientTest {

    private static WireMockServer wireMockServer;
    private static final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMockServer.start();
    }

    @AfterAll
    static void stopWireMock() {
        wireMockServer.stop();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("project-service.url", () -> "http://localhost:" + wireMockServer.port());
        registry.add("taskflow.internal-api-token", () -> "test-internal-token");
        registry.add("taskflow.security.enabled", () -> "false");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:projectclienttest;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
    }

    @Autowired
    private ProjectClient projectClient;

    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Test
    @DisplayName("getAccess 200 -> tra ve ProjectAccessResponse du lieu chinh xac")
    void getAccess_whenProjectExists_returnsResponse() throws Exception {
        ProjectAccessResponse expected = new ProjectAccessResponse(
                PROJECT_ID, UUID.randomUUID(), "ACTIVE", "ORGANIZATION_OWNER", "PROJECT_MANAGER"
        );

        wireMockServer.stubFor(get(urlPathEqualTo("/internal/projects/" + PROJECT_ID + "/access"))
                .withQueryParam("userId", equalTo(USER_ID.toString()))
                .withHeader("X-Internal-Token", equalTo("test-internal-token"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expected))));

        var result = projectClient.getAccess(PROJECT_ID, USER_ID);

        assertThat(result).isPresent();
        assertThat(result.get().projectId()).isEqualTo(PROJECT_ID);
        assertThat(result.get().organizationId()).isNotNull();
        assertThat(result.get().projectStatus()).isEqualTo("ACTIVE");
        assertThat(result.get().orgRole()).isEqualTo("ORGANIZATION_OWNER");
        assertThat(result.get().projectRole()).isEqualTo("PROJECT_MANAGER");
    }

    @Test
    @DisplayName("getAccess 404 -> Optional.empty")
    void getAccess_whenProjectNotFound_returnsEmpty() {
        wireMockServer.stubFor(get(urlPathEqualTo("/internal/projects/" + PROJECT_ID + "/access"))
                .withQueryParam("userId", equalTo(USER_ID.toString()))
                .willReturn(aResponse().withStatus(404)));

        var result = projectClient.getAccess(PROJECT_ID, USER_ID);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("getAccess Project Service tra ve 503 -> ServiceUnavailableException")
    void getAccess_whenServiceReturns503_throwsServiceUnavailable() {
        wireMockServer.stubFor(get(urlPathEqualTo("/internal/projects/" + PROJECT_ID + "/access"))
                .withQueryParam("userId", equalTo(USER_ID.toString()))
                .willReturn(aResponse().withStatus(503)));

        assertThatThrownBy(() -> projectClient.getAccess(PROJECT_ID, USER_ID))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    @DisplayName("getMember 200 -> tra ve ProjectMemberResponse du lieu chinh xac")
    void getMember_whenMemberExists_returnsResponse() throws Exception {
        ProjectMemberResponse expected = new ProjectMemberResponse(USER_ID, "PROJECT_MANAGER");

        wireMockServer.stubFor(get(urlEqualTo("/internal/projects/" + PROJECT_ID + "/members/" + USER_ID))
                .withHeader("X-Internal-Token", equalTo("test-internal-token"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expected))));

        var result = projectClient.getMember(PROJECT_ID, USER_ID);

        assertThat(result).isPresent();
        assertThat(result.get().userId()).isEqualTo(USER_ID);
        assertThat(result.get().role()).isEqualTo("PROJECT_MANAGER");
    }

    @Test
    @DisplayName("getMember 404 -> Optional.empty")
    void getMember_whenMemberNotFound_returnsEmpty() {
        wireMockServer.stubFor(get(urlEqualTo("/internal/projects/" + PROJECT_ID + "/members/" + USER_ID))
                .willReturn(aResponse().withStatus(404)));

        var result = projectClient.getMember(PROJECT_ID, USER_ID);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("getMember Project Service tra ve 503 -> ServiceUnavailableException")
    void getMember_whenServiceReturns503_throwsServiceUnavailable() {
        wireMockServer.stubFor(get(urlEqualTo("/internal/projects/" + PROJECT_ID + "/members/" + USER_ID))
                .willReturn(aResponse().withStatus(503)));

        assertThatThrownBy(() -> projectClient.getMember(PROJECT_ID, USER_ID))
                .isInstanceOf(ServiceUnavailableException.class);
    }
}