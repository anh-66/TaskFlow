import React, { useState, useEffect } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { organizationApi } from "../../api/organization";
import { projectApi } from "../../api/project";
import type { Organization } from "../../types";
import { useAuthStore } from "../../store/auth";
import { useLanguage } from "../../i18n/LanguageContext";

const SELECTED_ORG_KEY = "taskflow_selected_org_id";

interface SidebarProps {
  isOpen: boolean;
  onClose: () => void;
  onOpenCreateOrgModal?: () => void;
}

export const Sidebar: React.FC<SidebarProps> = ({
  isOpen,
  onClose,
  onOpenCreateOrgModal,
}) => {
  const location = useLocation();
  const navigate = useNavigate();
  const currentUser = useAuthStore((state) => state.user);
  const { t, text } = useLanguage();
  const params = useParams<{ orgId?: string }>();

  // Lấy danh sách tổ chức của người dùng (tất cả các trang đầu)
  const {
    data: orgsData,
    isLoading: isOrgsLoading,
    isError: isOrgsError,
  } = useQuery({
    queryKey: ["organizations"],
    queryFn: () => organizationApi.list(0, 50),
  });

  const organizations = orgsData?.content || [];

  // Xác định orgId hiện tại theo thứ tự ưu tiên: URL param -> localStorage -> org đầu tiên
  const [selectedOrgId, setSelectedOrgId] = useState<string>(() => {
    return (
      params.orgId ||
      (typeof localStorage !== "undefined"
        ? localStorage.getItem(SELECTED_ORG_KEY) || ""
        : "")
    );
  });

  // Đồng bộ khi URL param orgId thay đổi
  useEffect(() => {
    if (params.orgId && params.orgId !== selectedOrgId) {
      setSelectedOrgId(params.orgId);
      localStorage.setItem(SELECTED_ORG_KEY, params.orgId);
    }
  }, [params.orgId, selectedOrgId]);

  // Đồng bộ khi organizations được tải về và kiểm tra tính hợp lệ của selectedOrgId
  useEffect(() => {
    if (organizations.length > 0) {
      const match = organizations.find((o) => o.id === selectedOrgId);
      if (!match) {
        // Nếu selectedOrgId lưu không nằm trong danh sách, chọn cái đầu tiên
        const fallbackId = organizations[0]?.id || "";
        setSelectedOrgId(fallbackId);
        if (fallbackId) {
          localStorage.setItem(SELECTED_ORG_KEY, fallbackId);
        }
      } else {
        localStorage.setItem(SELECTED_ORG_KEY, match.id);
      }
    }
  }, [organizations, selectedOrgId]);

  const currentOrg =
    organizations.find((o) => o.id === selectedOrgId) || organizations[0];

  // Handler khi người dùng đổi tổ chức trong dropdown
  const handleOrgChange = (newOrgId: string) => {
    setSelectedOrgId(newOrgId);
    localStorage.setItem(SELECTED_ORG_KEY, newOrgId);
    // Điều hướng sang URL tương ứng với org mới nếu đang ở trong view theo org
    navigate(`/orgs/${newOrgId}`);
  };

  // Lấy danh sách projects của org đang chọn
  const {
    data: projectsData,
    isLoading: isProjectsLoading,
    isError: isProjectsError,
  } = useQuery({
    queryKey: ["projects", currentOrg?.id],
    queryFn: () => projectApi.listByOrg(currentOrg!.id, 0, 50),
    enabled: Boolean(currentOrg?.id),
  });

  const projects = projectsData?.content || [];

  return (
    <>
      {/* Mobile backdrop */}
      {isOpen && (
        <div
          className="fixed inset-0 bg-black/40 z-40 lg:hidden transition-opacity"
          onClick={onClose}
          aria-hidden="true"
        />
      )}

      {/* Sidebar container */}
      <aside
        className={`fixed top-0 bottom-0 left-0 z-50 w-64 bg-gray-950 text-gray-200 flex flex-col transition-transform duration-300 ease-in-out lg:translate-x-0 lg:static ${
          isOpen ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        {/* Logo & Brand */}
        <div className="h-16 flex items-center justify-between px-4 border-b border-gray-900">
          <Link
            to="/"
            onClick={onClose}
            className="flex items-center gap-2 text-xl font-bold tracking-tight text-white hover:text-blue-400 transition"
          >
            <span className="p-1.5 bg-blue-700 rounded-lg text-white">
              <svg
                className="w-5 h-5"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth={2}
                  d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2"
                />
              </svg>
            </span>
            TaskFlow
          </Link>
          <button
            type="button"
            onClick={onClose}
            aria-label={t("closeMenu")}
            className="p-1 rounded-md text-gray-500 hover:text-white hover:bg-gray-900 lg:hidden"
          >
            <svg
              className="w-6 h-6"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M6 18L18 6M6 6l12 12"
              />
            </svg>
          </button>
        </div>

        {/* Organization switcher */}
        <div className="p-4 border-b border-gray-900">
          <div className="flex items-center justify-between mb-2">
            <label
              htmlFor="org-select"
              className="block text-xs font-semibold text-gray-500 uppercase tracking-wider"
            >
              {t("currentOrganization")}
            </label>
            {onOpenCreateOrgModal && (
              <button
                type="button"
                onClick={onOpenCreateOrgModal}
                className="text-xs text-blue-400 hover:text-blue-300 flex items-center gap-0.5"
                title={t("createOrganization")}
              >
                <svg className="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4v16m8-8H4" />
                </svg>
                <span>{t("new")}</span>
              </button>
            )}
          </div>

          {isOrgsLoading ? (
            <div className="text-xs text-gray-500 py-1">{t("loadingOrganizations")}</div>
          ) : isOrgsError ? (
            <div className="text-xs text-red-400 py-1">{t("organizationsError")}</div>
          ) : organizations.length === 0 ? (
            <div className="flex flex-col gap-2">
              <span className="text-xs text-gray-500">{t("noOrganizations")}</span>
              <Link
                to="/organizations"
                onClick={onClose}
                className="text-xs text-blue-400 hover:underline"
              >
                {t("createFirstOrganization")}
              </Link>
            </div>
          ) : (
            <select
              id="org-select"
              value={currentOrg?.id || ""}
              onChange={(e) => handleOrgChange(e.target.value)}
              className="w-full bg-gray-900 text-gray-300 border border-gray-800 rounded-md px-2.5 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 cursor-pointer"
            >
              {organizations.map((org: Organization) => (
                <option key={org.id} value={org.id}>
                  {org.name} {org.myRole ? `(${roleLabel(org.myRole, text)})` : ""}
                </option>
              ))}
            </select>
          )}
        </div>

        {/* Navigation list */}
        <div className="flex-1 overflow-y-auto p-4 space-y-6">
          {/* Quick links */}
          <div>
            <div className="text-xs font-semibold text-gray-500 uppercase tracking-wider mb-2">
              {t("mainMenu")}
            </div>
            <nav className="space-y-1">
              <Link
                to="/"
                onClick={onClose}
                className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-medium transition ${
                  location.pathname === "/"
                    ? "bg-blue-700 text-white"
                    : "text-gray-400 hover:bg-gray-900 hover:text-white"
                }`}
              >
                <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6" />
                </svg>
                {t("home")}
              </Link>

              <Link
                to="/organizations"
                onClick={onClose}
                className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-medium transition ${
                  location.pathname === "/organizations"
                    ? "bg-blue-700 text-white"
                    : "text-gray-400 hover:bg-gray-900 hover:text-white"
                }`}
              >
                <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4" />
                </svg>
                {t("myOrganizations")}
              </Link>

              {currentOrg && (
                <Link
                  to={`/orgs/${currentOrg.id}/members`}
                  onClick={onClose}
                  className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-medium transition ${
                    location.pathname === `/orgs/${currentOrg.id}/members`
                      ? "bg-blue-700 text-white"
                      : "text-gray-400 hover:bg-gray-900 hover:text-white"
                  }`}
                >
                  <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z" />
                  </svg>
                  {t("organizationMembers")}
                </Link>
              )}

              {currentOrg && (
                <Link
                  to={`/orgs/${currentOrg.id}/projects`}
                  onClick={onClose}
                  className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-medium transition ${
                    location.pathname === `/orgs/${currentOrg.id}/projects`
                      ? "bg-blue-700 text-white"
                      : "text-gray-400 hover:bg-gray-900 hover:text-white"
                  }`}
                >
                  <svg
                    className="w-4 h-4"
                    fill="none"
                    stroke="currentColor"
                    viewBox="0 0 24 24"
                  >
                    <path
                      strokeLinecap="round"
                      strokeLinejoin="round"
                      strokeWidth={2}
                      d="M12 6V4m0 2a2 2 0 100 4m0-4a2 2 0 110 4m-6 8a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4m6 6v10m6-2a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4"
                    />
                  </svg>
                  {t("projects")}
                </Link>
              )}

              <Link
                to="/profile"
                onClick={onClose}
                className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-medium transition ${
                  location.pathname === "/profile"
                    ? "bg-blue-700 text-white"
                    : "text-gray-400 hover:bg-gray-900 hover:text-white"
                }`}
              >
                <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
                </svg>
                {t("personalProfile")}
              </Link>

              {currentUser?.platformRole === "SYSTEM_ADMIN" && (
                <Link
                  to="/admin"
                  onClick={onClose}
                  className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-semibold transition ${
                    location.pathname.startsWith("/admin")
                      ? "bg-indigo-600 text-white"
                      : "text-indigo-300 hover:bg-gray-900 hover:text-indigo-200"
                  }`}
                >
                  {t("systemAdmin")}
                </Link>
              )}
            </nav>
          </div>

          {/* Project List of current organization */}
          <div>
            <div className="flex items-center justify-between text-xs font-semibold text-gray-500 uppercase tracking-wider mb-2">
              <span>{t("projects")}</span>
              {currentOrg && (
                <span className="text-[10px] text-gray-600 font-normal">
                  ({projects.length})
                </span>
              )}
            </div>

            {isProjectsLoading ? (
              <div className="text-xs text-gray-600 py-2">{t("loadingProjects")}</div>
            ) : isProjectsError ? (
              <div className="text-xs text-red-400 py-2">{t("projectsError")}</div>
            ) : !currentOrg ? (
              <div className="text-xs text-gray-600 py-2">{t("selectOrganization")}</div>
            ) : projects.length === 0 ? (
              <div className="text-xs text-gray-600 py-2">{t("noProjects")}</div>
            ) : (
              <nav className="space-y-1">
                {projects.map((project) => (
                  <Link
                    key={project.id}
                    to={`/orgs/${currentOrg.id}/projects/${project.id}`}
                    onClick={onClose}
                    className={`flex items-center gap-2 px-3 py-2 rounded-md text-sm transition ${
                      location.pathname.includes(project.id)
                        ? "bg-blue-700 text-white font-medium"
                        : "text-gray-400 hover:bg-gray-900 hover:text-white"
                    }`}
                  >
                    <span className="w-2 h-2 rounded-full bg-blue-400" />
                    <span className="truncate">{project.name}</span>
                  </Link>
                ))}
              </nav>
            )}
          </div>
        </div>
      </aside>
    </>
  );
};

function roleLabel(role: string, text: (vietnamese: string, english: string) => string) {
  if (role === "OWNER" || role === "ORGANIZATION_OWNER") return text("Chủ sở hữu", "Owner");
  if (role === "ADMIN") return text("Quản trị viên", "Administrator");
  if (role === "MEMBER") return text("Thành viên", "Member");
  return role;
}
