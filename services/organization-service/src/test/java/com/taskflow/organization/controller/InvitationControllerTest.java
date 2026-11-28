package com.taskflow.organization.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.organization.dto.InviteMemberRequest;
import com.taskflow.organization.dto.InvitationResponse;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.dto.ReceivedInvitationResponse;
import com.taskflow.common.exception.GlobalExceptionHandler;
import com.taskflow.organization.exception.AccessDeniedException;
import com.taskflow.organization.exception.InsufficientOrgRoleException;
import com.taskflow.organization.exception.ResourceConflictException;
import com.taskflow.organization.service.InvitationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class InvitationControllerTest {

    @Mock
    private InvitationService invitationService;

    @InjectMocks
    private InvitationController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        controller, new ReceivedInvitationController(invitationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(
                                org.springframework.security.core.annotation.AuthenticationPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                        Authentication authentication = (Authentication) webRequest.getUserPrincipal();
                        return authentication == null ? null : authentication.getPrincipal();
                    }
                })
                .build();
    }

    private static final UUID ACTOR_ID = UUID.fromString("a1b2c3d4-e1f2-1111-1111-111111111111");
    private static final UUID ORG_ID = UUID.fromString("f4e5d6c7-b8a9-2222-2222-222222222222");
    private static final UUID USER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 13, 10, 0, 0);

    @Test
    void invite_returnsCreatedWithToken() throws Exception {
        UUID invitationId = UUID.randomUUID();
        InviteMemberRequest request = new InviteMemberRequest("user@example.com", "MEMBER");
        InvitationResponse response = new InvitationResponse(
                invitationId, "user@example.com", "MEMBER", NOW.plusDays(7), "raw-invitation-token");

        given(invitationService.invite(eq(ORG_ID), any(InviteMemberRequest.class), eq(ACTOR_ID)))
                .willReturn(response);

        mockMvc.perform(post("/api/v1/organizations/{id}/invitations", ORG_ID)
                        .with(principalAuthentication(ACTOR_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invitationId").value(invitationId.toString()))
                .andExpect(jsonPath("$.email").value("user@example.com"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.token").value("raw-invitation-token"));

        verify(invitationService).invite(eq(ORG_ID), any(InviteMemberRequest.class), eq(ACTOR_ID));
    }

    @Test
    void invite_duplicatePendingReturnsConflict() throws Exception {
        given(invitationService.invite(eq(ORG_ID), any(InviteMemberRequest.class), eq(ACTOR_ID)))
                .willThrow(new ResourceConflictException(
                        "A pending invitation already exists for this email in this organization"));

        mockMvc.perform(post("/api/v1/organizations/{id}/invitations", ORG_ID)
                        .with(principalAuthentication(ACTOR_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"role\":\"MEMBER\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    void invite_asMemberReturnsForbidden() throws Exception {
        given(invitationService.invite(eq(ORG_ID), any(InviteMemberRequest.class), eq(USER_ID)))
                .willThrow(new InsufficientOrgRoleException("Only organization owners can perform this action"));

        mockMvc.perform(post("/api/v1/organizations/{id}/invitations", ORG_ID)
                        .with(principalAuthentication(USER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\",\"role\":\"MEMBER\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void acceptInvitation_returnsOk() throws Exception {
        MemberResponse response = new MemberResponse(
                UUID.randomUUID(), ORG_ID, USER_ID, "MEMBER", "ACTIVE", NOW);
        given(invitationService.accept(eq("valid-token"), eq(USER_ID), eq("test@example.com")))
                .willReturn(response);

        mockMvc.perform(post("/api/v1/organizations/invitations/{token}/accept", "valid-token")
                        .with(principalAuthentication(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.role").value("MEMBER"));

        verify(invitationService).accept("valid-token", USER_ID, "test@example.com");
    }

    @Test
    void rejectInvitation_returnsNoContent() throws Exception {
        mockMvc.perform(post("/api/v1/organizations/invitations/{token}/reject", "valid-token")
                        .with(principalAuthentication(USER_ID)))
                .andExpect(status().isNoContent());

        verify(invitationService).reject("valid-token", USER_ID, "test@example.com");
    }

    @Test
    void rejectInvitation_wrongEmailReturnsForbidden() throws Exception {
        doThrow(new AccessDeniedException("This invitation was not sent to your email address"))
                .when(invitationService).reject(eq("valid-token"), eq(USER_ID), eq("test@example.com"));

        mockMvc.perform(post("/api/v1/organizations/invitations/{token}/reject", "valid-token")
                        .with(principalAuthentication(USER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        verify(invitationService).reject("valid-token", USER_ID, "test@example.com");
    }

    @Test
    void listReceivedInvitations_usesAuthenticatedEmail() throws Exception {
        given(invitationService.listReceivedInvitations("test@example.com"))
                .willReturn(List.of(new ReceivedInvitationResponse(
                        UUID.randomUUID(), ORG_ID, "TaskFlow", "test@example.com",
                        "MEMBER", NOW.plusDays(7), NOW, ACTOR_ID)));

        mockMvc.perform(get("/api/v1/invitations/received")
                        .with(principalAuthentication(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].organizationName").value("TaskFlow"))
                .andExpect(jsonPath("$[0].email").value("test@example.com"));

        verify(invitationService).listReceivedInvitations("test@example.com");
    }

    @Test
    void acceptReceivedInvitation_usesAccountEmailAndInvitationId() throws Exception {
        UUID invitationId = UUID.randomUUID();
        given(invitationService.accept(eq(invitationId), eq(USER_ID), eq("test@example.com")))
                .willReturn(new MemberResponse(
                        UUID.randomUUID(), ORG_ID, USER_ID, "MEMBER", "ACTIVE", NOW));

        mockMvc.perform(post("/api/v1/invitations/{id}/accept", invitationId)
                        .with(principalAuthentication(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(ORG_ID.toString()));

        verify(invitationService).accept(invitationId, USER_ID, "test@example.com");
    }

    @Test
    void rejectReceivedInvitation_usesAccountEmailAndInvitationId() throws Exception {
        UUID invitationId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/invitations/{id}/reject", invitationId)
                        .with(principalAuthentication(USER_ID)))
                .andExpect(status().isNoContent());

        verify(invitationService).reject(invitationId, USER_ID, "test@example.com");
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
