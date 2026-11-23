import { create } from "zustand";

const REFRESH_TOKEN_KEY = "taskflow_refresh_token";

// Ghi chú bảo mật: accessToken giữ trong bộ nhớ (Zustand, mất khi reload);
// refreshToken giữ trong localStorage => rủi ro XSS. Sau này cân nhắc chuyển
// sang cookie httpOnly ở backend và không lưu refreshToken ở frontend.
export interface AuthState {
  accessToken: string | null;
  refreshToken: string | null;
  setAccessToken: (token: string | null) => void;
  setRefreshToken: (token: string | null) => void;
  clearAuth: () => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  refreshToken:
    typeof localStorage !== "undefined"
      ? localStorage.getItem(REFRESH_TOKEN_KEY)
      : null,
  setAccessToken: (token) => set({ accessToken: token }),
  setRefreshToken: (token) => {
    if (token) {
      localStorage.setItem(REFRESH_TOKEN_KEY, token);
    } else {
      localStorage.removeItem(REFRESH_TOKEN_KEY);
    }
    set({ refreshToken: token });
  },
  clearAuth: () => {
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    set({ accessToken: null, refreshToken: null });
  },
}));
