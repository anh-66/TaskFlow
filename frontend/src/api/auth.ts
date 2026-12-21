import { apiClient } from "./client";

export interface RegisterDto {
  email: string;
  password: string;
  displayName: string;
  otp: string;
}

export interface OtpSentResponse {
  message: string;
  expiresInSeconds: number;
  resendAfterSeconds: number;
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

export interface GoogleLoginExchangeDto {
  code: string;
}

const API_BASE_URL =
  import.meta.env["VITE_API_BASE_URL"] ?? "http://localhost:8080/api/v1";

export const authApi = {
  startGoogleLogin: () => {
    window.location.assign(`${API_BASE_URL.replace(/\/+$/, "")}/auth/google`);
  },
  exchangeGoogleLoginCode: async (dto: GoogleLoginExchangeDto): Promise<AuthResponse> => {
    const res = await apiClient.post<AuthResponse>("/auth/google/exchange", dto);
    return res.data;
  },
  sendRegisterOtp: async (email: string): Promise<OtpSentResponse> => {
    const res = await apiClient.post<OtpSentResponse>("/auth/register/otp", { email });
    return res.data;
  },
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
