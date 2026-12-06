import React, { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../api/organization";
import { projectApi } from "../api/project";
import { normalizeError } from "../api/client";
import { useAuthStore } from "../store/auth";
import toast from "react-hot-toast";

const ROLE_LABELS: Record<string, string> = {
  OWNER: "Chủ sở hữu",
  ORGANIZATION_OWNER: "Chủ sở hữu",
  ADMIN: "Quản trị viên",
  MEMBER: "Thành viên",
  PROJECT_MANAGER: "Quản lý dự án (PM)",
};

const STATUS_LABELS: Record<string, string> = {
  ACTIVE: "Đang hoạt động",
  ARCHIVED: "Đã lưu trữ",
  CANCELLED: "Đã hủy",
};

const formatDate = (value?: string): string => {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleDateString("vi-VN");
};

export const OrganizationDetailPage: React.FC = () => {
  const { orgId } = useParams<{ orgId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);

  const [isDeleteModalOpen, setIsDeleteModalOpen] = useState(false);
  const [confirmPassword, setConfirmPassword] = useState("");
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const {
    data: organization,
    isLoading: isOrgLoading,
    isError: isOrgError,
    error: orgError,
    refetch: refetchOrg,
  } = useQuery({
    queryKey: ["organization", orgId],
    queryFn: () => organizationApi.getById(orgId!),
    enabled: Boolean(orgId),
  });

  const { data: membersPage } = useQuery({
    queryKey: ["orgMembers", orgId],
    queryFn: () => organizationApi.listMembers(orgId!, 0, 100),
    enabled: Boolean(orgId),
  });

  const {
    data: projectsPage,
    isLoading: isProjectsLoading,
  } = useQuery({
    queryKey: ["projects", orgId, 0, 100, "ALL"],
    queryFn: () => projectApi.listByOrg(orgId!, 0, 100, "ALL"),
    enabled: Boolean(orgId),
  });

  const myOrgMember = (membersPage?.content || []).find(
    (m) => m.userId === currentUser?.id
  );
  const isOrgOwner =
    myOrgMember?.role === "OWNER" ||
    myOrgMember?.role === "ORGANIZATION_OWNER" ||
    organization?.myRole === "OWNER" ||
    organization?.role === "OWNER" ||
    (Boolean(currentUser?.id) && organization?.createdBy === currentUser?.id);

  // Chỉ hiển thị các dự án thuộc tổ chức mà user hiện tại trực tiếp tham gia
  const joinedProjects = (projectsPage?.content || []).filter((project) =>
    Boolean(project.myProjectRole)
  );

  const deleteMutation = useMutation({
    mutationFn: (password: string) => organizationApi.delete(orgId!, password),
    onSuccess: () => {
      toast.success("Đã xóa tổ chức thành công.");
      queryClient.invalidateQueries({ queryKey: ["organizations"] });
      setIsDeleteModalOpen(false);
      navigate("/organizations", { replace: true });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      setDeleteError(norm.message || "Không thể xóa tổ chức. Vui lòng thử lại.");
    },
  });

  const handleDeleteSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setDeleteError(null);
    if (!confirmPassword.trim()) {
      setDeleteError("Vui lòng nhập mật khẩu tài khoản để xác nhận.");
      return;
    }
    deleteMutation.mutate(confirmPassword);
  };

  if (!orgId) {
    return (
      <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200">
        <p className="text-gray-600">Không tìm thấy mã tổ chức hợp lệ.</p>
      </div>
    );
  }

  if (isOrgLoading) {
    return (
      <div className="max-w-5xl mx-auto bg-white p-8 rounded-lg shadow-sm border border-gray-200 text-center text-sm text-gray-500 animate-pulse">
        Đang tải thông tin tổ chức...
      </div>
    );
  }

  if (isOrgError || !organization) {
    const norm = normalizeError(orgError);
    return (
      <div className="max-w-5xl mx-auto bg-white p-8 rounded-lg shadow-sm border border-red-200 text-center space-y-3">
        <h2 className="text-lg font-semibold text-red-700">
          {norm.status === 403
            ? "Bạn không có quyền truy cập tổ chức này"
            : "Không thể tải thông tin tổ chức"}
        </h2>
        <p className="text-sm text-gray-600">{norm.message}</p>
        <div className="flex justify-center gap-3 pt-2">
          <button
            type="button"
            onClick={() => refetchOrg()}
            className="px-4 py-2 text-sm font-medium text-blue-700 border border-blue-200 rounded-md hover:bg-blue-50"
          >
            Thử lại
          </button>
          <Link
            to="/organizations"
            className="px-4 py-2 text-sm font-medium text-gray-700 bg-gray-100 rounded-md hover:bg-gray-200"
          >
            Quay lại
          </Link>
        </div>
      </div>
    );
  }

  const resolvedOrgRole =
    myOrgMember?.role || organization.myRole || organization.role || "MEMBER";

  return (
    <div className="max-w-5xl mx-auto space-y-6">
      {/* Thông tin tổ chức */}
      <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200 space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
          <div className="space-y-1">
            <div className="flex items-center gap-2 text-xs font-semibold text-gray-500 uppercase tracking-wider">
              <Link to="/organizations" className="hover:text-blue-700">
                Tổ chức của tôi
              </Link>
              <span>/</span>
              <span className="truncate max-w-xs">{organization.name}</span>
            </div>
            <div className="flex flex-wrap items-center gap-3">
              <h1 className="text-2xl font-bold text-gray-900">
                {organization.name}
              </h1>
              {organization.status && (
                <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium bg-emerald-100 text-emerald-800">
                  {STATUS_LABELS[organization.status] || organization.status}
                </span>
              )}
              <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium bg-blue-50 text-blue-800 border border-blue-200">
                Vai trò: {ROLE_LABELS[resolvedOrgRole] || resolvedOrgRole}
              </span>
            </div>
            {organization.description && (
              <p className="text-sm text-gray-600 pt-1">
                {organization.description}
              </p>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2.5 shrink-0">
            <Link
              to={`/orgs/${orgId}/members`}
              className="px-3.5 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 transition"
            >
              Thành viên ({membersPage?.totalElements ?? membersPage?.content?.length ?? 0})
            </Link>
            <Link
              to={`/orgs/${orgId}/projects`}
              className="px-3.5 py-2 text-sm font-medium text-blue-700 bg-blue-50 border border-blue-200 rounded-md hover:bg-blue-100 transition"
            >
              Quản lý dự án
            </Link>
            {isOrgOwner && (
              <button
                type="button"
                onClick={() => {
                  setConfirmPassword("");
                  setDeleteError(null);
                  setIsDeleteModalOpen(true);
                }}
                className="px-3.5 py-2 text-sm font-medium text-white bg-red-600 rounded-md hover:bg-red-700 transition shadow-sm"
              >
                Xóa tổ chức
              </button>
            )}
          </div>
        </div>

        <dl className="grid grid-cols-1 sm:grid-cols-3 gap-4 pt-4 border-t border-gray-100 text-sm">
          <div>
            <dt className="text-gray-500 font-medium">Slug</dt>
            <dd className="mt-0.5 text-gray-900">@{organization.slug}</dd>
          </div>
          <div>
            <dt className="text-gray-500 font-medium">Ngày tạo</dt>
            <dd className="mt-0.5 text-gray-900">
              {formatDate(organization.createdAt)}
            </dd>
          </div>
          <div>
            <dt className="text-gray-500 font-medium">Cập nhật gần nhất</dt>
            <dd className="mt-0.5 text-gray-900">
              {formatDate(organization.updatedAt)}
            </dd>
          </div>
        </dl>
      </div>

      {/* Danh sách dự án user tham gia */}
      <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200 space-y-4">
        <div>
          <h2 className="text-lg font-semibold text-gray-900">
            Dự án bạn tham gia ({joinedProjects.length})
          </h2>
          <p className="text-sm text-gray-500">
            Chỉ hiển thị các dự án trong tổ chức mà bạn là thành viên tham gia. Nhấn vào tên dự án để mở không gian làm việc.
          </p>
        </div>

        {isProjectsLoading ? (
          <div className="py-6 text-center text-sm text-gray-500 animate-pulse">
            Đang tải danh sách dự án...
          </div>
        ) : joinedProjects.length === 0 ? (
          <div className="py-8 text-center text-sm text-gray-500 border border-dashed border-gray-200 rounded-lg">
            Bạn chưa tham gia dự án nào trong tổ chức này.
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {joinedProjects.map((project) => (
              <Link
                key={project.id}
                to={`/orgs/${orgId}/projects/${project.id}`}
                className="block rounded-lg border border-gray-200 p-4 hover:border-blue-400 hover:bg-blue-50/30 transition group"
              >
                <div className="flex items-start justify-between gap-2">
                  <h3 className="text-base font-semibold text-gray-900 group-hover:text-blue-700 transition">
                    {project.name}
                  </h3>
                  <span className="shrink-0 rounded px-2 py-0.5 text-xs font-medium bg-gray-100 text-gray-700">
                    {ROLE_LABELS[project.myProjectRole || "MEMBER"] ||
                      project.myProjectRole}
                  </span>
                </div>
                <p className="mt-1.5 text-sm text-gray-600 line-clamp-2">
                  {project.description || "Không có mô tả"}
                </p>
                <div className="mt-3 flex items-center justify-between text-xs text-gray-500">
                  <span>
                    Trạng thái:{" "}
                    {STATUS_LABELS[project.status || "ACTIVE"] || project.status}
                  </span>
                  <span className="font-medium text-blue-700">
                    Mở dự án →
                  </span>
                </div>
              </Link>
            ))}
          </div>
        )}
      </div>

      {/* Modal xác nhận xóa tổ chức bằng mật khẩu */}
      {isDeleteModalOpen && (
        <div className="fixed inset-0 z-50 overflow-y-auto">
          <div
            className="fixed inset-0 bg-black/50 transition-opacity"
            onClick={() => !deleteMutation.isPending && setIsDeleteModalOpen(false)}
            aria-hidden="true"
          />
          <div className="flex min-h-full items-center justify-center p-4">
            <div
              role="dialog"
              aria-modal="true"
              aria-labelledby="delete-org-title"
              className="relative w-full max-w-md rounded-lg bg-white p-6 shadow-xl space-y-4"
            >
              <div className="flex items-start gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-red-100 text-red-600">
                  <svg
                    className="h-5 w-5"
                    fill="none"
                    stroke="currentColor"
                    viewBox="0 0 24 24"
                  >
                    <path
                      strokeLinecap="round"
                      strokeLinejoin="round"
                      strokeWidth={2}
                      d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z"
                    />
                  </svg>
                </div>
                <div>
                  <h3
                    id="delete-org-title"
                    className="text-lg font-semibold text-gray-900"
                  >
                    Xác nhận xóa tổ chức
                  </h3>
                  <p className="mt-1 text-sm text-gray-600">
                    Bạn sắp xóa vĩnh viễn tổ chức{" "}
                    <strong>{organization.name}</strong>. Hành động này không thể
                    hoàn tác.
                  </p>
                </div>
              </div>

              <form onSubmit={handleDeleteSubmit} className="space-y-4">
                <div>
                  <label
                    htmlFor="delete-org-password"
                    className="block text-sm font-medium text-gray-700 mb-1"
                  >
                    Nhập mật khẩu tài khoản để xác nhận{" "}
                    <span className="text-red-500">*</span>
                  </label>
                  <input
                    id="delete-org-password"
                    type="password"
                    autoComplete="current-password"
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
                    placeholder="Nhập mật khẩu của bạn..."
                    disabled={deleteMutation.isPending}
                    className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm focus:border-red-600 focus:outline-none focus:ring-1 focus:ring-red-600"
                  />
                </div>

                {deleteError && (
                  <p className="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                    {deleteError}
                  </p>
                )}

                <div className="flex justify-end gap-3 pt-2 border-t border-gray-100">
                  <button
                    type="button"
                    onClick={() => setIsDeleteModalOpen(false)}
                    disabled={deleteMutation.isPending}
                    className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50"
                  >
                    Hủy bỏ
                  </button>
                  <button
                    type="submit"
                    disabled={deleteMutation.isPending}
                    className="px-4 py-2 text-sm font-medium text-white bg-red-600 rounded-md hover:bg-red-700 disabled:opacity-50"
                  >
                    {deleteMutation.isPending
                      ? "Đang xóa..."
                      : "Xác nhận xóa tổ chức"}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default OrganizationDetailPage;
