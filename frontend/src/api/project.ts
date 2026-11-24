import { apiClient } from "./client";
import type { Project, PageResponse } from "../types";

export const projectApi = {
  listByOrg: async (orgId: string, page = 0, size = 50): Promise<PageResponse<Project>> => {
    const res = await apiClient.get<PageResponse<Project>>(
      `/organizations/${orgId}/projects`,
      { params: { page, size } }
    );
    return res.data;
  },
};
