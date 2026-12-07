import { Navigate, useLocation } from "react-router-dom";
import { useAuthStore } from "../../store/auth";

export interface PublicOnlyRouteProps {
  children: React.ReactNode;
}

export default function PublicOnlyRoute({
  children,
}: PublicOnlyRouteProps) {
  const { accessToken, isLoading, user } = useAuthStore();
  const location = useLocation();

  // Đang khôi phục phiên: hiển thị màn hình chờ
  if (isLoading) {
    return null;
  }

  // Đã đăng nhập: admin vào khu vực quản trị, user về trang trước đó hoặc trang chủ
  if (accessToken) {
    const defaultPath = user?.platformRole === "SYSTEM_ADMIN" ? "/admin" : "/";
    return (
      <Navigate
        to={(location.state as { from?: string })?.from ?? defaultPath}
        replace
      />
    );
  }

  return <>{children}</>;
}
