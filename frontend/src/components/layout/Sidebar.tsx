import React, { useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { organizationApi } from "../../api/organization";
import { projectApi } from "../../api/project";
import type { Organization } from "../../types";

interface SidebarProps {
  isOpen: boolean;
  onClose: () => void;
}

export const Sidebar: React.FC<SidebarProps> = ({ isOpen, onClose }) => {
  const location = useLocation();
  const [selectedOrgId, setSelectedOrgId] = useState<string>("");

  // Lấy danh sách tổ chức của người dùng
  const {
    data: orgsData,
    isLoading: isOrgsLoading,
    isError: isOrgsError,
  } = useQuery({
    queryKey: ["organizations"],
    queryFn: () => organizationApi.list(0, 50),
  });

  const organizations = orgsData?.items || [];
  const currentOrg =
    organizations.find((o) => o.id === selectedOrgId) || organizations[0];

  // Đồng bộ selectedOrgId khi có danh sách orgs
  React.useEffect(() => {
    if (organizations.length > 0 && !selectedOrgId) {
      setSelectedOrgId(organizations[0]?.id || "");
    }
  }, [organizations, selectedOrgId]);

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
        className={`fixed top-0 bottom-0 left-0 z-50 w-64 bg-slate-900 text-slate-100 flex flex-col transition-transform duration-300 ease-in-out lg:translate-x-0 lg:static ${
          isOpen ? "translate-x-0" : "-translate-x-full"
        }`}
      >
        {/* Logo & Brand */}
        <div className="h-16 flex items-center justify-between px-4 border-b border-slate-800">
          <Link
            to="/"
            onClick={onClose}
            className="flex items-center gap-2 text-xl font-bold tracking-tight text-white hover:text-indigo-400 transition"
          >
            <span className="p-1.5 bg-indigo-600 rounded-lg text-white">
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
            aria-label="Đóng danh mục"
            className="p-1 rounded-md text-slate-400 hover:text-white hover:bg-slate-800 lg:hidden"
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
        <div className="p-4 border-b border-slate-800">
          <label
            htmlFor="org-select"
            className="block text-xs font-semibold text-slate-400 uppercase tracking-wider mb-2"
          >
            Tổ chức hiện tại
          </label>
          {isOrgsLoading ? (
            <div className="text-xs text-slate-400 py-1">Đang tải tổ chức...</div>
          ) : isOrgsError ? (
            <div className="text-xs text-red-400 py-1">Lỗi tải tổ chức</div>
          ) : organizations.length === 0 ? (
            <div className="text-xs text-slate-400 py-1">Chưa có tổ chức</div>
          ) : (
            <select
              id="org-select"
              value={currentOrg?.id || ""}
              onChange={(e) => setSelectedOrgId(e.target.value)}
              className="w-full bg-slate-800 text-slate-200 border border-slate-700 rounded-md px-2.5 py-1.5 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
            >
              {organizations.map((org: Organization) => (
                <option key={org.id} value={org.id}>
                  {org.name}
                </option>
              ))}
            </select>
          )}
        </div>

        {/* Navigation list */}
        <div className="flex-1 overflow-y-auto p-4 space-y-6">
          {/* Quick links */}
          <div>
            <div className="text-xs font-semibold text-slate-400 uppercase tracking-wider mb-2">
              Liên kết
            </div>
            <nav className="space-y-1">
              <Link
                to="/"
                onClick={onClose}
                className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-medium transition ${
                  location.pathname === "/"
                    ? "bg-indigo-600 text-white"
                    : "text-slate-300 hover:bg-slate-800 hover:text-white"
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
                    d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6"
                  />
                </svg>
                Trang chủ
              </Link>

              <Link
                to="/profile"
                onClick={onClose}
                className={`flex items-center gap-2.5 px-3 py-2 rounded-md text-sm font-medium transition ${
                  location.pathname === "/profile"
                    ? "bg-indigo-600 text-white"
                    : "text-slate-300 hover:bg-slate-800 hover:text-white"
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
                    d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"
                  />
                </svg>
                Hồ sơ cá nhân
              </Link>
            </nav>
          </div>

          {/* Project List */}
          <div>
            <div className="flex items-center justify-between text-xs font-semibold text-slate-400 uppercase tracking-wider mb-2">
              <span>Dự án</span>
              {currentOrg && (
                <span className="text-[10px] text-slate-500 font-normal">
                  ({projects.length})
                </span>
              )}
            </div>

            {isProjectsLoading ? (
              <div className="text-xs text-slate-500 py-2">Đang tải dự án...</div>
            ) : isProjectsError ? (
              <div className="text-xs text-red-400 py-2">Lỗi tải dự án</div>
            ) : !currentOrg ? (
              <div className="text-xs text-slate-500 py-2">Chưa chọn tổ chức</div>
            ) : projects.length === 0 ? (
              <div className="text-xs text-slate-500 py-2">Chưa có dự án nào</div>
            ) : (
              <nav className="space-y-1">
                {projects.map((project) => (
                  <Link
                    key={project.id}
                    to={`/projects/${project.id}`}
                    onClick={onClose}
                    className={`flex items-center gap-2 px-3 py-2 rounded-md text-sm transition ${
                      location.pathname === `/projects/${project.id}`
                        ? "bg-indigo-600 text-white font-medium"
                        : "text-slate-300 hover:bg-slate-800 hover:text-white"
                    }`}
                  >
                    <span className="w-2 h-2 rounded-full bg-indigo-400" />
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
