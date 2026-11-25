import { apiClient } from "./client";
import type { User, LookupUser } from "../types";

export interface BackendUserResponse {
  id: string;
  email: string;
  fullName: string;
  active: boolean;
  createdAt: string;
}

export interface UpdateProfileDto {
  displayName?: string;
  fullName?: string;
}

export const userApi = {
  getMe: async (): Promise<User> => {
    const res = await apiClient.get<BackendUserResponse>("/users/me");
    return {
      id: res.data.id,
      email: res.data.email,
      displayName: res.data.fullName || "",
      active: res.data.active,
      createdAt: res.data.createdAt,
    };
  },
  updateProfile: async (dto: UpdateProfileDto): Promise<User> => {
    const payload = {
      fullName: dto.fullName ?? dto.displayName ?? "",
    };
    const res = await apiClient.put<BackendUserResponse>("/users/me", payload);
    return {
      id: res.data.id,
      email: res.data.email,
      displayName: res.data.fullName || "",
      active: res.data.active,
      createdAt: res.data.createdAt,
    };
  },
  lookupUsers: async (ids: string[]): Promise<LookupUser[]> => {
    if (!ids || ids.length === 0) return [];
    const res = await apiClient.post<LookupUser[] | { users: LookupUser[] }>(
      "/users/lookup",
      { ids }
    );
    if (Array.isArray(res.data)) {
      return res.data;
    }
    return res.data.users || [];
  },
};
