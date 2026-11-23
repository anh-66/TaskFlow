import { apiClient } from "./client";
import type { User } from "../store/auth";

export interface RegisterDto {
  email: string;
  password: string;
  displayName: string;
}

export interface LoginDto {
  email: string;
  password: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
}

export interface MeResponse {
  user: User;
}

export const authApi = {
  register: async (dto: RegisterDto): Promise<AuthResponse> => {
    const res = await apiClient.post<AuthResponse>("/auth/register", dto);
    return res.data;
  },
  login: async (dto: LoginDto): Promise<AuthResponse> => {
    const res = await apiClient.post<AuthResponse>("/auth/login", dto);
    return res.data;
  },
  me: async (): Promise<MeResponse> => {
    const res = await apiClient.get<MeResponse>("/users/me");
    return res.data;
  },
};
