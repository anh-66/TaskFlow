package com.taskflow.organization.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.exception.GlobalExceptionHandler;
import com.taskflow.organization.exception.ResourceNotFoundException;
import com.taskflow.organization.service.OrganizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class InternalOrganizationControllerTest {

    @Mock
    private OrganizationService organizationService;

    @InjectMocks
    private InternalOrganizationController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    private static final UUID ORG_ID = UUID.fromString("f4e5d6c7-b8a9-2222-2222-222222222222");
    private static final UUID USER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 13, 10, 0, 0);

    @Test
    void getInternalMember_returnsOkWhenMemberExists() throws Exception {
        MemberResponse response = new MemberResponse(
                UUID.randomUUID(), ORG_ID, USER_ID, "MEMBER", "ACTIVE", NOW);
        given(organizationService.getInternalMember(eq(ORG_ID), eq(USER_ID))).willReturn(response);

        mockMvc.perform(get("/internal/organizations/{id}/members/{userId}", ORG_ID, USER_ID)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void getInternalMember_returnsNotFoundWhenNotMember() throws Exception {
        given(organizationService.getInternalMember(eq(ORG_ID), eq(USER_ID)))
                .willThrow(new ResourceNotFoundException("User is not an active member of this organization"));

        mockMvc.perform(get("/internal/organizations/{id}/members/{userId}", ORG_ID, USER_ID)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }
}
