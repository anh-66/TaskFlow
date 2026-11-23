import { useAuthStore } from "../store/auth";
import { authApi, type RegisterDto, type LoginDto } from "../api/auth";
import { normalizeError } from "../api/client";
import { useNavigate } from "react-router-dom";

export const useAuth = () => {
  const navigate = useNavigate();
  const { setSession, clearSession } = useAuthStore();

  const register = async (dto: RegisterDto) => {
    try {
      const res = await authApi.register(dto);
      await authApi.login({ email: dto.email, password: dto.password });
      return { success: true };
    } catch (err: any) {
      return { success: false, error: normalizeError(err) };
    }
  };

  const login = async (dto: LoginDto) => {
    try {
      const res = await authApi.login(dto);
      const { accessToken, refreshToken, expiresIn } = res;
      const { user } = await authApi.me();
      setSession({ accessToken, refreshToken, user });
      navigate("/");
      return { success: true };
    } catch (err: any) {
      return { success: false, error: normalizeError(err) };
    }
  };

  const logout = () => {
    clearSession();
    navigate("/login", { replace: true });
  };

  return { register, login, logout };
};