package com.taskflow.project.controller;

import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.entity.ProjectStatus;
import com.taskflow.project.service.ProjectAccessService;
import com.taskflow.project.service.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test cho GET /api/v1/organizations/{orgId}/projects.
 *
 * <p>Bảo đảm:
 * <ul>
 *   <li>Owner thấy tất cả project của org.</li>
 *   <li>Member chỉ thấy project mình là thành viên.</li>
 *   <li>Phân trang page/size hoạt động.</li>
 *   <li>Người không phải thành viên org nhận 403.</li>
 *   <li>Service chỉ gọi 1 lần per request (không N+1).</li>
 * </ul>
 */
@WebMvcTest(OrganizationProjectController.class)
class OrganizationProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectAccessService projectAccessService;

    @MockBean
    private ProjectService projectService;

    /** Test security: cho phép tất cả request (test tập trung vào controller logic). */

    private static final UUID ORG_ID = UUID.randomUUID();
    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final UUID MEMBER_ID = UUID.randomUUID();
    private static final UUID PROJECT_1_ID = UUID.randomUUID();
    private static final UUID PROJECT_2_ID = UUID.randomUUID();

    private static ProjectResponse makeProject(UUID id, String name, String status, String myRole) {
        return new ProjectResponse(
                id, name, "description", "MEDIUM",
                LocalDateTime.now(), LocalDateTime.now().plusDays(30),
                ORG_ID, OWNER_ID,
                LocalDateTime.now(), LocalDateTime.now(),
                status, myRole
        );
    }

    @Test
    void owner_seesAllProjectsWithPagination() throws Exception {
        OrgMembership ownerMembership = new OrgMembership("ORGANIZATION_OWNER", "ACTIVE");

        when(projectAccessService.requireOrgMember(ORG_ID, OWNER_ID)).thenReturn(ownerMembership);

        ProjectResponse p1 = makeProject(PROJECT_1_ID, "Alpha Project", "ACTIVE", null);
        ProjectResponse p2 = makeProject(PROJECT_2_ID, "Beta Project", "ARCHIVED", "PROJECT_MANAGER");
        Page<ProjectResponse> page = new PageImpl<>(List.of(p1, p2), PageRequest.of(0, 10), 2);

        when(projectService.getProjects(
                eq(ORG_ID), eq(OWNER_ID), eq("ORGANIZATION_OWNER"), isNull(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/organizations/{orgId}/projects", ORG_ID)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt().jwt(jwt -> jwt.subject(OWNER_ID.toString()).claim("email", "owner@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(PROJECT_1_ID.toString()))
                .andExpect(jsonPath("$.content[0].name").value("Alpha Project"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
                
                .andExpect(jsonPath("$.content[1].id").value(PROJECT_2_ID.toString()))
                .andExpect(jsonPath("$.content[1].name").value("Beta Project"))
                .andExpect(jsonPath("$.content[1].status").value("ARCHIVED"))
                .andExpect(jsonPath("$.content[1].myProjectRole").value("PROJECT_MANAGER"))
                .andExpect(jsonPath("$.totalElements").value(2));

        verify(projectAccessService).requireOrgMember(ORG_ID, OWNER_ID);
        verify(projectService).getProjects(
                eq(ORG_ID), eq(OWNER_ID), eq("ORGANIZATION_OWNER"), isNull(), any(Pageable.class));
    }

    @Test
    void member_seesOnlyOwnProjects() throws Exception {
        OrgMembership memberMembership = new OrgMembership("MEMBER", "ACTIVE");

        when(projectAccessService.requireOrgMember(ORG_ID, MEMBER_ID)).thenReturn(memberMembership);

        ProjectResponse p1 = makeProject(PROJECT_1_ID, "My Project", "ACTIVE", "MEMBER");
        Page<ProjectResponse> page = new PageImpl<>(List.of(p1), PageRequest.of(0, 10), 1);

        when(projectService.getProjects(
                eq(ORG_ID), eq(MEMBER_ID), eq("MEMBER"), isNull(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/organizations/{orgId}/projects", ORG_ID)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt().jwt(jwt -> jwt.subject(MEMBER_ID.toString()).claim("email", "member@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(PROJECT_1_ID.toString()))
                .andExpect(jsonPath("$.content[0].myProjectRole").value("MEMBER"));

        verify(projectAccessService).requireOrgMember(ORG_ID, MEMBER_ID);
        verify(projectService).getProjects(
                eq(ORG_ID), eq(MEMBER_ID), eq("MEMBER"), isNull(), any(Pageable.class));
    }

    @Test
    void pagination_respectsPageAndSize() throws Exception {
        OrgMembership ownerMembership = new OrgMembership("ORGANIZATION_OWNER", "ACTIVE");

        when(projectAccessService.requireOrgMember(ORG_ID, OWNER_ID)).thenReturn(ownerMembership);
        when(projectService.getProjects(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(1, 5)));

        mockMvc.perform(get("/api/v1/organizations/{orgId}/projects", ORG_ID)
                        .param("page", "1")
                        .param("size", "5")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt().jwt(jwt -> jwt.subject(OWNER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        verify(projectService).getProjects(
                eq(ORG_ID), eq(OWNER_ID), eq("ORGANIZATION_OWNER"), isNull(),
                argThat(pageable -> {
                    assertThat(pageable.getPageNumber()).isEqualTo(1);
                    assertThat(pageable.getPageSize()).isEqualTo(5);
                    return true;
                }));
    }

    @Test
    void statusFilter_isPassedToService() throws Exception {
        OrgMembership ownerMembership = new OrgMembership("ORGANIZATION_OWNER", "ACTIVE");

        when(projectAccessService.requireOrgMember(ORG_ID, OWNER_ID)).thenReturn(ownerMembership);
        when(projectService.getProjects(any(), any(), any(), eq(ProjectStatus.ACTIVE), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 10)));

        mockMvc.perform(get("/api/v1/organizations/{orgId}/projects", ORG_ID)
                        .param("status", "ACTIVE")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt().jwt(jwt -> jwt.subject(OWNER_ID.toString()))))
                .andExpect(status().isOk());

        verify(projectService).getProjects(
                eq(ORG_ID), eq(OWNER_ID), eq("ORGANIZATION_OWNER"), eq(ProjectStatus.ACTIVE), any(Pageable.class));
    }

    @Test
    void notOrgMember_returns403() throws Exception {
        when(projectAccessService.requireOrgMember(ORG_ID, OWNER_ID))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("Not a member"));

        mockMvc.perform(get("/api/v1/organizations/{orgId}/projects", ORG_ID)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt().jwt(jwt -> jwt.subject(OWNER_ID.toString()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void serviceCalledOnce_perRequest_noNPlusOne() throws Exception {
        OrgMembership ownerMembership = new OrgMembership("ORGANIZATION_OWNER", "ACTIVE");

        when(projectAccessService.requireOrgMember(ORG_ID, OWNER_ID)).thenReturn(ownerMembership);
        when(projectService.getProjects(any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 10)));

        mockMvc.perform(get("/api/v1/organizations/{orgId}/projects", ORG_ID)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt().jwt(jwt -> jwt.subject(OWNER_ID.toString()))))
                .andExpect(status().isOk());

        verify(projectAccessService, times(1)).requireOrgMember(ORG_ID, OWNER_ID);
        verify(projectService, times(1)).getProjects(any(), any(), any(), any(), any(Pageable.class));
    }
}
