import React, { useState } from "react";
import { useParams, Link } from "react-router-dom";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../api/organization";
import { useAuthStore } from "../store/auth";
import { useUserNames } from "../hooks/useUserNames";
import { InviteMemberModal } from "../components/organization/InviteMemberModal";
import { ConfirmDialog } from "../components/common/ConfirmDialog";
import { normalizeError } from "../api/client";
import { MemberChatLauncher } from "../components/chat/MemberChatLauncher";
import type { OrganizationMember, Invitation, Organization } from "../types";

export const OrganizationMembersPage: React.FC = () => {
  const { orgId } = useParams<{ orgId: string }>();
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);

  const [isInviteModalOpen, setIsInviteModalOpen] = useState(false);
  const [memberToRemove, setMemberToRemove] = useState<OrganizationMember | null>(null);
  const [notification, setNotification] = useState<{
    type: "success" | "error";
    message: string;
  } | null>(null);

  // 1. Lấy thông tin tổ chức hiện tại để xác định vai trò của user
  const { data: orgData } = useQuery<Organization>({
    queryKey: ["organization", orgId],
    queryFn: () => organizationApi.getById(orgId!),
    enabled: Boolean(orgId),
  });

  // 2. Lấy danh sách thành viên qua GET /organizations/{id}/members
  const {
    data: membersData,
    isLoading: isMembersLoading,
    isError: isMembersError,
    error: membersError,
  } = useQuery({
    queryKey: ["orgMembers", orgId],
    queryFn: () => organizationApi.listMembers(orgId!, 0, 100),
    enabled: Boolean(orgId),
  });

  const members: OrganizationMember[] = membersData?.content || [];

  // Xác định vai trò của user hiện tại trong org này
  // Ưu tiên: từ danh sách members -> từ orgData.myRole
  const myMembership = members.find((m) => m.userId === currentUser?.id);
  const isOwnerRole = (role?: string) =>
    role === "OWNER" || role === "ORGANIZATION_OWNER";
  const isOwner =
    isOwnerRole(myMembership?.role) ||
    isOwnerRole(orgData?.myRole) ||
    isOwnerRole(orgData?.role);

  // 3. Lấy danh sách lời mời (Chỉ thực hiện nếu là Owner)
  const {
    data: invitationsData,
    isLoading: isInvitationsLoading,
  } = useQuery({
    queryKey: ["orgInvitations", orgId],
    queryFn: () => organizationApi.listInvitations(orgId!, 0, 50),
    enabled: Boolean(orgId) && Boolean(isOwner),
  });

  const invitations: Invitation[] = invitationsData?.content || [];
  const pendingInvitations = invitations.filter((i) => i.status === "PENDING");

  // 4. Gộp tra cứu tên người dùng bằng hook useUserNames
  const userIdsToLookup = members.map((m) => m.userId);
  const { getName } = useUserNames(userIdsToLookup);

  // Mutation đổi vai trò
  const updateRoleMutation = useMutation({
    mutationFn: ({ userId, role }: { userId: string; role: string }) =>
      organizationApi.updateMemberRole(orgId!, userId, { role }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["orgMembers", orgId] });
      setNotification({
        type: "success",
        message: "Cập nhật vai trò thành công!",
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setNotification({
          type: "error",
          message: "Bạn không có quyền thay đổi vai trò thành viên.",
        });
      } else if (norm.status === 409 || norm.status === 422) {
        setNotification({
          type: "error",
          message:
            norm.message || "Không thể hạ quyền Owner duy nhất của tổ chức.",
        });
      } else {
        setNotification({
          type: "error",
          message: norm.message || "Lỗi thay đổi vai trò",
        });
      }
    },
  });

  // Mutation xóa thành viên
  const removeMemberMutation = useMutation({
    mutationFn: (userId: string) => organizationApi.removeMember(orgId!, userId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["orgMembers", orgId] });
      setMemberToRemove(null);
      setNotification({
        type: "success",
        message: "Đã xóa thành viên khỏi tổ chức.",
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setNotification({
          type: "error",
          message: "Bạn không có quyền xóa thành viên này.",
        });
      } else if (norm.status === 409 || norm.status === 422) {
        setNotification({
          type: "error",
          message:
            norm.message || "Không thể xóa chủ sở hữu (Owner) cuối cùng của tổ chức.",
        });
      } else {
        setNotification({
          type: "error",
          message: norm.message || "Lỗi xóa thành viên",
        });
      }
      setMemberToRemove(null);
    },
  });

  // Mutation thu hồi lời mời
  const revokeInvitationMutation = useMutation({
    mutationFn: (invitationId: string) =>
      organizationApi.revokeInvitation(orgId!, invitationId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["orgInvitations", orgId] });
      setNotification({
        type: "success",
        message: "Đã thu hồi lời mời thành công.",
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      setNotification({
        type: "error",
        message: norm.message || "Lỗi thu hồi lời mời",
      });
    },
  });

  if (!orgId) {
    return (
      <div className="p-6 bg-white rounded-lg shadow-sm border border-gray-200">
        <p className="text-gray-600">Vui lòng chọn một tổ chức hợp lệ.</p>
      </div>
    );
  }

  return (
    <div className="max-w-6xl mx-auto space-y-6">
      {/* Top Banner / Breadcrumb & Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-white p-6 rounded-lg shadow-sm border border-gray-200">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold text-gray-500 uppercase tracking-wider mb-1">
            <Link to={`/orgs/${orgId}`} className="hover:text-indigo-600">
              {orgData?.name || "Tổ chức"}
            </Link>
            <span>/</span>
            <span>Thành viên</span>
          </div>
          <h1 className="text-2xl font-bold text-gray-900">
            Quản lý thành viên & Lời mời
          </h1>
          <p className="text-sm text-gray-500 mt-0.5">
            Xem danh sách thành viên, phân quyền và quản lý lời mời tham gia
          </p>
        </div>

        {isOwner && (
          <button
            type="button"
            onClick={() => setIsInviteModalOpen(true)}
            className="inline-flex items-center gap-2 px-4 py-2.5 bg-indigo-600 text-white font-medium text-sm rounded-md hover:bg-indigo-700 transition shadow-sm"
          >
            <svg className="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4v16m8-8H4" />
            </svg>
            Mời thành viên
          </button>
        )}
      </div>

      {/* Alert Notification */}
      {notification && (
        <div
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
            className="text-gray-400 hover:text-gray-600 font-bold ml-4"
          >
            &times;
          </button>
        </div>
      )}

      {/* DANH SÁCH THÀNH VIÊN */}
      <div className="bg-white rounded-lg shadow-sm border border-gray-200 overflow-hidden">
        <div className="px-6 py-4 border-b border-gray-200 bg-gray-50/50 flex items-center justify-between">
          <h2 className="text-base font-semibold text-gray-900">
            Thành viên hiện tại ({members.length})
          </h2>
          {!isOwner && (
            <span className="text-xs text-gray-500 bg-gray-100 px-2.5 py-1 rounded">
              Chế độ xem (Chỉ Owner mới có quyền chỉnh sửa)
            </span>
          )}
        </div>

        {isMembersLoading ? (
          <div className="p-8 text-center text-gray-500 text-sm animate-pulse">
            Đang tải danh sách thành viên...
          </div>
        ) : isMembersError ? (
          <div className="p-6 text-center text-red-600 text-sm">
            {normalizeError(membersError).message || "Không thể tải danh sách thành viên"}
          </div>
        ) : members.length === 0 ? (
          <div className="p-8 text-center text-gray-500 text-sm">
            Chưa có thành viên nào trong tổ chức.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-gray-50 text-gray-600 font-medium text-xs uppercase tracking-wider">
                <tr>
                  <th scope="col" className="px-6 py-3 text-left">
                    Tên hiển thị / Thành viên
                  </th>
                  <th scope="col" className="px-6 py-3 text-left">
                    Vai trò
                  </th>
                  <th scope="col" className="px-6 py-3 text-left">
                    Trạng thái
                  </th>
                  {isOwner && (
                    <th scope="col" className="px-6 py-3 text-right">
                      Thao tác
                    </th>
                  )}
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-200 bg-white">
                {members.map((member) => {
                  const isCurrent = member.userId === currentUser?.id;
                  const displayName = getName(member.userId);

                  return (
                    <tr key={member.userId} className="hover:bg-gray-50/70 transition">
                      <td className="px-6 py-4 whitespace-nowrap">
                        <div className="flex items-center gap-3">
                          <MemberChatLauncher
                            userId={member.userId}
                            displayName={displayName}
                          />
                          <div>
                            <div className="font-medium text-gray-900 flex items-center gap-2">
                              <span>{displayName}</span>
                              {isCurrent && (
                                <span className="text-[10px] bg-indigo-100 text-indigo-700 font-semibold px-1.5 py-0.5 rounded">
                                  Bạn
                                </span>
                              )}
                            </div>
                            <div className="text-xs text-gray-500 font-mono">
                              {member.userId}
                            </div>
                          </div>
                        </div>
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap">
                        {isOwner && !isCurrent ? (
                          <select
                            value={member.role}
                            onChange={(e) =>
                              updateRoleMutation.mutate({
                                userId: member.userId,
                                role: e.target.value,
                              })
                            }
                            disabled={updateRoleMutation.isPending}
                            className="bg-white border border-gray-300 rounded px-2.5 py-1 text-xs font-medium text-gray-700 focus:outline-none focus:ring-2 focus:ring-indigo-500 cursor-pointer"
                          >
                            <option value="MEMBER">Thành viên (Member)</option>
                            <option value="OWNER">Chủ sở hữu (Owner)</option>
                          </select>
                        ) : (
                          <span
                            className={`inline-flex px-2 py-0.5 rounded text-xs font-semibold ${
                              isOwnerRole(member.role)
                                ? "bg-purple-100 text-purple-800"
                                : member.role === "ADMIN"
                                ? "bg-blue-100 text-blue-800"
                                : "bg-gray-100 text-gray-800"
                            }`}
                          >
                            {isOwnerRole(member.role)
                              ? "Chủ sở hữu"
                              : member.role === "ADMIN"
                              ? "Quản trị viên"
                              : "Thành viên"}
                          </span>
                        )}
                      </td>

                      <td className="px-6 py-4 whitespace-nowrap">
                        <span className="inline-flex items-center gap-1.5 text-xs text-green-700 font-medium">
                          <span className="w-1.5 h-1.5 rounded-full bg-green-500" />
                          {member.status === "ACTIVE" ? "Đang hoạt động" : member.status}
                        </span>
                      </td>

                      {isOwner && (
                        <td className="px-6 py-4 whitespace-nowrap text-right text-xs">
                          {isCurrent ? (
                            <span className="text-gray-400 italic">Không thể tự xóa</span>
                          ) : (
                            <button
                              type="button"
                              onClick={() => setMemberToRemove(member)}
                              className="text-red-600 hover:text-red-800 font-medium transition"
                            >
                              Xóa khỏi tổ chức
                            </button>
                          )}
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

      {/* DANH SÁCH LỜI MỜI ĐANG CHỜ (CHỈ OWNER THẤY) */}
      {isOwner && (
        <div className="bg-white rounded-lg shadow-sm border border-gray-200 overflow-hidden">
          <div className="px-6 py-4 border-b border-gray-200 bg-gray-50/50">
            <h2 className="text-base font-semibold text-gray-900">
              Lời mời đang chờ ({pendingInvitations.length})
            </h2>
            <p className="text-xs text-gray-500 mt-0.5">
              Danh sách những người đã được mời nhưng chưa xác nhận tham gia
            </p>
          </div>

          {isInvitationsLoading ? (
            <div className="p-6 text-center text-gray-500 text-sm animate-pulse">
              Đang tải danh sách lời mời...
            </div>
          ) : pendingInvitations.length === 0 ? (
            <div className="p-6 text-center text-gray-500 text-sm">
              Không có lời mời nào đang chờ.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-gray-200 text-sm">
                <thead className="bg-gray-50 text-gray-600 font-medium text-xs uppercase tracking-wider">
                  <tr>
                    <th scope="col" className="px-6 py-3 text-left">
                      Email người nhận
                    </th>
                    <th scope="col" className="px-6 py-3 text-left">
                      Vai trò mời
                    </th>
                    <th scope="col" className="px-6 py-3 text-left">
                      Hết hạn
                    </th>
                    <th scope="col" className="px-6 py-3 text-right">
                      Thao tác
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-200 bg-white">
                  {pendingInvitations.map((inv) => (
                    <tr key={inv.id} className="hover:bg-gray-50/70 transition">
                      <td className="px-6 py-4 whitespace-nowrap font-medium text-gray-900">
                        {inv.email}
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span className="inline-flex px-2 py-0.5 rounded text-xs font-medium bg-gray-100 text-gray-800">
                          {inv.role}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap text-xs text-gray-500">
                        {new Date(inv.expiresAt).toLocaleDateString("vi-VN")}
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap text-right">
                        <button
                          type="button"
                          onClick={() => revokeInvitationMutation.mutate(inv.id)}
                          disabled={revokeInvitationMutation.isPending}
                          className="text-xs text-red-600 hover:text-red-800 font-medium transition"
                        >
                          Thu hồi
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Modal Mời thành viên */}
      <InviteMemberModal
        isOpen={isInviteModalOpen}
        orgId={orgId}
        onClose={() => setIsInviteModalOpen(false)}
      />

      {/* Confirm Dialog Xóa thành viên */}
      <ConfirmDialog
        isOpen={Boolean(memberToRemove)}
        title="Xóa thành viên"
        message={`Bạn có chắc chắn muốn xóa thành viên "${
          memberToRemove ? getName(memberToRemove.userId) : ""
        }" khỏi tổ chức? Họ sẽ mất quyền truy cập vào tất cả các dự án trong tổ chức này.`}
        confirmText="Xóa thành viên"
        cancelText="Hủy bỏ"
        isDestructive={true}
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

export default OrganizationMembersPage;
