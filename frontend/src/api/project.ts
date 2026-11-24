import { apiClient } from "./client";
import type {
  Project,
  PageResponse,
  CreateProjectDto,
  UpdateProjectDto,
  ProjectStatusFilter,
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
};
