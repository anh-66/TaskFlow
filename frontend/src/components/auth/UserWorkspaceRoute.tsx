import type { ReactNode } from "react";
import { Navigate } from "react-router-dom";
import { useAuthStore } from "../../store/auth";

interface UserWorkspaceRouteProps {
  children: ReactNode;
}

export default function UserWorkspaceRoute({ children }: UserWorkspaceRouteProps) {
  const platformRole = useAuthStore((state) => state.user?.platformRole);

  if (platformRole === "SYSTEM_ADMIN") {
    return <Navigate to="/admin" replace />;
  }

  return <>{children}</>;
}
