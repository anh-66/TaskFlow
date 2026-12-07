import { createBrowserRouter } from "react-router-dom";
import { lazy, Suspense } from "react";
import AppLayout from "../components/Layout";
import ProtectedRoute from "../components/auth/ProtectedRoute";
import PublicOnlyRoute from "../components/auth/PublicOnlyRoute";
import { LoginPage } from "../pages/auth/LoginPage";
import { RegisterPage } from "../pages/auth/RegisterPage";
import { ProfilePage } from "../pages/ProfilePage";
import { OrganizationsPage } from "../pages/OrganizationsPage";
import { OrganizationDetailPage } from "../pages/OrganizationDetailPage";
import { OrganizationMembersPage } from "../pages/OrganizationMembersPage";
import { InvitationPage } from "../pages/InvitationPage";
import { ProjectsPage } from "../pages/ProjectsPage";
import { ProjectDetailPage } from "../pages/ProjectDetailPage";
import { HomePage } from "../pages/HomePage";

import ErrorPage403 from "../components/common/ErrorPage403";
import ErrorPage404 from "../components/common/ErrorPage404";
import ErrorPage503 from "../components/common/ErrorPage503";
import AdminRoute from "../components/auth/AdminRoute";
import UserWorkspaceRoute from "../components/auth/UserWorkspaceRoute";

const AdminLayout = lazy(() => import("../admin/AdminLayout"));
const AdminOverviewPage = lazy(() => import("../admin/pages/AdminOverviewPage"));
const AdminUsersPage = lazy(() => import("../admin/pages/AdminUsersPage"));
const AdminReportsPage = lazy(() => import("../admin/pages/AdminReportsPage"));
const AdminReportDetailPage = lazy(() => import("../admin/pages/AdminReportDetailPage"));
const AdminAuditLogsPage = lazy(() => import("../admin/pages/AdminAuditLogsPage"));
const ReportsPage = lazy(() => import("../pages/ReportsPage"));
const ReportDetailPage = lazy(() => import("../pages/ReportDetailPage"));

const RouteLoading = () => (
  <div className="p-8 text-sm text-gray-500" role="status">Đang tải trang...</div>
);

export const router = createBrowserRouter([
  {
    path: "/",
    element: (
      <ProtectedRoute>
        <UserWorkspaceRoute>
          <AppLayout />
        </UserWorkspaceRoute>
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
        Component: OrganizationDetailPage,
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
        path: "reports",
        element: (
          <Suspense fallback={<RouteLoading />}>
            <ReportsPage />
          </Suspense>
        ),
      },
      {
        path: "reports/:reportId",
        element: (
          <Suspense fallback={<RouteLoading />}>
            <ReportDetailPage />
          </Suspense>
        ),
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
    path: "/admin",
    element: (
      <ProtectedRoute>
        <AdminRoute>
          <Suspense fallback={<RouteLoading />}>
            <AdminLayout />
          </Suspense>
        </AdminRoute>
      </ProtectedRoute>
    ),
    children: [
      { index: true, element: <Suspense fallback={<RouteLoading />}><AdminOverviewPage /></Suspense> },
      { path: "users", element: <Suspense fallback={<RouteLoading />}><AdminUsersPage /></Suspense> },
      { path: "reports", element: <Suspense fallback={<RouteLoading />}><AdminReportsPage /></Suspense> },
      { path: "reports/:reportId", element: <Suspense fallback={<RouteLoading />}><AdminReportDetailPage /></Suspense> },
      { path: "audit-logs", element: <Suspense fallback={<RouteLoading />}><AdminAuditLogsPage /></Suspense> },
      { path: "profile", Component: ProfilePage },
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
        <UserWorkspaceRoute>
          <InvitationPage />
        </UserWorkspaceRoute>
      </ProtectedRoute>
    ),
  },
]);

