import { apiClient } from "./client";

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

export interface RefreshDto {
  refreshToken: string;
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
  refresh: async (dto: RefreshDto): Promise<AuthResponse> => {
    const res = await apiClient.post<AuthResponse>("/auth/refresh", dto);
    return res.data;
  },
  logout: async (dto: RefreshDto): Promise<void> => {
    await apiClient.post("/auth/logout", dto);
  },
};
