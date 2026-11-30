package com.taskflow.task.controller;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.taskflow.task.client.ProjectClient;
import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.exception.AccessDeniedException;
import com.taskflow.task.repository.TaskRepository;
import com.taskflow.task.repository.TaskStatusHistoryRepository;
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

import java.io.File;
import java.io.FileWriter;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ProjectHistoryTest {

    static PrivateKey testPrivateKey;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair keyPair = keyGen.generateKeyPair();
        testPrivateKey = keyPair.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();

        File pubKeyFile = File.createTempFile("jwt-public-history-", ".pem");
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
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:taskdb-history;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
    }

    @Autowired MockMvc mockMvc;
    @Autowired TaskRepository taskRepository;
    @Autowired TaskStatusHistoryRepository taskStatusHistoryRepository;

    @MockBean com.taskflow.task.service.TaskAccessService taskAccessService;
    @MockBean ProjectClient projectClient;

    final UUID memberId = UUID.randomUUID();
    final UUID pmId = UUID.randomUUID();
    final UUID outsiderId = UUID.randomUUID();
    final UUID projectId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        taskStatusHistoryRepository.deleteAll();
        taskRepository.deleteAll();

        ProjectAccess memberAccess = new ProjectAccess(UUID.randomUUID(), "ACTIVE", "MEMBER", "PROJECT_MEMBER");
        ProjectAccess pmAccess = new ProjectAccess(UUID.randomUUID(), "ACTIVE", "MEMBER", "PROJECT_MANAGER");

        when(taskAccessService.requireProjectAccess(projectId.toString(), memberId)).thenReturn(memberAccess);
        when(taskAccessService.requireProjectAccess(projectId.toString(), pmId)).thenReturn(pmAccess);
        doThrow(new AccessDeniedException("Access denied to project: " + projectId))
                .when(taskAccessService).requireProjectAccess(projectId.toString(), outsiderId);
    }

    private String token(UUID userId) throws JOSEException {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .claim("userId", userId.toString())
                .expirationTime(new Date(System.currentTimeMillis() + 60_000))
                .build();
        SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        signedJWT.sign(new RSASSASigner(testPrivateKey));
        return signedJWT.serialize();
    }

    @Test
    @DisplayName("Ghi nhan lich su khi doi trang thai qua PATCH status va move, bo qua khi cung trang thai")
    void history_recordsStatusChangesAndReturnsLatestFirst() throws Exception {
        String taskId = UUID.randomUUID().toString();
        Task task = new Task(
                taskId,
                projectId.toString(),
                "Xay dung API lich su",
                null,
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                1.0,
                pmId.toString()
        );
        task.addAssignee(new TaskAssignee(UUID.randomUUID().toString(), task, memberId.toString()));
        taskRepository.save(task);

        ProjectAccess memberAccess = new ProjectAccess(UUID.randomUUID(), "ACTIVE", "MEMBER", "PROJECT_MEMBER");
        ProjectAccess pmAccess = new ProjectAccess(UUID.randomUUID(), "ACTIVE", "MEMBER", "PROJECT_MANAGER");
        when(taskAccessService.requireTaskAccess(taskId, memberId)).thenReturn(memberAccess);
        when(taskAccessService.requireTaskAccess(taskId, pmId)).thenReturn(pmAccess);

        // 1. Member chuyen TODO -> IN_PROGRESS qua /status
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status")
                        .header("Authorization", "Bearer " + token(memberId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"version\":0}"))
                .andExpect(status().isOk());

        // 2. Member keo tha trong cung cot IN_PROGRESS -> khong ghi lich su trung
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/move")
                        .header("Authorization", "Bearer " + token(memberId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\",\"version\":1}"))
                .andExpect(status().isOk());

        // 3. PM keo tha IN_PROGRESS -> DONE qua /move
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/move")
                        .header("Authorization", "Bearer " + token(pmId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\",\"version\":2}"))
                .andExpect(status().isOk());

        // 4. Lay lich su: phai co 2 ban ghi, moi nhat o tren cung
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/history")
                        .header("Authorization", "Bearer " + token(memberId))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].taskTitle").value("Xay dung API lich su"))
                .andExpect(jsonPath("$.content[0].changedBy").value(pmId.toString()))
                .andExpect(jsonPath("$.content[0].fromStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.content[0].toStatus").value("DONE"))
                .andExpect(jsonPath("$.content[0].changedAt").isNotEmpty())
                .andExpect(jsonPath("$.content[1].changedBy").value(memberId.toString()))
                .andExpect(jsonPath("$.content[1].fromStatus").value("TODO"))
                .andExpect(jsonPath("$.content[1].toStatus").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("Nguoi ngoai project truy cap lich su tra ve 403 Forbidden")
    void history_outsider_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/history")
                        .header("Authorization", "Bearer " + token(outsiderId))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }
}
