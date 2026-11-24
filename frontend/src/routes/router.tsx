import { createBrowserRouter } from "react-router-dom";
import AppLayout from "../components/Layout";
import ProtectedRoute from "../components/auth/ProtectedRoute";
import PublicOnlyRoute from "../components/auth/PublicOnlyRoute";
import { LoginPage } from "../pages/auth/LoginPage";
import { RegisterPage } from "../pages/auth/RegisterPage";
import { ProfilePage } from "../pages/ProfilePage";

export const router = createBrowserRouter([
  {
    path: "/",
    element: (
      <ProtectedRoute>
        <AppLayout />
      </ProtectedRoute>
    ),
    children: [
      {
        index: true,
        Component: () => (
          <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
            <h1 className="text-xl font-bold text-gray-800 mb-2">
              Trang chủ - TaskFlow
            </h1>
            <p className="text-gray-600">
              Chào mừng bạn đến với hệ thống quản lý công việc TaskFlow. Hãy chọn
              dự án hoặc tổ chức ở menu bên trái để bắt đầu.
            </p>
          </div>
        ),
      },
      {
        path: "profile",
        Component: ProfilePage,
      },
      {
        path: "projects/:projectId",
        Component: () => (
          <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
            <h1 className="text-xl font-bold text-gray-800 mb-2">Dự án</h1>
            <p className="text-gray-600">Nội dung dự án đang được phát triển.</p>
          </div>
        ),
      },
    ],
  },
  {
    path: "/login",
    element: (
      <PublicOnlyRoute>
        <LoginPage />
      </PublicOnlyRoute>
    ),
  },
  {
    path: "/register",
    element: (
      <PublicOnlyRoute>
        <RegisterPage />
      </PublicOnlyRoute>
    ),
  },
]);
