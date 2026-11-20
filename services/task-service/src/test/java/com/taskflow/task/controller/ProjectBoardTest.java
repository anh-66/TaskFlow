package com.taskflow.task.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.taskflow.task.repository.WorkflowColumnRepository;
import com.taskflow.task.service.TaskAccessService;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests cho GET /api/v1/projects/{projectId}/board (Task 4.14).
 * - board dung thu tu (4 cot kem task sap xep theo position)
 * - du 4 cot ke ca khi project chua co task
 * - nguoi ngoai project tra ve 403
 * - cot co > 200 task se bi gioi han 200 kem co truncated = true
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ProjectBoardTest {

    static PrivateKey testPrivateKey;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair keyPair = keyGen.generateKeyPair();
        testPrivateKey = keyPair.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();

        File pubKeyFile = File.createTempFile("jwt-public-board-", ".pem");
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
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:taskdb-board;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired TaskRepository taskRepository;
    @Autowired WorkflowColumnRepository workflowColumnRepository;

    @MockBean TaskAccessService taskAccessService;
    @MockBean ProjectClient projectClient;

    final UUID memberId   = UUID.randomUUID();
    final UUID outsiderId = UUID.randomUUID();
    final UUID projectId  = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();
        workflowColumnRepository.deleteAll();

        // Member: duoc phep truy cap project
        ProjectAccess memberAccess = new ProjectAccess(UUID.randomUUID(), "ACTIVE", "MEMBER", "PROJECT_MEMBER");
        when(taskAccessService.requireProjectAccess(projectId.toString(), memberId)).thenReturn(memberAccess);

        // Outsider: khong co quyen -> nem AccessDeniedException (403)
        doThrow(new AccessDeniedException("Access denied to project: " + projectId))
                .when(taskAccessService).requireProjectAccess(projectId.toString(), outsiderId);
    }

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

    @Test
    @DisplayName("Board dung thu tu cot va task sap xep theo position")
    void board_correctOrderAndTasks() throws Exception {
        // Tao task 1 (TODO, pos 2.0)
        Task t1 = new Task(UUID.randomUUID().toString(), projectId.toString(), "Task B", "Desc",
                TaskStatus.TODO, TaskPriority.HIGH, null, LocalDate.now().plusDays(2), 2.0, memberId.toString());
        t1.addAssignee(new TaskAssignee(UUID.randomUUID().toString(), t1, memberId.toString()));
        taskRepository.save(t1);

        // Tao task 2 (TODO, pos 1.0) -> phai dung truoc task 1
        Task t2 = new Task(UUID.randomUUID().toString(), projectId.toString(), "Task A", "Desc",
                TaskStatus.TODO, TaskPriority.MEDIUM, null, LocalDate.now().plusDays(1), 1.0, memberId.toString());
        taskRepository.save(t2);

        // Tao task 3 (DONE, pos 0.5)
        Task t3 = new Task(UUID.randomUUID().toString(), projectId.toString(), "Task Done", "Desc",
                TaskStatus.DONE, TaskPriority.LOW, null, null, 0.5, memberId.toString());
        taskRepository.save(t3);

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/board")
                        .header("Authorization", "Bearer " + token(memberId))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                // 4 cot
                .andExpect(jsonPath("$.columns", hasSize(4)))
                // Cot 1: TODO
                .andExpect(jsonPath("$.columns[0].code").value("TODO"))
                .andExpect(jsonPath("$.columns[0].name").value("To Do"))
                .andExpect(jsonPath("$.columns[0].position").value(1))
                .andExpect(jsonPath("$.columns[0].isDone").value(false))
                .andExpect(jsonPath("$.columns[0].truncated").value(false))
                .andExpect(jsonPath("$.columns[0].tasks", hasSize(2)))
                // Trong cot TODO, task 2 (pos 1.0) phai truoc task 1 (pos 2.0)
                .andExpect(jsonPath("$.columns[0].tasks[0].id").value(t2.getId()))
                .andExpect(jsonPath("$.columns[0].tasks[0].title").value("Task A"))
                .andExpect(jsonPath("$.columns[0].tasks[0].priority").value("MEDIUM"))
                .andExpect(jsonPath("$.columns[0].tasks[0].version").value(0))
                .andExpect(jsonPath("$.columns[0].tasks[1].id").value(t1.getId()))
                .andExpect(jsonPath("$.columns[0].tasks[1].title").value("Task B"))
                .andExpect(jsonPath("$.columns[0].tasks[1].assigneeIds[0]").value(memberId.toString()))
                // Cot 2: IN_PROGRESS (rong)
                .andExpect(jsonPath("$.columns[1].code").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.columns[1].tasks", empty()))
                // Cot 3: REVIEW (rong)
                .andExpect(jsonPath("$.columns[2].code").value("REVIEW"))
                .andExpect(jsonPath("$.columns[2].tasks", empty()))
                // Cot 4: DONE (1 task)
                .andExpect(jsonPath("$.columns[3].code").value("DONE"))
                .andExpect(jsonPath("$.columns[3].isDone").value(true))
                .andExpect(jsonPath("$.columns[3].tasks", hasSize(1)))
                .andExpect(jsonPath("$.columns[3].tasks[0].id").value(t3.getId()));
    }

    @Test
    @DisplayName("Project chua co task van tra ve du 4 cot rong")
    void board_emptyProject_returns4Columns() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/board")
                        .header("Authorization", "Bearer " + token(memberId))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns", hasSize(4)))
                .andExpect(jsonPath("$.columns[0].code").value("TODO"))
                .andExpect(jsonPath("$.columns[0].tasks", empty()))
                .andExpect(jsonPath("$.columns[0].truncated").value(false))
                .andExpect(jsonPath("$.columns[1].code").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.columns[1].tasks", empty()))
                .andExpect(jsonPath("$.columns[2].code").value("REVIEW"))
                .andExpect(jsonPath("$.columns[2].tasks", empty()))
                .andExpect(jsonPath("$.columns[3].code").value("DONE"))
                .andExpect(jsonPath("$.columns[3].tasks", empty()));
    }

    @Test
    @DisplayName("Nguoi ngoai project truy cap board tra ve 403 Forbidden")
    void board_outsider_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/board")
                        .header("Authorization", "Bearer " + token(outsiderId))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Cot co > 200 task se bi cat o 200 va co truncated = true")
    void board_truncated_whenMoreThan200Tasks() throws Exception {
        List<Task> batch = new ArrayList<>();
        for (int i = 0; i < 205; i++) {
            batch.add(new Task(
                    UUID.randomUUID().toString(),
                    projectId.toString(),
                    "Task " + i,
                    null,
                    TaskStatus.TODO,
                    TaskPriority.LOW,
                    null, null,
                    (double) i,
                    memberId.toString()
            ));
        }
        taskRepository.saveAll(batch);

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/board")
                        .header("Authorization", "Bearer " + token(memberId))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns[0].code").value("TODO"))
                .andExpect(jsonPath("$.columns[0].tasks", hasSize(200)))
                .andExpect(jsonPath("$.columns[0].truncated").value(true))
                .andExpect(jsonPath("$.columns[1].truncated").value(false));
    }
}
