package com.taskflow.project.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.common.exception.GlobalExceptionHandler;
import com.taskflow.common.security.InternalApiTokenFilter;
import com.taskflow.project.dto.InternalProjectAccessResponse;
import com.taskflow.project.dto.InternalProjectMemberResponse;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.service.ProjectAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class InternalProjectControllerTest {

    private static final String INTERNAL_TOKEN = "test-internal-token";
    private static final UUID PROJECT_ID = UUID.fromString("f4e5d6c7-b8a9-2222-2222-222222222222");
    private static final UUID ORG_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID USER_ID = UUID.fromString("22222222-3333-4444-5555-666666666666");

    @Mock
    private ProjectAccessService projectAccessService;

    @InjectMocks
    private InternalProjectController controller;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new InternalApiTokenFilter(INTERNAL_TOKEN, objectMapper))
                .build();
    }

    @Test
    void getAccess_returnsProjectAndNullableRoles() throws Exception {
        given(projectAccessService.getInternalProjectAccess(eq(PROJECT_ID), eq(USER_ID)))
                .willReturn(new InternalProjectAccessResponse(
                        PROJECT_ID, ORG_ID, "ACTIVE", null, "MEMBER"));

        mockMvc.perform(get("/internal/projects/{projectId}/access", PROJECT_ID)
                        .queryParam("userId", USER_ID.toString())
                        .header("X-Internal-Token", INTERNAL_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(PROJECT_ID.toString()))
                .andExpect(jsonPath("$.organizationId").value(ORG_ID.toString()))
                .andExpect(jsonPath("$.projectStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.orgRole").value(nullValue()))
                .andExpect(jsonPath("$.projectRole").value("MEMBER"));
    }

    @Test
    void getAccess_returnsNotFoundWhenProjectDoesNotExist() throws Exception {
        given(projectAccessService.getInternalProjectAccess(eq(PROJECT_ID), eq(USER_ID)))
                .willThrow(new ResourceNotFoundException("Project not found"));

        mockMvc.perform(get("/internal/projects/{projectId}/access", PROJECT_ID)
                        .queryParam("userId", USER_ID.toString())
                        .header("X-Internal-Token", INTERNAL_TOKEN))
                .andExpect(status().isNotFound());
    }

    @Test
    void getMember_returnsUserAndRole() throws Exception {
        given(projectAccessService.getInternalProjectMember(eq(PROJECT_ID), eq(USER_ID)))
                .willReturn(new InternalProjectMemberResponse(USER_ID, "PROJECT_MANAGER"));

        mockMvc.perform(get("/internal/projects/{projectId}/members/{userId}", PROJECT_ID, USER_ID)
                        .header("X-Internal-Token", INTERNAL_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.role").value("PROJECT_MANAGER"));
    }

    @Test
    void getMember_returnsNotFoundWhenUserIsNotActiveMember() throws Exception {
        given(projectAccessService.getInternalProjectMember(eq(PROJECT_ID), eq(USER_ID)))
                .willThrow(new ResourceNotFoundException("Project member not found"));

        mockMvc.perform(get("/internal/projects/{projectId}/members/{userId}", PROJECT_ID, USER_ID)
                        .header("X-Internal-Token", INTERNAL_TOKEN))
                .andExpect(status().isNotFound());
    }

    @Test
    void getAccess_withoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/internal/projects/{projectId}/access", PROJECT_ID)
                        .queryParam("userId", USER_ID.toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/internal/projects/" + PROJECT_ID + "/access"));
    }
}
