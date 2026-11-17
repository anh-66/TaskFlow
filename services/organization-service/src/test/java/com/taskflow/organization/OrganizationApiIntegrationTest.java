package com.taskflow.organization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import com.taskflow.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "taskflow.security.enabled=false",
        "taskflow.internal-api-token=test-internal-api-token",
        "invitation.token-ttl=7d"
})
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import(OrganizationApiIntegrationTest.ApiTestSecurityConfiguration.class)
class OrganizationApiIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("organization_db")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private OrganizationMemberRepository memberRepository;
    @Autowired
    private OrganizationRepository organizationRepository;

    @Test
    void createInviteAcceptViewChangeRoleAndRemoveMember() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID inviteeId = UUID.randomUUID();
        String inviteeEmail = "invitee-" + inviteeId + "@example.com";

        MvcResult createResult = mockMvc.perform(post("/api/v1/organizations")
                        .with(asUser(ownerId, "owner@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateOrganizationBody("Lifecycle Org " + ownerId, "integration flow"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.myRole").value("ORGANIZATION_OWNER"))
                .andReturn();
        UUID organizationId = UUID.fromString(
                objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asText());

        MvcResult inviteResult = mockMvc.perform(post("/api/v1/organizations/{id}/invitations", organizationId)
                        .with(asUser(ownerId, "owner@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new InviteRequest(inviteeEmail, "MEMBER"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(inviteeEmail))
                .andReturn();
        String invitationToken = objectMapper.readTree(inviteResult.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(post("/api/v1/organizations/invitations/{token}/accept", invitationToken)
                        .with(asUser(inviteeId, inviteeEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/organizations/{id}/members?page=0&size=20", organizationId)
                        .with(asUser(inviteeId, inviteeEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].userId").value(
                        org.hamcrest.Matchers.hasItem(inviteeId.toString())));

        mockMvc.perform(patch("/api/v1/organizations/{id}/members/{userId}", organizationId, inviteeId)
                        .with(asUser(ownerId, "owner@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ORGANIZATION_OWNER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ORGANIZATION_OWNER"));

        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{userId}", organizationId, inviteeId)
                        .with(asUser(ownerId, "owner@example.com")))
                .andExpect(status().isNoContent());

        assertThat(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                organizationId, inviteeId, MemberStatus.REMOVED)).isPresent();
    }

    @Test
    void userFromOneOrganizationCannotViewEditOrInviteIntoAnother() throws Exception {
        UUID ownerAId = UUID.randomUUID();
        UUID ownerBId = UUID.randomUUID();
        createOrganization(ownerAId, "Tenant A " + ownerAId);
        UUID organizationBId = createOrganization(ownerBId, "Tenant B " + ownerBId);

        mockMvc.perform(get("/api/v1/organizations/{id}", organizationBId)
                        .with(asUser(ownerAId, "owner-a@example.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch("/api/v1/organizations/{id}", organizationBId)
                        .with(asUser(ownerAId, "owner-a@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cross-tenant edit\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/v1/organizations/{id}/invitations", organizationBId)
                        .with(asUser(ownerAId, "owner-a@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unexpected@example.com\",\"role\":\"MEMBER\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertThat(organizationRepository.findById(organizationBId).orElseThrow().getName())
                .isEqualTo("Tenant B " + ownerBId);
    }

    @Test
    void swaggerDocumentsJwtAndInternalHeaderAuthentication() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.internalToken.name")
                        .value("X-Internal-Token"))
                .andExpect(jsonPath("$.paths['/internal/organizations/{orgId}/members/{userId}']"
                        + ".get.security[0].internalToken").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{id}'].get.security[0].bearerAuth")
                        .isArray());
    }

    private UUID createOrganization(UUID ownerId, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/organizations")
                        .with(asUser(ownerId, ownerId + "@example.com"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateOrganizationBody(name, null))))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asText());
    }

    private static RequestPostProcessor asUser(UUID userId, String email) {
        return jwt().jwt(token -> token.subject(userId.toString()).claim("email", email));
    }

    private record CreateOrganizationBody(String name, String description) { }
    private record InviteRequest(String email, String role) { }

    @TestConfiguration
    static class ApiTestSecurityConfiguration {
        @Bean
        @Order(2)
        SecurityFilterChain apiTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .securityMatcher("/api/**")
                    .csrf(csrf -> csrf.disable())
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                    .build();
        }
    }
}
