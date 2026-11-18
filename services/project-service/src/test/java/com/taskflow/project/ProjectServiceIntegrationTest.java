package com.taskflow.project;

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
import com.taskflow.project.dto.ProjectMemberRequest;
import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectUpdateRequest;
import com.taskflow.project.entity.Project;
import com.taskflow.project.repository.ProjectMemberRepository;
import com.taskflow.project.repository.ProjectRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ProjectServiceIntegrationTest {

    private static final String INTERNAL_TOKEN = "test-internal-token";
    private static final UUID ORGANIZATION_ID = UUID.fromString("8e37e5cb-52f3-44ea-a872-87e97e6ea101");
    private static final UUID OWNER_ID = UUID.fromString("8e37e5cb-52f3-44ea-a872-87e97e6ea102");
    private static final UUID MEMBER_ID = UUID.fromString("8e37e5cb-52f3-44ea-a872-87e97e6ea103");
    private static final UUID OTHER_ORG_USER_ID = UUID.fromString("8e37e5cb-52f3-44ea-a872-87e97e6ea104");

    @Container
    static final MySQLContainer<?> mysql = new MySQLContainer<>(DockerImageName.parse("mysql:8.0.36"))
            .withDatabaseName("project_db")
            .withUsername("project_user")
            .withPassword("project_pass_2026");

    private static WireMockServer organizationService;
    private static PrivateKey testPrivateKey;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @BeforeAll
    static void startOrganizationServiceMock() {
        organizationServiceMock();
    }

    @AfterAll
    static void stopOrganizationServiceMock() {
        if (organizationService != null) {
            organizationService.stop();
        }
    }

    @DynamicPropertySource
    static void registerTestProperties(DynamicPropertyRegistry registry) throws Exception {
        WireMockServer mock = organizationServiceMock();

        KeyPairGenerator keyGenerator = KeyPairGenerator.getInstance("RSA");
        keyGenerator.initialize(2048);
        KeyPair keyPair = keyGenerator.generateKeyPair();
        testPrivateKey = keyPair.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();

        File publicKeyFile = File.createTempFile("project-service-jwt-public-", ".pem");
        try (FileWriter writer = new FileWriter(publicKeyFile, StandardCharsets.UTF_8)) {
            writer.write("-----BEGIN PUBLIC KEY-----\n");
            String encoded = Base64.getEncoder().encodeToString(publicKey.getEncoded());
            for (int i = 0; i < encoded.length(); i += 64) {
                writer.write(encoded.substring(i, Math.min(i + 64, encoded.length())));
                writer.write("\n");
            }
            writer.write("-----END PUBLIC KEY-----\n");
        }
        publicKeyFile.deleteOnExit();

        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("JWT_PUBLIC_KEY_PATH", publicKeyFile::getAbsolutePath);
        registry.add("taskflow.internal-api-token", () -> INTERNAL_TOKEN);
        registry.add("organization-service.url", mock::baseUrl);
        registry.add("spring.cloud.openfeign.client.config.organization-service.connectTimeout", () -> "1000");
        registry.add("spring.cloud.openfeign.client.config.organization-service.readTimeout", () -> "500");
    }

    @BeforeEach
    void resetDatabaseAndStubs() {
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
        organizationServiceMock().resetAll();
        stubActiveOrganizationMember(OWNER_ID, "ORGANIZATION_OWNER");
        stubActiveOrganizationMember(MEMBER_ID, "MEMBER");
    }

    @Test
    void projectLifecycle_createListDetailUpdateAddMemberAndArchive() throws Exception {
        String createResponse = mockMvc.perform(post("/api/v1/organizations/{organizationId}/projects", ORGANIZATION_ID)
                        .header("Authorization", bearerToken(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(projectRequest("Lifecycle Project"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.organizationId").value(ORGANIZATION_ID.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();
        UUID projectId = projectIdFrom(createResponse);

        mockMvc.perform(get("/api/v1/organizations/{organizationId}/projects", ORGANIZATION_ID)
                        .header("Authorization", bearerToken(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(projectId.toString()));

        mockMvc.perform(get("/api/v1/projects/{projectId}", projectId)
                        .header("Authorization", bearerToken(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myProjectRole").value("PROJECT_MANAGER"));

        mockMvc.perform(patch("/api/v1/projects/{projectId}", projectId)
                        .header("Authorization", bearerToken(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new ProjectUpdateRequest("Lifecycle Project Updated", null, null, null, null, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lifecycle Project Updated"));

        mockMvc.perform(post("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearerToken(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new ProjectMemberRequest(MEMBER_ID, "MEMBER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(MEMBER_ID.toString()))
                .andExpect(jsonPath("$.role").value("MEMBER"));

        mockMvc.perform(post("/api/v1/projects/{projectId}/archive", projectId)
                        .header("Authorization", bearerToken(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    void projectMembersAndOtherOrganizationsCannotModifyProject() throws Exception {
        UUID projectId = createProject("Authorization Project");
        addMember(projectId, MEMBER_ID);

        mockMvc.perform(patch("/api/v1/projects/{projectId}", projectId)
                        .header("Authorization", bearerToken(MEMBER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new ProjectUpdateRequest("Unauthorized update", null, null, null, null, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));

        mockMvc.perform(post("/api/v1/projects/{projectId}/archive", projectId)
                        .header("Authorization", bearerToken(MEMBER_ID)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/projects/{projectId}", projectId)
                        .header("Authorization", bearerToken(OTHER_ORG_USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));
    }

    @Test
    void unavailableOrganizationServiceReturnsShort503Response() throws Exception {
        UUID projectId = createProject("Organization Timeout Project");
        organizationServiceMock().resetAll();
        organizationServiceMock().stubFor(WireMock.get(urlPathEqualTo(memberPath(OWNER_ID)))
                .withHeader("X-Internal-Token", equalTo(INTERNAL_TOKEN))
                .willReturn(aResponse().withStatus(200).withFixedDelay(1500)));

        mockMvc.perform(get("/api/v1/projects/{projectId}", projectId)
                        .header("Authorization", bearerToken(OWNER_ID)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value("Organization service unavailable"))
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    void swaggerDocumentsPublicAndInternalProjectEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/projects/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{orgId}/projects'].post").exists())
                .andExpect(jsonPath("$.paths['/internal/projects/{projectId}/access'].get").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists())
                .andExpect(jsonPath("$.components.securitySchemes.internalToken").exists());
    }

    private UUID createProject(String name) throws Exception {
        String response = mockMvc.perform(post("/api/v1/organizations/{organizationId}/projects", ORGANIZATION_ID)
                        .header("Authorization", bearerToken(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(projectRequest(name))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return projectIdFrom(response);
    }

    private void addMember(UUID projectId, UUID userId) throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/members", projectId)
                        .header("Authorization", bearerToken(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new ProjectMemberRequest(userId, "MEMBER"))))
                .andExpect(status().isOk());
    }

    private ProjectRequest projectRequest(String name) {
        LocalDateTime startDate = LocalDateTime.now().plusDays(2).withNano(0);
        LocalDateTime endDate = startDate.plusDays(7);
        return new ProjectRequest(name, "Created by integration test", Project.Priority.MEDIUM, startDate, endDate);
    }

    private UUID projectIdFrom(String response) throws Exception {
        JsonNode body = objectMapper.readTree(response);
        return UUID.fromString(body.get("id").asText());
    }

    private String bearerToken(UUID userId) throws JOSEException {
        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader(JWSAlgorithm.RS256),
                new JWTClaimsSet.Builder()
                        .subject(userId.toString())
                        .claim("email", userId + "@example.com")
                        .build());
        signedJwt.sign(new RSASSASigner(testPrivateKey));
        return "Bearer " + signedJwt.serialize();
    }

    private void stubActiveOrganizationMember(UUID userId, String role) {
        String body = "{\"organizationId\":\"" + ORGANIZATION_ID + "\",\"userId\":\"" + userId
                + "\",\"role\":\"" + role + "\",\"status\":\"ACTIVE\"}";
        organizationServiceMock().stubFor(WireMock.get(urlPathEqualTo(memberPath(userId)))
                .withHeader("X-Internal-Token", equalTo(INTERNAL_TOKEN))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private static String memberPath(UUID userId) {
        return "/internal/organizations/" + ORGANIZATION_ID + "/members/" + userId;
    }

    private static synchronized WireMockServer organizationServiceMock() {
        if (organizationService == null) {
            organizationService = new WireMockServer(WireMockConfiguration.options().dynamicPort());
            organizationService.start();
        }
        return organizationService;
    }
}
