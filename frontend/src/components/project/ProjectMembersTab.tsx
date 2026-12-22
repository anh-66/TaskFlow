import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { projectApi } from "../../api/project";
import { organizationApi } from "../../api/organization";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { useUserNames } from "../../hooks/useUserNames";
import { ConfirmDialog } from "../common/ConfirmDialog";
import { MemberChatLauncher } from "../chat/MemberChatLauncher";
import { AddProjectMemberModal } from "./AddProjectMemberModal";
import type { Organization, Project, ProjectMember, ProjectRole } from "../../types";
import { useLanguage } from "../../i18n/LanguageContext";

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
  PROJECT_MANAGER: "bg-blue-100 text-blue-900 border border-blue-200",
  MEMBER: "bg-emerald-100 text-emerald-800 border border-emerald-200",
  VIEWER: "bg-gray-100 text-gray-700 border border-gray-200",
};

const EDITABLE_ROLES: ProjectRole[] = ["PROJECT_MANAGER", "MEMBER", "VIEWER"];

export const ProjectMembersTab: React.FC<ProjectMembersTabProps> = ({
  project,
  organizationId,
}) => {
  const { language, text } = useLanguage();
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
        message: text("Cập nhật vai trò thành viên thành công.", "Member role updated."),
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setNotification({
          type: "error",
          message: text("Bạn không có quyền thay đổi vai trò thành viên dự án.", "You cannot change project member roles."),
        });
      } else if (norm.status === 409) {
        queryClient.invalidateQueries({ queryKey: ["projectMembers", project.id] });
        setNotification({
          type: "error",
          message:
            language === "vi" ? norm.message || "Xung đột dữ liệu thành viên. Danh sách đã được tải lại." : "Member data changed. The list has been refreshed.",
        });
      } else if (norm.status === 422) {
        setNotification({
          type: "error",
          message:
            language === "vi" ? norm.message || "Không thể hạ quyền Quản lý dự án (PM) cuối cùng." : "The project's last project manager cannot be demoted.",
        });
      } else {
        setNotification({
          type: "error",
          message: language === "vi" ? norm.message || "Không thể cập nhật vai trò thành viên." : "Could not update the member role.",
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
        message: text("Đã xóa thành viên khỏi dự án.", "Member removed from the project."),
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      setMemberToRemove(null);
      if (norm.status === 403) {
        setNotification({
          type: "error",
          message: text("Bạn không có quyền xóa thành viên khỏi dự án.", "You cannot remove project members."),
        });
      } else if (norm.status === 409) {
        queryClient.invalidateQueries({ queryKey: ["projectMembers", project.id] });
        setNotification({
          type: "error",
          message:
            language === "vi" ? norm.message || "Dữ liệu thành viên đã thay đổi. Danh sách đã được tải lại." : "Member data changed. The list has been refreshed.",
        });
      } else if (norm.status === 422) {
        setNotification({
          type: "error",
          message:
            language === "vi" ? norm.message || "Không thể xóa Quản lý dự án (PM) cuối cùng khỏi dự án." : "The project's last project manager cannot be removed.",
        });
      } else {
        setNotification({
          type: "error",
          message: language === "vi" ? norm.message || "Không thể xóa thành viên khỏi dự án." : "Could not remove the member from the project.",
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
            {text("Thành viên dự án", "Project members")} ({members.length})
          </h2>
          <p className="text-sm text-gray-500">
            {text("Quản lý danh sách thành viên tham gia và phân quyền trong dự án.", "Manage project members and their roles.")}
          </p>
        </div>

        {canManageMembers && (
          <button
            type="button"
            onClick={() => setIsAddModalOpen(true)}
            className="inline-flex items-center justify-center gap-2 rounded-md bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 transition shadow-sm"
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
            {text("Thêm thành viên", "Add member")}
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
            aria-label={text("Đóng thông báo", "Dismiss notification")}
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
            {text("Chế độ xem — Chỉ Quản lý dự án (PM) hoặc Owner tổ chức mới có quyền chỉnh sửa thành viên.", "View only — only project managers or organization owners can manage members.")}
          </div>
        )}

        {isMembersLoading ? (
          <div className="p-8 text-center text-sm text-gray-500 animate-pulse">
            {text("Đang tải danh sách thành viên dự án...", "Loading project members...")}
          </div>
        ) : isMembersError ? (
          <div className="p-6 text-center space-y-2">
            <p className="text-sm text-red-600">
              {language === "vi" ? normalizeError(membersError).message || "Không thể tải danh sách thành viên dự án." : "Could not load project members."}
            </p>
            <button
              type="button"
              onClick={() => refetchMembers()}
              className="inline-flex items-center px-3 py-1.5 text-xs font-medium text-blue-700 border border-blue-200 rounded-md hover:bg-blue-50"
            >
              {text("Thử lại", "Try again")}
            </button>
          </div>
        ) : members.length === 0 ? (
          <div className="p-8 text-center text-sm text-gray-500">
            {text("Dự án chưa có thành viên nào.", "This project has no members yet.")}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-gray-50 text-gray-600 font-medium text-xs uppercase tracking-wider">
                <tr>
                  <th scope="col" className="px-6 py-3 text-left">
                    {text("Thành viên", "Member")}
                  </th>
                  <th scope="col" className="px-6 py-3 text-left">
                    {text("Vai trò", "Role")}
                  </th>
                  <th scope="col" className="px-6 py-3 text-left">
                    {text("Ngày tham gia", "Joined")}
                  </th>
                  {canManageMembers && (
                    <th scope="col" className="px-6 py-3 text-right">
                      {text("Thao tác", "Actions")}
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
                          <MemberChatLauncher
                            userId={member.userId}
                            displayName={displayName}
                          />
                          <div>
                            <div className="font-medium text-gray-900">
                              {displayName}
                              {isMe && (
                                <span className="ml-2 text-xs font-normal text-blue-700">
                                  ({text("Bạn", "You")})
                                </span>
                              )}
                            </div>
                          </div>
                        </div>
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap">
                        {canManageMembers ? (
                          <select
                            aria-label={`${text("Vai trò của", "Role for")} ${displayName}`}
                            value={member.role}
                            disabled={updateRoleMutation.isPending}
                            onChange={(e) =>
                              updateRoleMutation.mutate({
                                userId: member.userId,
                                role: e.target.value as ProjectRole,
                              })
                            }
                            className="rounded-md border border-gray-300 bg-white px-2.5 py-1.5 text-xs font-medium text-gray-800 focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600 disabled:opacity-50"
                          >
                            {EDITABLE_ROLES.map((r) => (
                              <option key={r} value={r}>
                                {text(PROJECT_ROLE_LABELS[r], ({ PROJECT_MANAGER: "Project manager (PM)", MEMBER: "Member", VIEWER: "Viewer" } as Record<string, string>)[r])}
                              </option>
                            ))}
                          </select>
                        ) : (
                          <span
                            className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${roleBadgeClass}`}
                          >
                            {text(PROJECT_ROLE_LABELS[member.role] || member.role, ({ PROJECT_MANAGER: "Project manager (PM)", MEMBER: "Member", VIEWER: "Viewer" } as Record<string, string>)[member.role] || member.role)}
                          </span>
                        )}
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap text-gray-500">
                        {member.joinedAt ? new Date(member.joinedAt).toLocaleDateString(language === "vi" ? "vi-VN" : "en-US") : "—"}
                      </td>

                      {canManageMembers && (
                        <td className="px-6 py-4 whitespace-nowrap text-right">
                          <button
                            type="button"
                            onClick={() => setMemberToRemove(member)}
                            disabled={removeMemberMutation.isPending}
                            className="text-red-600 hover:text-red-800 text-xs font-medium px-2.5 py-1 rounded hover:bg-red-50 transition disabled:opacity-50"
                          >
                            {text("Xóa", "Remove")}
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
        title={text("Xóa thành viên khỏi dự án", "Remove project member")}
        message={
          memberToRemove
            ? text(`Bạn có chắc chắn muốn xóa ${getName(memberToRemove.userId)} khỏi dự án "${project.name}"?`, `Remove ${getName(memberToRemove.userId)} from project "${project.name}"?`)
            : ""
        }
        confirmText={text("Xóa thành viên", "Remove member")}
        cancelText={text("Hủy bỏ", "Cancel")}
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
