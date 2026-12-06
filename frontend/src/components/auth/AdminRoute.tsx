import type { ReactNode } from "react";
import { useAuthStore } from "../../store/auth";
import ErrorPage403 from "../common/ErrorPage403";

interface AdminRouteProps {
  children: ReactNode;
}

export default function AdminRoute({ children }: AdminRouteProps) {
  const platformRole = useAuthStore((state) => state.user?.platformRole);
  return platformRole === "SYSTEM_ADMIN" ? <>{children}</> : <ErrorPage403 />;
}
