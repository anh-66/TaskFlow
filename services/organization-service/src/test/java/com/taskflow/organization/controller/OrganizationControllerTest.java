package com.taskflow.organization.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.organization.dto.CreateOrganizationRequest;
import com.taskflow.organization.dto.CreateOrganizationResponse;
import com.taskflow.organization.dto.MemberPageResponse;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.dto.OrganizationResponse;
import com.taskflow.organization.dto.OrganizationPageResponse;
import com.taskflow.organization.dto.UpdateMemberRoleRequest;
import com.taskflow.organization.dto.UpdateOrganizationRequest;
import com.taskflow.common.exception.GlobalExceptionHandler;
import com.taskflow.organization.exception.NotOrgMemberException;
import com.taskflow.organization.exception.InsufficientOrgRoleException;
import com.taskflow.organization.exception.LastOwnerException;
import com.taskflow.organization.service.OrganizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class OrganizationControllerTest {

    @Mock
    private OrganizationService organizationService;

    @InjectMocks
    private OrganizationController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new LoggingPrincipalResolver())
                .build();
    }

    static class LoggingPrincipalResolver implements HandlerMethodArgumentResolver {
        @Override
        public boolean supportsParameter(MethodParameter parameter) {
            return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
        }

        @Override
        public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                      NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
            Authentication auth = (Authentication) webRequest.getUserPrincipal();
            return auth == null ? null : auth.getPrincipal();
        }
    }

    private static final UUID OWNER_ID = UUID.fromString("a1b2c3d4-e1f2-1111-1111-111111111111");
    private static final UUID ORG_ID = UUID.fromString("f4e5d6c7-b8a9-2222-2222-222222222222");
    private static final UUID OTHER_USER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 13, 10, 0, 0);

    @Test
    void createOrganization_returnsCreated() throws Exception {
        CreateOrganizationRequest request = new CreateOrganizationRequest("My Org", "A description");
        CreateOrganizationResponse response = new CreateOrganizationResponse(
                ORG_ID, "My Org", "my-org", "A description", "ACTIVE", "ORGANIZATION_OWNER");

        given(organizationService.create(any(CreateOrganizationRequest.class), eq(OWNER_ID)))
                .willReturn(response);

        mockMvc.perform(post("/api/v1/organizations")
                        .with(principalAuthentication(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ORG_ID.toString()))
                .andExpect(jsonPath("$.name").value("My Org"))
                .andExpect(jsonPath("$.slug").value("my-org"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.myRole").value("ORGANIZATION_OWNER"));

        verify(organizationService).create(any(CreateOrganizationRequest.class), eq(OWNER_ID));
    }

    @Test
    void getOrganization_returnsOk() throws Exception {
        OrganizationResponse response = new OrganizationResponse(
                ORG_ID, "My Org", "my-org", null, "ACTIVE", OWNER_ID, NOW, NOW);
        given(organizationService.getById(eq(ORG_ID), eq(OWNER_ID))).willReturn(response);

        mockMvc.perform(get("/api/v1/organizations/{id}", ORG_ID)
                        .with(principalAuthentication(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ORG_ID.toString()));

        verify(organizationService).getById(ORG_ID, OWNER_ID);
    }

    @Test
    void getOrganization_forNonMemberReturnsForbiddenWithoutOrganizationData() throws Exception {
        given(organizationService.getById(eq(ORG_ID), eq(OTHER_USER_ID)))
                .willThrow(new NotOrgMemberException("You are not an active member of this organization"));

        mockMvc.perform(get("/api/v1/organizations/{id}", ORG_ID)
                        .with(principalAuthentication(OTHER_USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/v1/organizations/" + ORG_ID))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.name").doesNotExist());
    }

    @Test
    void listOrganizationsReturnsPageAndMembershipRole() throws Exception {
        OrganizationPageResponse page = new OrganizationPageResponse(
                List.of(new OrganizationPageResponse.OrganizationSummary(
                        ORG_ID, "My Org", "my-org", "A description", "ACTIVE",
                        OWNER_ID, NOW, NOW, "ORGANIZATION_OWNER")),
                1, 5, 6, 2);
        given(organizationService.listForUser(OWNER_ID, 1, 5)).willReturn(page);

        mockMvc.perform(get("/api/v1/organizations?page=1&size=5")
                        .with(principalAuthentication(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].id").value(ORG_ID.toString()))
                .andExpect(jsonPath("$.content[0].myRole").value("ORGANIZATION_OWNER"));

        verify(organizationService).listForUser(OWNER_ID, 1, 5);
    }

    @Test
    void updateOrganization_returnsOk() throws Exception {
        UpdateOrganizationRequest request = new UpdateOrganizationRequest("New Name", null);
        OrganizationResponse response = new OrganizationResponse(
                ORG_ID, "New Name", "my-org", null, "ACTIVE", OWNER_ID, NOW, NOW);
        given(organizationService.update(eq(ORG_ID), any(UpdateOrganizationRequest.class), eq(OWNER_ID)))
                .willReturn(response);

        mockMvc.perform(patch("/api/v1/organizations/{id}", ORG_ID)
                        .with(principalAuthentication(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.slug").value("my-org"));

        verify(organizationService).update(ORG_ID, request, OWNER_ID);
    }

    @Test
    void updateOrganization_asMemberReturnsForbiddenWithoutOrganizationData() throws Exception {
        given(organizationService.update(eq(ORG_ID), any(UpdateOrganizationRequest.class), eq(OTHER_USER_ID)))
                .willThrow(new InsufficientOrgRoleException("Only organization owners can perform this action"));

        mockMvc.perform(patch("/api/v1/organizations/{id}", ORG_ID)
                        .with(principalAuthentication(OTHER_USER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Unauthorized update\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.name").doesNotExist());
    }

    @Test
    void updateOrganization_withMissingBodyReturnsBadRequest() throws Exception {
        mockMvc.perform(patch("/api/v1/organizations/{id}", ORG_ID)
                        .with(principalAuthentication(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/api/v1/organizations/" + ORG_ID));
    }

    @Test
    void updateOrganization_withEmptyOrInvalidFieldsReturnsBadRequest() throws Exception {
        mockMvc.perform(patch("/api/v1/organizations/{id}", ORG_ID)
                        .with(principalAuthentication(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(patch("/api/v1/organizations/{id}", ORG_ID)
                        .with(principalAuthentication(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listMembers_returnsPagedMembers() throws Exception {
        MemberPageResponse page = new MemberPageResponse(
                List.of(new MemberPageResponse.MemberSummary(OWNER_ID, "ORGANIZATION_OWNER", "ACTIVE", NOW),
                        new MemberPageResponse.MemberSummary(OTHER_USER_ID, "MEMBER", "ACTIVE", NOW)),
                0, 2, 3, 2);
        given(organizationService.listMembers(ORG_ID, OWNER_ID, 0, 2)).willReturn(page);

        mockMvc.perform(get("/api/v1/organizations/{id}/members?page=0&size=2", ORG_ID)
                        .with(principalAuthentication(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].userId").value(OWNER_ID.toString()))
                .andExpect(jsonPath("$.content[0].role").value("ORGANIZATION_OWNER"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].name").doesNotExist())
                .andExpect(jsonPath("$.content[0].email").doesNotExist());

        verify(organizationService).listMembers(ORG_ID, OWNER_ID, 0, 2);
    }

    @Test
    void listMembers_forNonMemberReturnsForbidden() throws Exception {
        given(organizationService.listMembers(eq(ORG_ID), eq(OTHER_USER_ID), eq(0), eq(20)))
                .willThrow(new NotOrgMemberException("You are not an active member of this organization"));

        mockMvc.perform(get("/api/v1/organizations/{id}/members", ORG_ID)
                        .with(principalAuthentication(OTHER_USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/v1/organizations/" + ORG_ID + "/members"))
                .andExpect(jsonPath("$.content").doesNotExist());
    }

    @Test
    void removeMember_returnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{userId}", ORG_ID, OTHER_USER_ID)
                        .with(principalAuthentication(OWNER_ID)))
                .andExpect(status().isNoContent());

        verify(organizationService).removeMember(ORG_ID, OTHER_USER_ID, OWNER_ID);
    }

    @Test
    void updateMemberRole_returnsOk() throws Exception {
        UpdateMemberRoleRequest request = new UpdateMemberRoleRequest("MEMBER");
        MemberResponse response = new MemberResponse(
                UUID.randomUUID(), ORG_ID, OTHER_USER_ID, "MEMBER", "ACTIVE", NOW);
        given(organizationService.updateMemberRole(eq(ORG_ID), eq(OTHER_USER_ID),
                any(UpdateMemberRoleRequest.class), eq(OWNER_ID))).willReturn(response);

        mockMvc.perform(patch("/api/v1/organizations/{id}/members/{userId}", ORG_ID, OTHER_USER_ID)
                        .with(principalAuthentication(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(OTHER_USER_ID.toString()))
                .andExpect(jsonPath("$.role").value("MEMBER"));

        verify(organizationService).updateMemberRole(ORG_ID, OTHER_USER_ID, request, OWNER_ID);
    }

    @Test
    void updateMemberRole_asMemberReturnsForbidden() throws Exception {
        given(organizationService.updateMemberRole(eq(ORG_ID), eq(OTHER_USER_ID),
                any(UpdateMemberRoleRequest.class), eq(OTHER_USER_ID)))
                .willThrow(new InsufficientOrgRoleException("Only organization owners can perform this action"));

        mockMvc.perform(patch("/api/v1/organizations/{id}/members/{userId}", ORG_ID, OTHER_USER_ID)
                        .with(principalAuthentication(OTHER_USER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"MEMBER\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void removeLastOwnerReturnsUnprocessableEntity() throws Exception {
        doThrow(new LastOwnerException("Organization must retain at least one active owner"))
                .when(organizationService).removeMember(ORG_ID, OWNER_ID, OWNER_ID);

        mockMvc.perform(delete("/api/v1/organizations/{id}/members/{userId}", ORG_ID, OWNER_ID)
                        .with(principalAuthentication(OWNER_ID)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.error").value("Unprocessable Entity"));
    }

    private JwtAuthenticationToken auth(UUID userId) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .subject(userId.toString())
                .claim("email", "test@example.com")
                .header("alg", "none")
                .build();
        return new JwtAuthenticationToken(jwt);
    }

    private RequestPostProcessor principalAuthentication(UUID userId) {
        return request -> {
            request.setUserPrincipal(auth(userId));
            return request;
        };
    }

}
