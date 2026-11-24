import { apiClient } from "./client";
import type {
  Organization,
  OrganizationPageResponse,
  CreateOrganizationDto,
} from "../types";

export const organizationApi = {
  list: async (page = 0, size = 10): Promise<OrganizationPageResponse> => {
    const res = await apiClient.get<OrganizationPageResponse>("/organizations", {
      params: { page, size },
    });
    return res.data;
  },
  getById: async (id: string): Promise<Organization> => {
    const res = await apiClient.get<Organization>(`/organizations/${id}`);
    return res.data;
  },
  create: async (dto: CreateOrganizationDto): Promise<Organization> => {
    const res = await apiClient.post<Organization>("/organizations", dto);
    return res.data;
  },
};

