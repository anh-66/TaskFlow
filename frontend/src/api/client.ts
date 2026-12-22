import axios, { InternalAxiosRequestConfig } from "axios";
import { useAuthStore } from "../store/auth";

const API_BASE_URL =
  import.meta.env["VITE_API_BASE_URL"] ?? "http://localhost:8080/api/v1";

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

// ---------- Types ----------

export interface ApiError {
  status: number;
  message: string;
  fieldErrors?: Record<string, string>;
}

// ---------- Request interceptor: gắn Bearer token từ auth store ----------
apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = useAuthStore.getState().accessToken;
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// ---------- Error normalization ----------
export function normalizeError(error: unknown): ApiError {
  if (
    typeof error === "object" &&
    error !== null &&
    "status" in error &&
    "message" in error &&
    typeof (error as ApiError).status === "number" &&
    typeof (error as ApiError).message === "string" &&
    !axios.isAxiosError(error)
  ) {
    return error as ApiError;
  }
  if (axios.isAxiosError(error)) {
    const response = error.response;
    return {
      status: response?.status ?? 500,
      message:
        response?.data?.message ??
        error.message ??
        "Lỗi không xác định",
      fieldErrors: response?.data?.fieldErrors,
    };
  }
  return {
    status: 0,
    message:
      error instanceof Error ? error.message : String(error ?? "Lỗi không xác định"),
  };
}

// ---------- Response interceptor: 401 single-flight refresh ----------
type RetryConfig = InternalAxiosRequestConfig & {
  _retry?: boolean;
};

let isRefreshing = false;
const failedQueue: Array<{
  resolve: (token: string | null) => void;
  reject: (error: unknown) => void;
}> = [];

const processQueue = (error: unknown | null, token: string | null) => {
  failedQueue.forEach((prom) => {
    if (error) prom.reject(error);
    else prom.resolve(token);
  });
  failedQueue.length = 0;
};

const isAuthEndpoint = (url: string | undefined) => {
  if (!url) return false;
  return (
    url.includes("/auth/login") ||
    url.includes("/auth/register") ||
    url.includes("/auth/forgot-password") ||
    url.includes("/auth/refresh") ||
    url.includes("/auth/google/exchange")
  );
};

const isPublicAuthEndpoint = (url: string | undefined) => {
  if (!url) return false;
  return (
    url.includes("/auth/login") ||
    url.includes("/auth/register") ||
    url.includes("/auth/forgot-password") ||
    url.includes("/auth/google/exchange")
  );
};

apiClient.interceptors.response.use(
  (res) => res,
  async (error) => {
    const originalRequest = error.config as RetryConfig;

    // Chỉ xử lý 401 cho request không phải auth và chưa từng retry
    if (
      error.response?.status === 401 &&
      !originalRequest._retry &&
      !isAuthEndpoint(originalRequest.url)
    ) {
      originalRequest._retry = true;

      // Single-flight: chỉ gọi refresh một lần, các request khác xếp hàng
      if (!isRefreshing) {
        isRefreshing = true;
        const refreshToken = useAuthStore.getState().refreshToken;
        apiClient
          .post<{ accessToken: string; refreshToken: string }>("/auth/refresh", {
            refreshToken,
          })
          .then((res) => {
            const newToken = res.data.accessToken;
            useAuthStore.getState().setAccessToken(newToken);
            useAuthStore.getState().setRefreshToken(res.data.refreshToken);
            processQueue(null, newToken);
          })
          .catch((err) => {
            useAuthStore.getState().clearSession();
            window.location.href = "/login";
            processQueue(err, null);
          })
          .finally(() => {
            isRefreshing = false;
          });
      }

      return new Promise((resolve, reject) => {
        failedQueue.push({
          resolve: (token) => {
            if (token) {
              originalRequest.headers.Authorization = `Bearer ${token}`;
              resolve(apiClient(originalRequest));
            } else {
              reject(error);
            }
          },
          reject,
        });
      });
    }

    // 401 từ chính endpoint auth/refresh hoặc refresh thất bại => xóa phiên
    // Không tự động reload/chuyển về /login đối với các endpoint xác thực công khai
    if (error.response?.status === 401 && !isPublicAuthEndpoint(originalRequest?.url)) {
      useAuthStore.getState().clearSession();
      window.location.href = "/login";
    }

    return Promise.reject(normalizeError(error));
  }
);
