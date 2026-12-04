import { apiClient } from "./client";
import type {
  Project,
  PageResponse,
  CreateProjectDto,
  UpdateProjectDto,
  ProjectStatusFilter,
  ProjectMember,
  AddProjectMemberDto,
  UpdateProjectMemberRoleDto,
} from "../types";

export const projectApi = {
  listByOrg: async (
    orgId: string,
    page = 0,
    size = 50,
    statusFilter?: ProjectStatusFilter
  ): Promise<PageResponse<Project>> => {
    const params: Record<string, string | number> = { page, size };
    if (statusFilter && statusFilter !== "ALL") {
      params["status"] = statusFilter;
    }
    const res = await apiClient.get<PageResponse<Project>>(
      `/organizations/${orgId}/projects`,
      { params }
    );
    return res.data;
  },
  getById: async (projectId: string): Promise<Project> => {
    const res = await apiClient.get<Project>(`/projects/${projectId}`);
    return res.data;
  },
  create: async (orgId: string, dto: CreateProjectDto): Promise<Project> => {
    const res = await apiClient.post<Project>(
      `/organizations/${orgId}/projects`,
      dto
    );
    return res.data;
  },
  update: async (
    projectId: string,
    dto: UpdateProjectDto
  ): Promise<Project> => {
    const res = await apiClient.patch<Project>(
      `/projects/${projectId}`,
      dto
    );
    return res.data;
  },
  archive: async (projectId: string): Promise<void> => {
    await apiClient.post(`/projects/${projectId}/archive`);
  },
  delete: async (projectId: string): Promise<void> => {
    await apiClient.delete(`/projects/${projectId}`);
  },
  listMembers: async (projectId: string): Promise<ProjectMember[]> => {
    const res = await apiClient.get<ProjectMember[]>(
      `/projects/${projectId}/members`
    );
    return res.data;
  },
  addMember: async (
    projectId: string,
    dto: AddProjectMemberDto
  ): Promise<ProjectMember> => {
    const res = await apiClient.post<ProjectMember>(
      `/projects/${projectId}/members`,
      dto
    );
    return res.data;
  },
  updateMemberRole: async (
    projectId: string,
    userId: string,
    dto: UpdateProjectMemberRoleDto
  ): Promise<ProjectMember> => {
    const res = await apiClient.patch<ProjectMember>(
      `/projects/${projectId}/members/${userId}`,
      dto
    );
    return res.data;
  },
  removeMember: async (projectId: string, userId: string): Promise<void> => {
    await apiClient.delete(`/projects/${projectId}/members/${userId}`);
  },
};
