import { apiClient } from "./client";
import type { OtpSentResponse } from "./auth";
import type { User, LookupUser } from "../types";

export interface BackendUserResponse {
  id: string;
  email: string;
  fullName: string;
  platformRole: "USER" | "SYSTEM_ADMIN";
  active: boolean;
  createdAt: string;
  avatarUrl?: string | null;
}

export interface UpdateProfileDto {
  displayName?: string;
  fullName?: string;
}

export interface ChangePasswordDto {
  currentPassword: string;
  newPassword: string;
  otp: string;
}

export const userApi = {
  getMe: async (): Promise<User> => {
    const res = await apiClient.get<BackendUserResponse>("/users/me");
    return {
      id: res.data.id,
      email: res.data.email,
      displayName: res.data.fullName || "",
      platformRole: res.data.platformRole,
      active: res.data.active,
      createdAt: res.data.createdAt,
      avatarUrl: res.data.avatarUrl || undefined,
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
      platformRole: res.data.platformRole,
      active: res.data.active,
      createdAt: res.data.createdAt,
      avatarUrl: res.data.avatarUrl || undefined,
    };
  },
  uploadAvatar: async (file: File): Promise<User> => {
    const formData = new FormData();
    formData.append("avatar", file);
    const res = await apiClient.post<BackendUserResponse>("/users/me/avatar", formData, {
      headers: { "Content-Type": "multipart/form-data" },
    });
    return {
      id: res.data.id,
      email: res.data.email,
      displayName: res.data.fullName || "",
      platformRole: res.data.platformRole,
      active: res.data.active,
      createdAt: res.data.createdAt,
      avatarUrl: res.data.avatarUrl || undefined,
    };
  },
  removeAvatar: async (): Promise<User> => {
    const res = await apiClient.delete<BackendUserResponse>("/users/me/avatar");
    return {
      id: res.data.id,
      email: res.data.email,
      displayName: res.data.fullName || "",
      platformRole: res.data.platformRole,
      active: res.data.active,
      createdAt: res.data.createdAt,
      avatarUrl: res.data.avatarUrl || undefined,
    };
  },
  sendPasswordOtp: async (): Promise<OtpSentResponse> => {
    const res = await apiClient.post<OtpSentResponse>("/users/me/password/otp");
    return res.data;
  },
  changePassword: async (dto: ChangePasswordDto): Promise<void> => {
    await apiClient.put("/users/me/password", dto);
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
