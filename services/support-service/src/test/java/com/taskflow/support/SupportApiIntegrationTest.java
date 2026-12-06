package com.taskflow.support;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.taskflow.support.repository.ReportCommentRepository;
import com.taskflow.support.repository.ReportRepository;
import com.taskflow.support.repository.ReportEventRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Path;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "taskflow.security.enabled=true",
        "taskflow.security.public-paths[0]=/actuator/health",
        "taskflow.internal-api-token=integration-test-token"
})
@AutoConfigureMockMvc
@Testcontainers
class SupportApiIntegrationTest {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("support_integration")
            .withUsername("support")
            .withPassword("support");

    private static final WireMockServer AUTH_SERVER = startAuthServer();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private ReportCommentRepository commentRepository;
    @Autowired
    private ReportEventRepository eventRepository;
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("JWT_PUBLIC_KEY_PATH", () -> Path.of(
                System.getProperty("user.dir"), "..", "..", "public.pem")
                .toAbsolutePath().normalize().toString());
        registry.add("auth-service.url", () -> "http://localhost:" + AUTH_SERVER.port());
    }

    @AfterAll
    static void stopAuthServer() {
        AUTH_SERVER.stop();
    }

    @BeforeEach
    void clearDatabaseAndAuthStubs() {
        eventRepository.deleteAll();
        commentRepository.deleteAll();
        reportRepository.deleteAll();
        AUTH_SERVER.resetAll();
    }

    @Test
    void userSubmitsReportAdminProcessesAndRepliesUserSeesOnlyPublicComment() throws Exception {
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();
        UUID admin = UUID.randomUUID();
        stubAdmin(admin);

        MvcResult created = mockMvc.perform(post("/api/v1/reports")
                        .with(jwtFor(userA))
                        .contentType("application/json")
                        .content("""
                                {
                                  "type":"BUG",
                                  "title":"Cannot save task",
                                  "description":"Raw <script> text",
                                  "organizationId":"%s",
                                  "projectId":"%s",
                                  "reporterUserId":"%s"
                                }
                                """.formatted(UUID.randomUUID(), UUID.randomUUID(), userB)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();

        UUID reportId = UUID.fromString(
                com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        org.assertj.core.api.Assertions.assertThat(reportRepository.findById(reportId).orElseThrow()
                .getReporterUserId()).isEqualTo(userA);
        org.assertj.core.api.Assertions.assertThat(reportRepository.findById(reportId).orElseThrow()
                .getDescription()).isEqualTo("Raw <script> text");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/reports/{id}", reportId).with(jwtFor(userB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/admin/reports/{id}", reportId)
                        .with(jwtFor(admin))
                        .contentType("application/json")
                        .content("""
                                {"status":"IN_PROGRESS","assignedAdminId":"%s"}
                                """.formatted(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/v1/admin/reports/{id}", reportId)
                        .with(jwtFor(admin))
                        .contentType("application/json")
                        .content("""
                                {"status":"RESOLVED","resolutionNote":"Fix deployed"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        mockMvc.perform(post("/api/v1/admin/reports/{id}/comments", reportId)
                        .with(jwtFor(admin))
                        .contentType("application/json")
                        .content("""
                                {"content":"Internal triage note","internal":true}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/admin/reports/{id}/comments", reportId)
                        .with(jwtFor(admin))
                        .contentType("application/json")
                        .content("""
                                {"content":"The issue is fixed","internal":false}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/reports/{id}", reportId).with(jwtFor(userA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments.length()").value(1))
                .andExpect(jsonPath("$.comments[0].content").value("The issue is fixed"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/admin/reports/{id}", reportId).with(jwtFor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments.length()").value(2))
                .andExpect(jsonPath("$.events.length()").value(7));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/api/v1/admin/reports")
                        .queryParam("status", "RESOLVED")
                        .queryParam("q", "Cannot")
                        .with(jwtFor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/api/v1/admin/stats/reports").with(jwtFor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.byStatus.RESOLVED").value(1));

        stubRegularUser(userB);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/api/v1/admin/reports").with(jwtFor(userB)))
                .andExpect(status().isForbidden());
    }

    @Test
    void validatesReportInputAndEnforcesTheTwentyFourHourLimit() throws Exception {
        UUID userId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/reports")
                        .with(jwtFor(userId))
                        .contentType("application/json")
                        .content("{\"type\":\"BUG\",\"description\":\"missing title\"}"))
                .andExpect(status().isBadRequest());

        for (int index = 0; index < 10; index++) {
            mockMvc.perform(post("/api/v1/reports")
                            .with(jwtFor(userId))
                            .contentType("application/json")
                            .content("""
                                    {"type":"OTHER","title":"Report %d","description":"Details"}
                                    """.formatted(index)))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(post("/api/v1/reports")
                        .with(jwtFor(userId))
                        .contentType("application/json")
                        .content("""
                                {"type":"OTHER","title":"Too many","description":"Details"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(
                        "You can submit at most 10 reports in a 24-hour period"));
    }

    private static WireMockServer startAuthServer() {
        WireMockServer server = new WireMockServer(0);
        server.start();
        server.stubFor(get(urlPathMatching("/internal/users/.*/platform-role"))
                .withHeader("X-Internal-Token", equalTo("integration-test-token"))
                .willReturn(aResponse().withStatus(404)));
        return server;
    }

    private void stubAdmin(UUID userId) {
        AUTH_SERVER.stubFor(get(urlPathMatching("/internal/users/" + userId + "/platform-role"))
                .withHeader("X-Internal-Token", equalTo("integration-test-token"))
                .willReturn(aResponse().withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"userId":"%s","platformRole":"SYSTEM_ADMIN","status":"ACTIVE"}
                                """.formatted(userId))));
    }

    private void stubRegularUser(UUID userId) {
        AUTH_SERVER.stubFor(get(urlPathMatching("/internal/users/" + userId + "/platform-role"))
                .withHeader("X-Internal-Token", equalTo("integration-test-token"))
                .willReturn(aResponse().withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"userId":"%s","platformRole":"USER","status":"ACTIVE"}
                                """.formatted(userId))));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor jwtFor(UUID userId) {
        return jwt().jwt(jwt -> jwt.subject(userId.toString()).claim("userId", userId.toString()));
    }
}
