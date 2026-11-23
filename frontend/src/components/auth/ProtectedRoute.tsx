import { Navigate, useLocation } from "react-router-dom";
import { useAuthStore } from "../../store/auth";

export interface ProtectedRouteProps {
  children: React.ReactNode;
}

export default function ProtectedRoute({
  children,
}: ProtectedRouteProps) {
  const { accessToken, user, isLoading } = useAuthStore();
  const location = useLocation();

  // Đang khôi phục phiên: hiển thị màn hình chờ (tránh nhấp nháy)
  if (isLoading) {
    return null;
  }

  // Chưa đăng nhập: chuyển về /login, nhớ trang định quay lại
  if (!accessToken || !user) {
    return (
      <Navigate
        to="/login"
        state={{ from: location }}
        replace
      />
    );
  }

  return <>{children}</>;
}
