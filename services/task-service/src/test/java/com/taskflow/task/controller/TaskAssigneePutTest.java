package com.taskflow.task.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.dto.ProjectMemberResponse;
import com.taskflow.task.dto.TaskAssigneeRequest;
import com.taskflow.task.dto.TaskRequest;
import com.taskflow.task.dto.TaskAssignedNotificationRequest;
import com.taskflow.task.client.NotificationClient;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.exception.AccessDeniedException;
import com.taskflow.task.repository.TaskRepository;
import com.taskflow.task.service.TaskAccessService;
import com.taskflow.task.client.ProjectClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests cho PUT /api/v1/tasks/{id}/assignees (Task 4.11).
 *
 * <p>Su dung SpringBootTest + H2 + MockBean de khong phu thuoc vao Project Service thuc.
 * - giao thanh cong (1 assignee ACTIVE)      -> 200, assigneeIds chua userId
 * - nguoi ngoai project (getMember = empty)  -> 422
 * - nhieu hon 1 assignee                     -> 422
 * - bo giao (danh sach rong)                 -> 200, assigneeIds = []
 * - member (non-manager) goi                 -> 403
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class TaskAssigneePutTest {

    // ── JWT setup (dung chung voi TaskAuthTest) ────────────────────────────────
    static PrivateKey testPrivateKey;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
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

        registry.add("JWT_PUBLIC_KEY_PATH", pubKeyFile::getAbsolutePath);
        registry.add("taskflow.internal-api-token", () -> "test-internal-token");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:taskdb-assignee;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
    }

    // ── DI ────────────────────────────────────────────────────────────────────
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired TaskRepository taskRepository;

    @MockBean TaskAccessService taskAccessService;
    @MockBean ProjectClient projectClient;
    @MockBean NotificationClient notificationClient;

    // ── Du lieu dung chung ────────────────────────────────────────────────────
    final UUID managerId  = UUID.randomUUID();
    final UUID memberId   = UUID.randomUUID();
    final UUID outsiderId = UUID.randomUUID();
    final UUID projectId  = UUID.randomUUID();
    final UUID organizationId = UUID.randomUUID();
    String taskId;

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();

        // Tao task trong H2
        Task task = new Task(
                UUID.randomUUID().toString(),
                projectId.toString(),
                "Test Task",
                null,
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null, null, 0.0,
                managerId.toString()
        );
        taskId = taskRepository.save(task).getId();

        // Manager: co quyen manage
        ProjectAccess managerAccess = new ProjectAccess(organizationId, "ACTIVE", "MEMBER", "PROJECT_MANAGER");
        when(taskAccessService.requireTaskAccess(taskId, managerId)).thenReturn(managerAccess);
        when(taskAccessService.canManage(managerAccess)).thenReturn(true);

        // Member: khong co quyen manage -> requireManage nem AccessDeniedException
        ProjectAccess memberAccess = new ProjectAccess(null, "ACTIVE", "MEMBER", "PROJECT_MEMBER");
        when(taskAccessService.requireTaskAccess(taskId, memberId)).thenReturn(memberAccess);
        when(taskAccessService.canManage(memberAccess)).thenReturn(false);
        // requireManage gia lap nem exception
        org.mockito.Mockito.doThrow(new AccessDeniedException("Manage access required"))
                .when(taskAccessService).requireManage(memberAccess);

        // memberId la thanh vien ACTIVE cua project
        when(projectClient.getMember(projectId, memberId))
                .thenReturn(Optional.of(new ProjectMemberResponse(memberId, "PROJECT_MEMBER")));
        // outsiderId khong la thanh vien
        when(projectClient.getMember(projectId, outsiderId))
                .thenReturn(Optional.empty());
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private String token(UUID userId) throws JOSEException {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader(JWSAlgorithm.RS256),
                new JWTClaimsSet.Builder()
                        .subject(userId.toString())
                        .claim("email", "test@example.com")
                        .build()
        );
        jwt.sign(new RSASSASigner(testPrivateKey));
        return jwt.serialize();
    }

    private String body(List<UUID> ids) throws Exception {
        return objectMapper.writeValueAsString(new TaskAssigneeRequest(ids));
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    void assignActiveMember_returns200WithAssigneeId() throws Exception {
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", "Bearer " + token(managerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(memberId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeIds[0]").value(memberId.toString()));

        verify(notificationClient).createTaskAssigned(new TaskAssignedNotificationRequest(
                memberId,
                UUID.fromString(taskId),
                "Test Task",
                projectId,
                organizationId));

        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", "Bearer " + token(managerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(memberId))))
                .andExpect(status().isOk());

        verify(notificationClient, org.mockito.Mockito.times(1)).createTaskAssigned(any());
    }

    @Test
    void assignOutsider_returns422() throws Exception {
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", "Bearer " + token(managerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(outsiderId))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void assignMoreThanOne_returns422() throws Exception {
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", "Bearer " + token(managerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(memberId, outsiderId))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unassign_returns200WithEmptyList() throws Exception {
        // Tien hanh: giao truoc
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", "Bearer " + token(managerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(memberId))))
                .andExpect(status().isOk());

        // Bo giao
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", "Bearer " + token(managerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeIds").isEmpty());
    }

    @Test
    void memberWithoutManage_returns403() throws Exception {
        mockMvc.perform(put("/api/v1/tasks/" + taskId + "/assignees")
                        .header("Authorization", "Bearer " + token(memberId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(List.of(memberId))))
                .andExpect(status().isForbidden());
    }
}
