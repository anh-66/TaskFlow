import { create } from "zustand";
import type { User } from "../types";

const REFRESH_TOKEN_KEY = "taskflow_refresh_token";

// Ghi chú bảo mật: accessToken giữ trong bộ nhớ (Zustand, mất khi reload);
// refreshToken giữ trong localStorage => rủi ro XSS. Sau này cân nhắc chuyển
// sang cookie httpOnly ở backend và không lưu refreshToken ở frontend.

interface RefreshResponse {
  accessToken: string;
  refreshToken: string;
}

interface MeResponse {
  user?: User;
}

export interface AuthState {
  accessToken: string | null;
  refreshToken: string | null;
  user: User | null;
  isLoading: boolean;
  setAccessToken: (token: string | null) => void;
  setRefreshToken: (token: string | null) => void;
  setUser: (user: User | null) => void;
  setSession: (params: {
    accessToken: string;
    refreshToken: string;
    user: User;
  }) => void;
  clearSession: () => void;
  setLoading: (loading: boolean) => void;
  restoreSession: (args: {
    refresh: () => Promise<RefreshResponse>;
    me: () => Promise<MeResponse | User>;
  }) => Promise<void>;
}

export const useAuthStore = create<AuthState>((set, get) => ({
  accessToken: null,
  refreshToken:
    typeof localStorage !== "undefined"
      ? localStorage.getItem(REFRESH_TOKEN_KEY)
      : null,
  user: null,
  isLoading:
    typeof localStorage !== "undefined" &&
    Boolean(localStorage.getItem(REFRESH_TOKEN_KEY)),
  setAccessToken: (token) => set({ accessToken: token }),
  setRefreshToken: (token) => {
    if (token) {
      localStorage.setItem(REFRESH_TOKEN_KEY, token);
    } else {
      localStorage.removeItem(REFRESH_TOKEN_KEY);
    }
    set({ refreshToken: token });
  },
  setUser: (user) => set({ user }),
  setSession: ({ accessToken, refreshToken, user }) => {
    localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
    set({ accessToken, refreshToken, user });
  },
  clearSession: () => {
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    set({ accessToken: null, refreshToken: null, user: null });
  },
  setLoading: (loading) => set({ isLoading: loading }),
  restoreSession: async ({ refresh, me }) => {
    set({ isLoading: true });
    try {
      if (!get().refreshToken) {
        set({ isLoading: false });
        return;
      }
      const { accessToken, refreshToken } = await refresh();
      get().setAccessToken(accessToken);
      get().setRefreshToken(refreshToken);
      const meResult = await me();
      const user = "user" in meResult && meResult.user ? meResult.user : (meResult as User);
      set({ user, isLoading: false });
    } catch {
      get().clearSession();
      set({ isLoading: false });
    }
  },
}));
