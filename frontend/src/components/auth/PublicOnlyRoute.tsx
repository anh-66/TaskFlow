import { Navigate, useLocation } from "react-router-dom";
import { useAuthStore } from "../../store/auth";

export interface PublicOnlyRouteProps {
  children: React.ReactNode;
}

export default function PublicOnlyRoute({
  children,
}: PublicOnlyRouteProps) {
  const { accessToken, isLoading } = useAuthStore();
  const location = useLocation();

  // Đang khôi phục phiên: hiển thị màn hình chờ
  if (isLoading) {
    return null;
  }

  // Đã đăng nhập: chuyển về trang trước đó hoặc trang chủ
  if (accessToken) {
    return (
      <Navigate
        to={(location.state as { from?: string })?.from ?? "/"}
        replace
      />
    );
  }

  return <>{children}</>;
}
