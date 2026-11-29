import { useEffect, type ReactNode } from "react";
import { authApi } from "../../api/auth";
import { userApi } from "../../api/user";
import { useAuthStore } from "../../store/auth";

let restoration: Promise<void> | null = null;

interface AuthSessionInitializerProps {
  children: ReactNode;
}

export default function AuthSessionInitializer({
  children,
}: AuthSessionInitializerProps) {
  useEffect(() => {
    if (!useAuthStore.getState().refreshToken || restoration) {
      return;
    }

    restoration = useAuthStore.getState().restoreSession({
      refresh: async () => {
        const refreshToken = useAuthStore.getState().refreshToken;
        if (!refreshToken) {
          throw new Error("Refresh token is unavailable");
        }
        return authApi.refresh({ refreshToken });
      },
      me: userApi.getMe,
    });

    const currentRestoration = restoration;
    void currentRestoration.finally(() => {
      if (restoration === currentRestoration) {
        restoration = null;
      }
    });
  }, []);

  return children;
}
