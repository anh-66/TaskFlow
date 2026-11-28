import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { projectApi } from "../../api/project";
import { organizationApi } from "../../api/organization";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { useUserNames } from "../../hooks/useUserNames";
import { ConfirmDialog } from "../common/ConfirmDialog";
import { AddProjectMemberModal } from "./AddProjectMemberModal";
import type { Organization, Project, ProjectMember, ProjectRole } from "../../types";

interface ProjectMembersTabProps {
  project: Project;
  organizationId?: string;
}

const PROJECT_ROLE_LABELS: Record<string, string> = {
  PROJECT_MANAGER: "Quản lý dự án (PM)",
  MEMBER: "Thành viên",
  VIEWER: "Người xem",
};

const PROJECT_ROLE_BADGES: Record<string, string> = {
  PROJECT_MANAGER: "bg-indigo-100 text-indigo-800 border border-indigo-200",
  MEMBER: "bg-emerald-100 text-emerald-800 border border-emerald-200",
  VIEWER: "bg-gray-100 text-gray-700 border border-gray-200",
};

const EDITABLE_ROLES: ProjectRole[] = ["PROJECT_MANAGER", "MEMBER", "VIEWER"];

const formatDate = (value?: string): string => {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleDateString("vi-VN");
};

export const ProjectMembersTab: React.FC<ProjectMembersTabProps> = ({
  project,
  organizationId,
}) => {
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);

  const [isAddModalOpen, setIsAddModalOpen] = useState(false);
  const [memberToRemove, setMemberToRemove] = useState<ProjectMember | null>(null);
  const [notification, setNotification] = useState<{
    type: "success" | "error";
    message: string;
  } | null>(null);

  // 1. Lấy danh sách thành viên project
  const {
    data: membersData,
    isLoading: isMembersLoading,
    isError: isMembersError,
    error: membersError,
    refetch: refetchMembers,
  } = useQuery({
    queryKey: ["projectMembers", project.id],
    queryFn: () => projectApi.listMembers(project.id),
    enabled: Boolean(project.id),
  });

  const members: ProjectMember[] = (membersData || []).filter(
    (m) => m.status !== "REMOVED"
  );

  // 2. Lấy thông tin Organization để biết user có phải Org OWNER không
  const { data: orgData } = useQuery<Organization>({
    queryKey: ["organization", organizationId],
    queryFn: () => organizationApi.getById(organizationId!),
    enabled: Boolean(organizationId),
  });

  // 3. Tra cứu tên hiển thị qua POST /users/lookup
  const { getName } = useUserNames(members.map((m) => m.userId));

  // Quyền UI (backend vẫn kiểm tra thực tế): PM của project hoặc Owner của organization
  const myMembership = members.find((m) => m.userId === currentUser?.id);
  const isProjectManager =
    project.myProjectRole === "PROJECT_MANAGER" ||
    myMembership?.role === "PROJECT_MANAGER";
  const isOrgOwner =
    orgData?.myRole === "OWNER" ||
    orgData?.myRole === "ORGANIZATION_OWNER" ||
    orgData?.role === "OWNER" ||
    orgData?.role === "ORGANIZATION_OWNER";
  const canManageMembers = Boolean(isProjectManager || isOrgOwner);

  // Mutation đổi role
  const updateRoleMutation = useMutation({
    mutationFn: ({ userId, role }: { userId: string; role: ProjectRole }) =>
      projectApi.updateMemberRole(project.id, userId, { role }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["projectMembers", project.id] });
      queryClient.invalidateQueries({ queryKey: ["project", project.id] });
      setNotification({
        type: "success",
        message: "Cập nhật vai trò thành viên thành công.",
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setNotification({
          type: "error",
          message: "Bạn không có quyền thay đổi vai trò thành viên dự án.",
        });
      } else if (norm.status === 409) {
        queryClient.invalidateQueries({ queryKey: ["projectMembers", project.id] });
        setNotification({
          type: "error",
          message:
            norm.message ||
            "Xung đột dữ liệu thành viên. Danh sách đã được tải lại.",
        });
      } else if (norm.status === 422) {
        setNotification({
          type: "error",
          message:
            norm.message ||
            "Không thể hạ quyền Quản lý dự án (PM) cuối cùng.",
        });
      } else {
        setNotification({
          type: "error",
          message: norm.message || "Không thể cập nhật vai trò thành viên.",
        });
      }
    },
  });

  // Mutation xóa thành viên
  const removeMemberMutation = useMutation({
    mutationFn: (userId: string) => projectApi.removeMember(project.id, userId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["projectMembers", project.id] });
      queryClient.invalidateQueries({ queryKey: ["project", project.id] });
      setMemberToRemove(null);
      setNotification({
        type: "success",
        message: "Đã xóa thành viên khỏi dự án.",
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      setMemberToRemove(null);
      if (norm.status === 403) {
        setNotification({
          type: "error",
          message: "Bạn không có quyền xóa thành viên khỏi dự án.",
        });
      } else if (norm.status === 409) {
        queryClient.invalidateQueries({ queryKey: ["projectMembers", project.id] });
        setNotification({
          type: "error",
          message:
            norm.message ||
            "Dữ liệu thành viên đã thay đổi. Danh sách đã được tải lại.",
        });
      } else if (norm.status === 422) {
        setNotification({
          type: "error",
          message:
            norm.message ||
            "Không thể xóa Quản lý dự án (PM) cuối cùng khỏi dự án.",
        });
      } else {
        setNotification({
          type: "error",
          message: norm.message || "Không thể xóa thành viên khỏi dự án.",
        });
      }
    },
  });

  return (
    <div className="space-y-4">
      {/* Header của tab */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 bg-white p-5 rounded-lg border border-gray-200 shadow-sm">
        <div>
          <h2 className="text-lg font-semibold text-gray-900">
            Thành viên dự án ({members.length})
          </h2>
          <p className="text-sm text-gray-500">
            Quản lý danh sách thành viên tham gia và phân quyền trong dự án.
          </p>
        </div>

        {canManageMembers && (
          <button
            type="button"
            onClick={() => setIsAddModalOpen(true)}
            className="inline-flex items-center justify-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 transition shadow-sm"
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
                d="M12 4v16m8-8H4"
              />
            </svg>
            Thêm thành viên
          </button>
        )}
      </div>

      {/* Thông báo kết quả / lỗi */}
      {notification && (
        <div
          role="alert"
          className={`p-4 rounded-md border flex items-center justify-between text-sm ${
            notification.type === "success"
              ? "bg-green-50 border-green-200 text-green-700"
              : "bg-red-50 border-red-200 text-red-700"
          }`}
        >
          <span>{notification.message}</span>
          <button
            type="button"
            onClick={() => setNotification(null)}
            aria-label="Đóng thông báo"
            className="text-gray-400 hover:text-gray-600 font-bold ml-4"
          >
            &times;
          </button>
        </div>
      )}

      {/* Bảng danh sách thành viên */}
      <div className="bg-white rounded-lg border border-gray-200 shadow-sm overflow-hidden">
        {!canManageMembers && !isMembersLoading && (
          <div className="px-6 py-2.5 bg-gray-50 border-b border-gray-200 text-xs text-gray-500">
            Chế độ xem — Chỉ Quản lý dự án (PM) hoặc Owner tổ chức mới có quyền chỉnh sửa thành viên.
          </div>
        )}

        {isMembersLoading ? (
          <div className="p-8 text-center text-sm text-gray-500 animate-pulse">
            Đang tải danh sách thành viên dự án...
          </div>
        ) : isMembersError ? (
          <div className="p-6 text-center space-y-2">
            <p className="text-sm text-red-600">
              {normalizeError(membersError).message ||
                "Không thể tải danh sách thành viên dự án."}
            </p>
            <button
              type="button"
              onClick={() => refetchMembers()}
              className="inline-flex items-center px-3 py-1.5 text-xs font-medium text-indigo-600 border border-indigo-200 rounded-md hover:bg-indigo-50"
            >
              Thử lại
            </button>
          </div>
        ) : members.length === 0 ? (
          <div className="p-8 text-center text-sm text-gray-500">
            Dự án chưa có thành viên nào.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-gray-50 text-gray-600 font-medium text-xs uppercase tracking-wider">
                <tr>
                  <th scope="col" className="px-6 py-3 text-left">
                    Thành viên
                  </th>
                  <th scope="col" className="px-6 py-3 text-left">
                    Vai trò
                  </th>
                  <th scope="col" className="px-6 py-3 text-left">
                    Ngày tham gia
                  </th>
                  {canManageMembers && (
                    <th scope="col" className="px-6 py-3 text-right">
                      Thao tác
                    </th>
                  )}
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-200 bg-white">
                {members.map((member) => {
                  const displayName = getName(member.userId);
                  const isMe = member.userId === currentUser?.id;
                  const roleBadgeClass =
                    PROJECT_ROLE_BADGES[member.role] ||
                    "bg-gray-100 text-gray-700 border border-gray-200";

                  return (
                    <tr key={member.userId} className="hover:bg-gray-50">
                      <td className="px-6 py-4 whitespace-nowrap">
                        <div className="flex items-center gap-3">
                          <div className="h-8 w-8 rounded-full bg-indigo-100 text-indigo-700 flex items-center justify-center font-semibold text-xs flex-shrink-0">
                            {displayName.charAt(0).toUpperCase()}
                          </div>
                          <div>
                            <div className="font-medium text-gray-900">
                              {displayName}
                              {isMe && (
                                <span className="ml-2 text-xs font-normal text-indigo-600">
                                  (Bạn)
                                </span>
                              )}
                            </div>
                          </div>
                        </div>
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap">
                        {canManageMembers ? (
                          <select
                            aria-label={`Vai trò của ${displayName}`}
                            value={member.role}
                            disabled={updateRoleMutation.isPending}
                            onChange={(e) =>
                              updateRoleMutation.mutate({
                                userId: member.userId,
                                role: e.target.value as ProjectRole,
                              })
                            }
                            className="rounded-md border border-gray-300 bg-white px-2.5 py-1.5 text-xs font-medium text-gray-800 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 disabled:opacity-50"
                          >
                            {EDITABLE_ROLES.map((r) => (
                              <option key={r} value={r}>
                                {PROJECT_ROLE_LABELS[r]}
                              </option>
                            ))}
                          </select>
                        ) : (
                          <span
                            className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${roleBadgeClass}`}
                          >
                            {PROJECT_ROLE_LABELS[member.role] || member.role}
                          </span>
                        )}
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap text-gray-500">
                        {formatDate(member.joinedAt)}
                      </td>

                      {canManageMembers && (
                        <td className="px-6 py-4 whitespace-nowrap text-right">
                          <button
                            type="button"
                            onClick={() => setMemberToRemove(member)}
                            disabled={removeMemberMutation.isPending}
                            className="text-red-600 hover:text-red-800 text-xs font-medium px-2.5 py-1 rounded hover:bg-red-50 transition disabled:opacity-50"
                          >
                            Xóa
                          </button>
                        </td>
                      )}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Modal thêm thành viên */}
      <AddProjectMemberModal
        isOpen={isAddModalOpen}
        projectId={project.id}
        organizationId={organizationId}
        existingMembers={members}
        onClose={() => setIsAddModalOpen(false)}
        onSuccess={(msg) => setNotification({ type: "success", message: msg })}
      />

      {/* Dialog xác nhận xóa thành viên */}
      <ConfirmDialog
        isOpen={Boolean(memberToRemove)}
        title="Xóa thành viên khỏi dự án"
        message={
          memberToRemove
            ? `Bạn có chắc chắn muốn xóa ${getName(memberToRemove.userId)} khỏi dự án "${project.name}"?`
            : ""
        }
        confirmText="Xóa thành viên"
        isDestructive
        isLoading={removeMemberMutation.isPending}
        onConfirm={() => {
          if (memberToRemove) {
            removeMemberMutation.mutate(memberToRemove.userId);
          }
        }}
        onCancel={() => setMemberToRemove(null)}
      />
    </div>
  );
};
