import { createBrowserRouter } from "react-router-dom";
import AppLayout from "../components/Layout";
import ProtectedRoute from "../components/auth/ProtectedRoute";
import PublicOnlyRoute from "../components/auth/PublicOnlyRoute";
import { LoginPage } from "../pages/auth/LoginPage";
import { RegisterPage } from "../pages/auth/RegisterPage";
import { ProfilePage } from "../pages/ProfilePage";
import { OrganizationsPage } from "../pages/OrganizationsPage";
import { OrganizationMembersPage } from "../pages/OrganizationMembersPage";
import { InvitationPage } from "../pages/InvitationPage";
import { ProjectsPage } from "../pages/ProjectsPage";
import { ProjectDetailPage } from "../pages/ProjectDetailPage";
import { HomePage } from "../pages/HomePage";

import ErrorPage403 from "../components/common/ErrorPage403";
import ErrorPage404 from "../components/common/ErrorPage404";
import ErrorPage503 from "../components/common/ErrorPage503";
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
        Component: HomePage,
      },
      {
        path: "organizations",
        Component: OrganizationsPage,
      },
      {
        path: "orgs/:orgId",
        Component: () => (
          <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
            <h1 className="text-xl font-bold text-gray-800 mb-2">
              Không gian làm việc tổ chức
            </h1>
            <p className="text-gray-600">
              Chọn một dự án từ danh sách ở thanh bên trái hoặc tạo dự án mới để quản lý công việc.
            </p>
          </div>
        ),
      },
      {
        path: "orgs/:orgId/members",
        Component: OrganizationMembersPage,
      },
      {
        path: "orgs/:orgId/projects",
        Component: ProjectsPage,
      },
      {
        path: "projects/:projectId",
        Component: ProjectDetailPage,
      },
      {
        path: "orgs/:orgId/projects/:projectId",
        Component: ProjectDetailPage,
      },
      {
        path: "profile",
        Component: ProfilePage,
      },
      {
        path: "403",
        Component: ErrorPage403,
      },
      {
        path: "404",
        Component: ErrorPage404,
      },
      {
        path: "503",
        Component: ErrorPage503,
      },
      {
        path: "*",
        Component: ErrorPage404,
      },
      {
        path: "404",
        Component: ErrorPage404,
      },
      {
        path: "503",
        Component: ErrorPage503,
      },
      {
        path: "*",
        Component: ErrorPage404,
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
  {
    path: "/invitations/:token",
    element: (
      <ProtectedRoute>
        <InvitationPage />
      </ProtectedRoute>
    ),
  },
]);

