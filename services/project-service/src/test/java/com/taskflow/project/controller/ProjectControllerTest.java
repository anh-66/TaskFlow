package com.taskflow.project.controller;

import com.taskflow.common.exception.GlobalExceptionHandler;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.dto.ProjectUpdateRequest;
import com.taskflow.project.exception.ProjectBusinessException;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.service.ProjectService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test cho GET /api/v1/projects/{id}.
 *
 * <p>Bảo đảm:
 * <ul>
 *   <li>Trả 200 kèm {@code myProjectRole} khi có quyền truy cập.</li>
 *   <li>Trả 403 khi không đủ quyền (AccessDeniedException).</li>
 *   <li>Trả 404 khi project không tìm thấy (ResourceNotFoundException).</li>
 *   <li>Trả 401 khi thiếu token xác thực.</li>
 * </ul>
 *
 * <p>Logic kiểm tra quyền 5 bước được đưuọc phủ test chi tiết ở
 * {@link com.taskflow.project.service.ProjectAccessServiceTest}; controller test này
 * tập trung vào ánh xạ endpoint và truyền các ngoại lệ về mã HTTP.
 */
@WebMvcTest(ProjectController.class)
@Import(GlobalExceptionHandler.class)
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProjectService projectService;

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ORG_ID = UUID.randomUUID();

    private static final String JWT_SUBJECT = USER_ID.toString();

    @Test
    void getProject_success_returns200WithMyProjectRole() throws Exception {
        when(projectService.getProjectById(eq(PROJECT_ID), eq(USER_ID)))
                .thenReturn(makeResponse("PROJECT_MANAGER"));

        mockMvc.perform(get("/api/v1/projects/{id}", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT).claim("email", "user@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(PROJECT_ID.toString()))
                .andExpect(jsonPath("$.myProjectRole").value("PROJECT_MANAGER"));

        verify(projectService).getProjectById(eq(PROJECT_ID), eq(USER_ID));
    }

    @Test
    void getProject_accessDenied_returns403() throws Exception {
        when(projectService.getProjectById(eq(PROJECT_ID), eq(USER_ID)))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("Access denied"));

        mockMvc.perform(get("/api/v1/projects/{id}", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getProject_notFound_returns404() throws Exception {
        when(projectService.getProjectById(eq(PROJECT_ID), eq(USER_ID)))
                .thenThrow(new ResourceNotFoundException("Project not found"));

        mockMvc.perform(get("/api/v1/projects/{id}", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isNotFound());
    }

    @Test
    void getProject_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/projects/{id}", PROJECT_ID))
                .andExpect(status().isUnauthorized());
    }

    private ProjectResponse makeResponse(String myRole) {
        return new ProjectResponse(
                PROJECT_ID, "Alpha Project", "description", "MEDIUM",
                LocalDateTime.now(), LocalDateTime.now().plusDays(30),
                ORG_ID, USER_ID,
                LocalDateTime.now(), LocalDateTime.now(),
                "ACTIVE", myRole
        );
    }

    /* ==================== PATCH /{id} ==================== */

    @Test
    void patchProject_projectManager_returns200() throws Exception {
        ProjectUpdateRequest request = new ProjectUpdateRequest("New Name", null, null, null, null, null);
        when(projectService.updateProject(eq(PROJECT_ID), eq(USER_ID), eq(request)))
                .thenReturn(makeResponse("PROJECT_MANAGER"));

        mockMvc.perform(patch("/api/v1/projects/{id}", PROJECT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request))
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myProjectRole").value("PROJECT_MANAGER"));

        verify(projectService).updateProject(eq(PROJECT_ID), eq(USER_ID), eq(request));
    }

    @Test
    void patchProject_projectMember_notManager_returns403() throws Exception {
        ProjectUpdateRequest request = new ProjectUpdateRequest("New Name", null, null, null, null, null);
        when(projectService.updateProject(eq(PROJECT_ID), eq(USER_ID), eq(request)))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("Access denied"));

        mockMvc.perform(patch("/api/v1/projects/{id}", PROJECT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request))
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isForbidden());
    }

    @Test
    void patchProject_orgOwner_returns200() throws Exception {
        ProjectUpdateRequest request = new ProjectUpdateRequest(null, null, null, null, null, null);
        when(projectService.updateProject(eq(PROJECT_ID), eq(USER_ID), eq(request)))
                .thenReturn(makeResponse(null));

        mockMvc.perform(patch("/api/v1/projects/{id}", PROJECT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request))
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isOk());
    }

    @Test
    void patchProject_archivedProject_returns422() throws Exception {
        ProjectUpdateRequest request = new ProjectUpdateRequest("New Name", null, null, null, null, null);
        when(projectService.updateProject(eq(PROJECT_ID), eq(USER_ID), eq(request)))
                .thenThrow(new ProjectBusinessException("Không thể sửa project đã được archive"));

        mockMvc.perform(patch("/api/v1/projects/{id}", PROJECT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request))
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void patchProject_statusNotActive_returns422() throws Exception {
        ProjectUpdateRequest request = new ProjectUpdateRequest(null, null, null, null, null, "ARCHIVED");
        when(projectService.updateProject(eq(PROJECT_ID), eq(USER_ID), eq(request)))
                .thenThrow(new ProjectBusinessException("Chỉ cho phép thiết lập status = ACTIVE"));

        mockMvc.perform(patch("/api/v1/projects/{id}", PROJECT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request))
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isUnprocessableEntity());
    }

    /* ==================== POST /{id}/archive ==================== */

    @Test
    void archiveProject_projectManager_returns200() throws Exception {
        when(projectService.archiveProject(eq(PROJECT_ID), eq(USER_ID)))
                .thenReturn(makeResponse("PROJECT_MANAGER"));

        mockMvc.perform(post("/api/v1/projects/{id}/archive", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isOk());

        verify(projectService).archiveProject(eq(PROJECT_ID), eq(USER_ID));
    }

    @Test
    void archiveProject_idempotent_returns200() throws Exception {
        when(projectService.archiveProject(eq(PROJECT_ID), eq(USER_ID)))
                .thenReturn(makeResponse("PROJECT_MANAGER"));

        mockMvc.perform(post("/api/v1/projects/{id}/archive", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/projects/{id}/archive", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isOk());

        verify(projectService, org.mockito.Mockito.times(2))
                .archiveProject(eq(PROJECT_ID), eq(USER_ID));
    }

    @Test
    void archiveProject_projectMember_notManager_returns403() throws Exception {
        when(projectService.archiveProject(eq(PROJECT_ID), eq(USER_ID)))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("Access denied"));

        mockMvc.perform(post("/api/v1/projects/{id}/archive", PROJECT_ID)
                        .with(jwt().jwt(j -> j.subject(JWT_SUBJECT))))
                .andExpect(status().isForbidden());
    }

    @Test
    void archiveProject_withoutToken_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/projects/{id}/archive", PROJECT_ID))
                .andExpect(status().isForbidden());
    }
}
