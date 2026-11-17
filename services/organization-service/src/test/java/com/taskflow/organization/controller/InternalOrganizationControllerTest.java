package com.taskflow.organization.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.organization.dto.InternalMemberResponse;
import com.taskflow.common.exception.GlobalExceptionHandler;
import com.taskflow.organization.exception.ResourceNotFoundException;
import com.taskflow.organization.security.InternalApiTokenFilter;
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
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new InternalApiTokenFilter(INTERNAL_TOKEN, objectMapper))
                .build();
    }

    private static final String INTERNAL_TOKEN = "test-internal-token";
    private static final UUID ORG_ID = UUID.fromString("f4e5d6c7-b8a9-2222-2222-222222222222");
    private static final UUID USER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 13, 10, 0, 0);

    @Test
    void getInternalMember_returnsOkWhenMemberExists() throws Exception {
        InternalMemberResponse response = new InternalMemberResponse(
                ORG_ID, USER_ID, "ORGANIZATION_OWNER", "ACTIVE");
        given(organizationService.getInternalMember(eq(ORG_ID), eq(USER_ID))).willReturn(response);

        mockMvc.perform(get("/internal/organizations/{id}/members/{userId}", ORG_ID, USER_ID)
                        .header("X-Internal-Token", INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(ORG_ID.toString()))
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.role").value("ORGANIZATION_OWNER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.joinedAt").doesNotExist());
    }

    @Test
    void getInternalMember_returnsNotFoundWhenNotMember() throws Exception {
        given(organizationService.getInternalMember(eq(ORG_ID), eq(USER_ID)))
                .willThrow(new ResourceNotFoundException("User is not an active member of this organization"));

        mockMvc.perform(get("/internal/organizations/{id}/members/{userId}", ORG_ID, USER_ID)
                        .header("X-Internal-Token", INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void getInternalMember_withoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/internal/organizations/{id}/members/{userId}", ORG_ID, USER_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value(
                        "/internal/organizations/" + ORG_ID + "/members/" + USER_ID));
    }

    @Test
    void getInternalMember_withWrongTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/internal/organizations/{id}/members/{userId}", ORG_ID, USER_ID)
                        .header("X-Internal-Token", "wrong-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
