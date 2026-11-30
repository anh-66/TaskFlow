import React from "react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { projectApi } from "../api/project";
import { normalizeError } from "../api/client";
import { ProjectMembersTab } from "../components/project/ProjectMembersTab";
import { ProjectBoardTab } from "../components/project/ProjectBoardTab";
import { ProjectHistoryTab } from "../components/project/ProjectHistoryTab";
import { useUserNames } from "../hooks/useUserNames";

type ProjectTabKey = "board" | "members" | "info" | "history";

const PRIORITY_LABELS: Record<string, string> = {
  LOW: "Thấp",
  MEDIUM: "Trung bình",
  HIGH: "Cao",
  URGENT: "Khẩn cấp",
};

const PRIORITY_COLORS: Record<string, string> = {
  LOW: "bg-green-100 text-green-800 border border-green-200",
  MEDIUM: "bg-blue-100 text-blue-800 border border-blue-200",
  HIGH: "bg-orange-100 text-orange-800 border border-orange-200",
  URGENT: "bg-red-100 text-red-800 border border-red-200",
};

const STATUS_LABELS: Record<string, string> = {
  ACTIVE: "Đang hoạt động",
  ARCHIVED: "Đã lưu trữ",
  CANCELLED: "Đã hủy",
};

const ROLE_LABELS: Record<string, string> = {
  PROJECT_MANAGER: "Quản lý dự án (PM)",
  OWNER: "Chủ sở hữu",
  ADMIN: "Quản trị viên",
  MEMBER: "Thành viên",
  VIEWER: "Người xem",
};

const formatDate = (value?: string): string => {
  if (!value) return "Chưa thiết lập";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleDateString("vi-VN");
};

const parseTab = (raw: string | null): ProjectTabKey => {
  if (raw === "members" || raw === "info" || raw === "board" || raw === "history") {
    return raw;
  }
  return "board";
};

