import { useNavigate, useLocation } from "react-router-dom";
import { useAuthStore } from "../store/auth";
import { authApi, type RegisterDto, type LoginDto } from "../api/auth";
import { userApi } from "../api/user";
import { normalizeError } from "../api/client";

export const useAuth = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const { setSession, clearSession, refreshToken } = useAuthStore();

  const register = async (dto: RegisterDto) => {
    try {
      await authApi.register(dto);
      return { success: true };
    } catch (err: unknown) {
      return { success: false, error: normalizeError(err) };
    }
  };

  const login = async (dto: LoginDto) => {
    try {
      const res = await authApi.login(dto);
      const { accessToken, refreshToken } = res;
      useAuthStore.getState().setAccessToken(accessToken);
      const user = await userApi.getMe();
      setSession({ accessToken, refreshToken, user });
      const from = (location.state as { from?: { pathname?: string } })?.from?.pathname || "/";
      navigate(from, { replace: true });
      return { success: true };
    } catch (err: unknown) {
      return { success: false, error: normalizeError(err) };
    }
  };

  const logout = async () => {
    try {
      const token = refreshToken || localStorage.getItem("taskflow_refresh_token");
      if (token) {
        await authApi.logout({ refreshToken: token });
      }
    } catch {
      // Bỏ qua lỗi logout phía server, vẫn xóa phiên client
    } finally {
      clearSession();
      navigate("/login", { replace: true });
    }
  };

  return { register, login, logout };
};
