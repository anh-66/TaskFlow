package com.taskflow.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.taskflow.task.dto.TaskAssigneeRequest;
import com.taskflow.task.dto.TaskMoveRequest;
import com.taskflow.task.dto.TaskRequest;
import com.taskflow.task.dto.TaskStatusRequest;
import com.taskflow.task.client.NotificationClient;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.repository.TaskRepository;
import com.taskflow.task.repository.WorkflowColumnRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration Test toan dien cho Task Service (Task 4.15).
 * - Su dung Testcontainers MySQL 8.0 + Flyway migrations + Hibernate ddl-auto=validate.
 * - Su dung WireMock gia lap Project Service (/internal/projects/**).
 * - Kiem thu vong doi day du: tao -> giao -> doi trang thai -> keo tha -> board -> xoa.
 * - Kiem thu cac kich ban muc 13.5:
 *   + User project khac truy cap task -> 403
 *   + Member xoa task -> 403
 *   + Giao task cho nguoi ngoai project -> 422
 *   + Project Service khong phan hoi -> 503
 *   + Hai nguoi cung sua mot task -> 409
 * - Kiem tra Swagger OpenAPI documentation day du.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
public class TaskServiceIntegrationTest {

    private static final String INTERNAL_TOKEN = "test-internal-token";
    private static final UUID PROJECT_ID = UUID.fromString("9a123456-1111-2222-3333-444444444444");
    private static final UUID OTHER_PROJECT_ID = UUID.fromString("9a123456-9999-8888-7777-666666666666");
    private static final UUID MANAGER_ID = UUID.fromString("9a123456-1111-2222-3333-555555555555");
    private static final UUID SECOND_MANAGER_ID = UUID.fromString("9a123456-1111-2222-3333-555555555556");
    private static final UUID MEMBER_ID = UUID.fromString("9a123456-1111-2222-3333-666666666666");
    private static final UUID OTHER_PROJECT_USER_ID = UUID.fromString("9a123456-1111-2222-3333-777777777777");
    private static final UUID OUTSIDER_ID = UUID.fromString("9a123456-1111-2222-3333-888888888888");

    @Container
    static final MySQLContainer<?> mysql = new MySQLContainer<>(DockerImageName.parse("mysql:8.0.36"))
            .withDatabaseName("task_db")
            .withUsername("task_user")
            .withPassword("task_pass_2026");

    private static WireMockServer projectServiceWireMock;
    private static PrivateKey testPrivateKey;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TaskRepository taskRepository;
    @Autowired private WorkflowColumnRepository workflowColumnRepository;
    @MockBean private NotificationClient notificationClient;

    @BeforeAll
    static void startWireMock() {
        projectServiceMock();
    }

    @AfterAll
    static void stopWireMock() {
        if (projectServiceWireMock != null) {
            projectServiceWireMock.stop();
        }
    }

    private static synchronized WireMockServer projectServiceMock() {
        if (projectServiceWireMock == null) {
            projectServiceWireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
            projectServiceWireMock.start();
        }
        return projectServiceWireMock;
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        WireMockServer mock = projectServiceMock();

        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair keyPair = keyGen.generateKeyPair();
        testPrivateKey = keyPair.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();

        File pubKeyFile = File.createTempFile("task-service-jwt-public-", ".pem");
        try (FileWriter writer = new FileWriter(pubKeyFile, StandardCharsets.UTF_8)) {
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
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("JWT_PUBLIC_KEY_PATH", pubKeyFile::getAbsolutePath);
        registry.add("taskflow.internal-api-token", () -> INTERNAL_TOKEN);
        registry.add("project-service.url", mock::baseUrl);
        registry.add("spring.cloud.openfeign.client.config.project-service.connectTimeout", () -> "1000");
        registry.add("spring.cloud.openfeign.client.config.project-service.readTimeout", () -> "1000");
    }

    @BeforeEach
    void resetState() {
        taskRepository.deleteAll();
        workflowColumnRepository.deleteAll();
        projectServiceMock().resetAll();

        // Stub access cho MANAGER (PROJECT_MANAGER trong PROJECT_ID)
        stubProjectAccess(PROJECT_ID, MANAGER_ID, "MEMBER", "PROJECT_MANAGER", "ACTIVE");
        stubProjectAccess(PROJECT_ID, SECOND_MANAGER_ID, "MEMBER", "PROJECT_MANAGER", "ACTIVE");
        // Stub access cho MEMBER (PROJECT_MEMBER trong PROJECT_ID)
        stubProjectAccess(PROJECT_ID, MEMBER_ID, "MEMBER", "PROJECT_MEMBER", "ACTIVE");
        // Stub member lookup cho MEMBER_ID trong PROJECT_ID
        stubProjectMember(PROJECT_ID, MEMBER_ID, "PROJECT_MEMBER");

        // Stub access cho OTHER_PROJECT_USER_ID (khong thuoc PROJECT_ID) -> null projectRole
        stubProjectAccessDenied(PROJECT_ID, OTHER_PROJECT_USER_ID);

        // Stub outsider lookup trong PROJECT_ID -> 404 (khong phai thanh vien)
        projectServiceMock().stubFor(WireMock.get(urlPathEqualTo("/internal/projects/" + PROJECT_ID + "/members/" + OUTSIDER_ID))
                .willReturn(aResponse().withStatus(404)));
    }

    private String bearerToken(UUID userId) throws JOSEException {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader(JWSAlgorithm.RS256),
                new JWTClaimsSet.Builder()
                        .subject(userId.toString())
                        .claim("email", userId + "@example.com")
                        .build()
        );
        jwt.sign(new RSASSASigner(testPrivateKey));
        return "Bearer " + jwt.serialize();
    }

    private void stubProjectAccess(UUID projectId, UUID userId, String orgRole, String projectRole, String status) {
        String body = String.format("""
                {
                    "projectId": "%s",
                    "organizationId": "%s",
                    "projectStatus": "%s",
                    "orgRole": "%s",
                    "projectRole": "%s"
                }
                """, projectId, UUID.randomUUID(), status, orgRole, projectRole);

        projectServiceMock().stubFor(WireMock.get(urlPathEqualTo("/internal/projects/" + projectId + "/access"))
                .withQueryParam("userId", equalTo(userId.toString()))
                .withHeader("X-Internal-Token", equalTo(INTERNAL_TOKEN))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private void stubProjectAccessDenied(UUID projectId, UUID userId) {
        String body = String.format("""
                {
                    "projectId": "%s",
                    "organizationId": "%s",
                    "projectStatus": "ACTIVE",
                    "orgRole": "MEMBER",
                    "projectRole": null
                }
                """, projectId, UUID.randomUUID());

        projectServiceMock().stubFor(WireMock.get(urlPathEqualTo("/internal/projects/" + projectId + "/access"))
                .withQueryParam("userId", equalTo(userId.toString()))
                .withHeader("X-Internal-Token", equalTo(INTERNAL_TOKEN))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private void stubProjectMember(UUID projectId, UUID userId, String role) {
        String body = String.format("""
                {
                    "userId": "%s",
                    "role": "%s"
                }
                """, userId, role);

        projectServiceMock().stubFor(WireMock.get(urlPathEqualTo("/internal/projects/" + projectId + "/members/" + userId))
                .withHeader("X-Internal-Token", equalTo(INTERNAL_TOKEN))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    // ─── Integration Test: Tao -> Giao -> Doi trang thai -> Keo tha -> Board -> Xoa ─

    @Test
    @DisplayName("Vong doi day du cua Task: tao -> giao -> doi trang thai -> keo tha -> board -> xoa")
    void fullLifecycle_createAssignUpdateStatusMoveBoardDelete() throws Exception {
        // 1. Tao task moi (POST /api/v1/tasks)
        TaskRequest createReq = new TaskRequest(
                PROJECT_ID,
                "E2E Integration Task",
                "Description for integration test",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                LocalDate.now(),
                LocalDate.now().plusDays(7),
                null,
                null,
                List.of()
        );

        String createRes = mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.title").value("E2E Integration Task"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn().getResponse().getContentAsString();

        JsonNode createdNode = objectMapper.readTree(createRes);
        String taskId = createdNode.get("id").asText();
        Long version = createdNode.get("version").asLong();

        // 2. Giao task cho Member (PUT /api/v1/tasks/{id}/assignees)
        TaskAssigneeRequest assignReq = new TaskAssigneeRequest(List.of(MEMBER_ID));
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeIds", hasSize(1)))
                .andExpect(jsonPath("$.assigneeIds[0]").value(MEMBER_ID.toString()));

        // 3. Doi trang thai sang IN_PROGRESS (PATCH /api/v1/tasks/{id}/status)
        TaskStatusRequest statusReq = new TaskStatusRequest(TaskStatus.IN_PROGRESS, version);
        String statusRes = mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(version + 1))
                .andReturn().getResponse().getContentAsString();

        version = objectMapper.readTree(statusRes).get("version").asLong();

        // 4. Keo tha sang REVIEW (PATCH /api/v1/tasks/{id}/move)
        TaskMoveRequest moveReq = new TaskMoveRequest();
        moveReq.setStatus(TaskStatus.REVIEW);
        moveReq.setVersion(version);
        String moveRes = mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/move")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(moveReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEW"))
                .andExpect(jsonPath("$.version").value(version + 1))
                .andReturn().getResponse().getContentAsString();

        // 5. Kiem tra board (GET /api/v1/projects/{projectId}/board)
        mockMvc.perform(get("/api/v1/projects/" + PROJECT_ID + "/board")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns", hasSize(4)))
                // Cot REVIEW (index 2) phai chua task nay
                .andExpect(jsonPath("$.columns[2].code").value("REVIEW"))
                .andExpect(jsonPath("$.columns[2].tasks", hasSize(1)))
                .andExpect(jsonPath("$.columns[2].tasks[0].id").value(taskId))
                .andExpect(jsonPath("$.columns[2].tasks[0].title").value("E2E Integration Task"));

        // 6. Xoa task (DELETE /api/v1/tasks/{id})
        mockMvc.perform(delete("/api/v1/tasks/" + taskId)
                        .header("Authorization", bearerToken(MANAGER_ID)))
                .andExpect(status().isNoContent());

        // Kiem tra task khong con ton tai (GET /api/v1/tasks/{id} -> 404)
        mockMvc.perform(get("/api/v1/tasks/" + taskId)
                        .header("Authorization", bearerToken(MANAGER_ID)))
                .andExpect(status().isNotFound());
    }

    // ─── Kich ban muc 13.5: User project khac truy cap task -> 403 ────────────

    @Test
    @DisplayName("13.5: User project khac truy cap task bi tu choi voi status 403")
    void userProjectKhac_truyCapTask_returns403() throws Exception {
        // Tao task boi MANAGER
        TaskRequest createReq = new TaskRequest(
                PROJECT_ID, "Secret Task", null, TaskStatus.TODO, TaskPriority.LOW, null, null,
                null, null, List.of()
        );
        String res = mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String taskId = objectMapper.readTree(res).get("id").asText();

        // OTHER_PROJECT_USER_ID truy cap task cua PROJECT_ID -> 403
        mockMvc.perform(get("/api/v1/tasks/" + taskId)
                        .header("Authorization", bearerToken(OTHER_PROJECT_USER_ID)))
                .andExpect(status().isForbidden());
    }

    // ─── Kich ban muc 13.5: Member xoa task -> 403 ────────────────────────────

    @Test
    @DisplayName("13.5: Member co gang xoa task bi tu choi voi status 403")
    void member_xoaTask_returns403() throws Exception {
        TaskRequest createReq = new TaskRequest(
                PROJECT_ID, "Task to delete", null, TaskStatus.TODO, TaskPriority.LOW, null, null,
                null, null, List.of()
        );
        String res = mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String taskId = objectMapper.readTree(res).get("id").asText();

        // Member thu xoa task -> 403 (yeu cau quyen Manage)
        mockMvc.perform(delete("/api/v1/tasks/" + taskId)
                        .header("Authorization", bearerToken(MEMBER_ID)))
                .andExpect(status().isForbidden());
    }

    // ─── Kich ban muc 13.5: Giao task cho nguoi ngoai project -> 422 ──────────

    @Test
    @DisplayName("13.5: Giao task cho nguoi ngoai project tra ve status 422")
    void giaoTask_choNguoiNgoaiProject_returns422() throws Exception {
        TaskRequest createReq = new TaskRequest(
                PROJECT_ID, "Task for outsider", null, TaskStatus.TODO, TaskPriority.LOW, null, null,
                null, null, List.of()
        );
        String res = mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String taskId = objectMapper.readTree(res).get("id").asText();

        // Giao cho OUTSIDER_ID (khong phai thanh vien active) -> 422
        TaskAssigneeRequest assignReq = new TaskAssigneeRequest(List.of(OUTSIDER_ID));
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isUnprocessableEntity());
    }

    // ─── Kich ban muc 13.5: Project Service khong phan hoi -> 503 ─────────────

    @Test
    @DisplayName("13.5: Project Service khong phan hoi tra ve status 503 Service Unavailable")
    void projectService_khongPhanHoi_returns503() throws Exception {
        UUID brokenProjectId = UUID.randomUUID();
        // Project Service does not respond before Feign's configured read timeout.
        projectServiceMock().stubFor(WireMock.get(urlPathEqualTo("/internal/projects/" + brokenProjectId + "/access"))
                .willReturn(aResponse().withStatus(200).withFixedDelay(1500)));

        mockMvc.perform(get("/api/v1/projects/" + brokenProjectId + "/board")
                        .header("Authorization", bearerToken(MANAGER_ID)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.path").value("/api/v1/projects/" + brokenProjectId + "/board"));
    }

    // ─── Kich ban muc 13.5: Hai nguoi cung sua mot task -> 409 ────────────────

    @Test
    @DisplayName("13.5: Hai nguoi dong thoi sua cung mot task gay xung dot version -> 409 Conflict")
    void haiNguoiCungSuaMotTask_returns409() throws Exception {
        TaskRequest createReq = new TaskRequest(
                PROJECT_ID, "Concurrent Task", null, TaskStatus.TODO, TaskPriority.LOW, null, null,
                null, null, List.of()
        );
        String res = mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String taskId = objectMapper.readTree(res).get("id").asText();
        Long initialVersion = 0L;

        // Nguoi thu nhat sua thanh cong -> version tang len 1
        TaskStatusRequest update1 = new TaskStatusRequest(TaskStatus.IN_PROGRESS, initialVersion);
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status")
                        .header("Authorization", bearerToken(MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        // Nguoi thu hai van gui version cu (0) -> 409 Conflict
        TaskStatusRequest update2 = new TaskStatusRequest(TaskStatus.DONE, initialVersion);
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status")
                        .header("Authorization", bearerToken(SECOND_MANAGER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ─── Swagger / OpenAPI doc check ──────────────────────────────────────────

    @Test
    @DisplayName("Swagger OpenApi documents public and internal task endpoints")
    void swaggerDocumentsTaskEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/tasks'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{id}/assignees'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{id}/status'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{id}/move'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/projects/{projectId}/board'].get").exists())
                .andExpect(jsonPath("$.paths['/internal/tasks/ping'].get").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists())
                .andExpect(jsonPath("$.components.securitySchemes.internalToken").exists())
                .andExpect(jsonPath("$.paths['/internal/tasks/ping'].get.security[0].internalToken").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{id}/move'].patch.responses['503']").exists());
    }
}