export const ProjectDetailPage: React.FC = () => {
  const { projectId, orgId: paramOrgId } = useParams<{
    projectId: string;
    orgId?: string;
  }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const activeTab = parseTab(searchParams.get("tab"));
  const taskIdFromNotification = searchParams.get("taskId");

  const handleNotificationTaskClose = () => {
    if (!searchParams.has("taskId")) return;
    const nextSearchParams = new URLSearchParams(searchParams);
    nextSearchParams.delete("taskId");
    setSearchParams(nextSearchParams, { replace: true });
  };

  const {
    data: project,
    isLoading,
    isError,
    error,
    refetch,
  } = useQuery({
    queryKey: ["project", projectId],
    queryFn: () => projectApi.getById(projectId!),
    enabled: Boolean(projectId),
  });

  const { getName } = useUserNames(project?.createdBy ? [project.createdBy] : []);

  const handleTabChange = (tab: ProjectTabKey) => {
    if (tab === "board") {
      setSearchParams({});
    } else {
      setSearchParams({ tab });
    }
  };

  if (!projectId) {
    return (
      <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
        <p className="text-gray-600">Không tìm thấy mã dự án hợp lệ.</p>
      </div>
    );
  }

  if (isLoading) {
    return (
      <div className="max-w-6xl mx-auto bg-white p-8 rounded-lg shadow-sm border border-gray-200 text-center text-gray-500 text-sm animate-pulse">
        Đang tải thông tin dự án...
      </div>
    );
  }

  if (isError || !project) {
    const norm = normalizeError(error);
    return (
      <div className="max-w-6xl mx-auto bg-white p-8 rounded-lg shadow-sm border border-red-200 text-center space-y-3">
        <h2 className="text-lg font-semibold text-red-700">
          {norm.status === 403
            ? "Bạn không có quyền truy cập dự án này"
            : norm.status === 404
            ? "Không tìm thấy dự án"
            : "Không thể tải thông tin dự án"}
        </h2>
        <p className="text-sm text-gray-600">{norm.message}</p>
        <div className="flex justify-center gap-3 pt-2">
          <button
            type="button"
            onClick={() => refetch()}
            className="px-4 py-2 text-sm font-medium text-blue-700 border border-blue-200 rounded-md hover:bg-blue-50"
          >
            Thử lại
          </button>
          <Link
            to={paramOrgId ? `/orgs/${paramOrgId}/projects` : "/organizations"}
            className="px-4 py-2 text-sm font-medium text-gray-700 bg-gray-100 rounded-md hover:bg-gray-200"
          >
            Quay lại
          </Link>
        </div>
      </div>
    );
  }

  const resolvedOrgId =
    project.organizationId || project.orgId || paramOrgId || undefined;

  return (
    <div className="max-w-6xl mx-auto space-y-6">
      {/* Header dự án */}
      <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
        <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
          <div className="space-y-1">
            {resolvedOrgId && (
              <div className="flex items-center gap-2 text-xs font-semibold text-gray-500 uppercase tracking-wider">
                <Link
                  to={`/orgs/${resolvedOrgId}/projects`}
                  className="hover:text-blue-700"
                >
                  Danh sách dự án
                </Link>
                <span>/</span>
                <span className="truncate max-w-xs">{project.name}</span>
              </div>
            )}
            <div className="flex flex-wrap items-center gap-3">
              <h1 className="text-2xl font-bold text-gray-900">
                {project.name}
              </h1>
              {project.status && (
                <span
                  className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${
                    project.status === "ACTIVE"
                      ? "bg-emerald-100 text-emerald-800"
                      : "bg-gray-100 text-gray-700"
                  }`}
                >
                  {STATUS_LABELS[project.status] || project.status}
                </span>
              )}
              {project.priority && (
                <span
                  className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${
                    PRIORITY_COLORS[project.priority] ||
                    "bg-gray-100 text-gray-700"
                  }`}
                >
                  Ưu tiên: {PRIORITY_LABELS[project.priority] || project.priority}
                </span>
              )}
            </div>
            {project.description && (
              <p className="text-sm text-gray-600 pt-1">{project.description}</p>
            )}
          </div>

          {project.myProjectRole && (
            <div className="flex-shrink-0 text-xs bg-blue-50 text-blue-800 border border-blue-200 px-3 py-1.5 rounded-md font-medium">
              Vai trò của bạn:{" "}
              {ROLE_LABELS[project.myProjectRole] || project.myProjectRole}
            </div>
          )}
        </div>

        {/* Thanh Tabs */}
        <div
          role="tablist"
          aria-label="Điều hướng dự án"
          className="mt-6 flex border-b border-gray-200 gap-6 overflow-x-auto"
        >
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "board"}
            onClick={() => handleTabChange("board")}
            className={`pb-3 text-sm font-medium border-b-2 whitespace-nowrap transition ${
              activeTab === "board"
                ? "border-blue-700 text-blue-700"
                : "border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300"
            }`}
          >
            Board
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "members"}
            onClick={() => handleTabChange("members")}
            className={`pb-3 text-sm font-medium border-b-2 whitespace-nowrap transition ${
              activeTab === "members"
                ? "border-blue-700 text-blue-700"
                : "border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300"
            }`}
          >
            Thành viên
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "info"}
            onClick={() => handleTabChange("info")}
            className={`pb-3 text-sm font-medium border-b-2 whitespace-nowrap transition ${
              activeTab === "info"
                ? "border-blue-700 text-blue-700"
                : "border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300"
            }`}
          >
            Thông tin
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "history"}
            onClick={() => handleTabChange("history")}
            className={`pb-3 text-sm font-medium border-b-2 whitespace-nowrap transition ${
              activeTab === "history"
                ? "border-blue-700 text-blue-700"
                : "border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300"
            }`}
          >
            Lịch sử
          </button>
        </div>
      </div>

      {/* Nội dung từng Tab */}
      {activeTab === "board" && (
        <div role="tabpanel" aria-label="Board">
          <ProjectBoardTab
            projectId={project.id}
            myProjectRole={project.myProjectRole}
            organizationId={resolvedOrgId}
            initialTaskId={taskIdFromNotification}
            onTaskClose={handleNotificationTaskClose}
          />
        </div>
      )}

      {activeTab === "members" && (
        <div role="tabpanel" aria-label="Thành viên">
          <ProjectMembersTab
            project={project}
            organizationId={resolvedOrgId}
          />
        </div>
      )}

      {activeTab === "history" && (
        <div role="tabpanel" aria-label="Lịch sử">
          <ProjectHistoryTab projectId={project.id} />
        </div>
      )}

      {activeTab === "info" && (
        <div
          role="tabpanel"
          aria-label="Thông tin"
          className="bg-white p-6 rounded-lg shadow-sm border border-gray-200"
        >
          <h2 className="text-lg font-semibold text-gray-900 mb-4">
            Thông tin chi tiết dự án
          </h2>
          <dl className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-4 text-sm">
            <div>
              <dt className="text-gray-500 font-medium">Tên dự án</dt>
              <dd className="mt-1 text-gray-900">{project.name}</dd>
            </div>
            <div>
              <dt className="text-gray-500 font-medium">Trạng thái</dt>
              <dd className="mt-1 text-gray-900">
                {project.status
                  ? STATUS_LABELS[project.status] || project.status
                  : "—"}
              </dd>
            </div>
            <div>
              <dt className="text-gray-500 font-medium">Độ ưu tiên</dt>
              <dd className="mt-1 text-gray-900">
                {project.priority
                  ? PRIORITY_LABELS[project.priority] || project.priority
                  : "—"}
              </dd>
            </div>
            <div>
              <dt className="text-gray-500 font-medium">Người tạo</dt>
              <dd className="mt-1 text-gray-900">
                {project.createdBy ? getName(project.createdBy) : "—"}
              </dd>
            </div>
            <div>
              <dt className="text-gray-500 font-medium">Ngày bắt đầu</dt>
              <dd className="mt-1 text-gray-900">
                {formatDate(project.startDate)}
              </dd>
            </div>
            <div>
              <dt className="text-gray-500 font-medium">Ngày kết thúc</dt>
              <dd className="mt-1 text-gray-900">
                {formatDate(project.endDate)}
              </dd>
            </div>
            <div className="sm:col-span-2">
              <dt className="text-gray-500 font-medium">Mô tả</dt>
              <dd className="mt-1 text-gray-900 whitespace-pre-line">
                {project.description || "Không có mô tả."}
              </dd>
            </div>
          </dl>
        </div>
      )}
    </div>
  );
};
