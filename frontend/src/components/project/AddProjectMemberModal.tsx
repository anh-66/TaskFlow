import React, { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../../api/organization";
import { projectApi } from "../../api/project";
import { normalizeError } from "../../api/client";
import { useUserNames } from "../../hooks/useUserNames";
import type { OrganizationMember, ProjectMember, ProjectRole } from "../../types";

const addProjectMemberSchema = z.object({
  userId: z.string().min(1, "Vui lòng chọn một thành viên"),
  role: z.enum(["PROJECT_MANAGER", "MEMBER", "VIEWER"]),
});

type AddProjectMemberFormValues = z.infer<typeof addProjectMemberSchema>;

interface AddProjectMemberModalProps {
  isOpen: boolean;
  projectId: string;
  organizationId?: string;
  existingMembers: ProjectMember[];
  onClose: () => void;
  onSuccess?: (message: string) => void;
}

const ROLE_OPTIONS: { value: ProjectRole; label: string }[] = [
  { value: "MEMBER", label: "Thành viên (Member)" },
  { value: "PROJECT_MANAGER", label: "Quản lý dự án (PM)" },
  { value: "VIEWER", label: "Người xem (Viewer)" },
];

export const AddProjectMemberModal: React.FC<AddProjectMemberModalProps> = ({
  isOpen,
  projectId,
  organizationId,
  existingMembers,
  onClose,
  onSuccess,
}) => {
  const queryClient = useQueryClient();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<AddProjectMemberFormValues>({
    resolver: zodResolver(addProjectMemberSchema),
    defaultValues: {
      userId: "",
      role: "MEMBER",
    },
  });

  useEffect(() => {
    if (isOpen) {
      setServerError(null);
      reset({ userId: "", role: "MEMBER" });
    }
  }, [isOpen, reset]);

  // Lấy danh sách thành viên Organization để chọn
  const {
    data: orgMembersData,
    isLoading: isOrgMembersLoading,
    isError: isOrgMembersError,
    error: orgMembersError,
    refetch: refetchOrgMembers,
  } = useQuery({
    queryKey: ["orgMembers", organizationId],
    queryFn: () => organizationApi.listMembers(organizationId!, 0, 100),
    enabled: isOpen && Boolean(organizationId),
  });

  const orgMembers: OrganizationMember[] = (orgMembersData?.content || []).filter(
    (m) => m.status === "ACTIVE" || !m.status
  );

  const existingActiveIds = new Set(
    existingMembers
      .filter((m) => m.status !== "REMOVED")
      .map((m) => m.userId)
  );

  const availableOrgMembers = orgMembers.filter(
    (m) => !existingActiveIds.has(m.userId)
  );

  const { getName } = useUserNames(orgMembers.map((m) => m.userId));

  const addMemberMutation = useMutation({
    mutationFn: (values: AddProjectMemberFormValues) =>
      projectApi.addMember(projectId, {
        userId: values.userId,
        role: values.role,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["projectMembers", projectId] });
      onSuccess?.("Đã thêm thành viên vào dự án thành công.");
      onClose();
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setServerError("Bạn không có quyền thêm thành viên vào dự án này.");
      } else if (norm.status === 409) {
        setServerError(
          norm.message || "Người dùng này đã là thành viên của dự án."
        );
        queryClient.invalidateQueries({ queryKey: ["projectMembers", projectId] });
      } else if (norm.status === 422) {
        setServerError(
          norm.message ||
            "Người dùng không phải là thành viên hoạt động của tổ chức."
        );
      } else {
        setServerError(norm.message || "Không thể thêm thành viên vào dự án.");
      }
    },
  });

  if (!isOpen) return null;

  const onSubmit = (values: AddProjectMemberFormValues) => {
    setServerError(null);
    addMemberMutation.mutate(values);
  };

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      <div
        className="fixed inset-0 bg-black/50 transition-opacity"
        onClick={() => !addMemberMutation.isPending && onClose()}
        aria-hidden="true"
      />

      <div className="flex min-h-full items-center justify-center p-4">
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="add-project-member-title"
          className="relative z-10 w-full max-w-md rounded-lg bg-white p-6 shadow-xl"
        >
          <div className="flex items-center justify-between border-b border-gray-200 pb-3">
            <h3
              id="add-project-member-title"
              className="text-lg font-semibold text-gray-900"
            >
              Thêm thành viên dự án
            </h3>
            <button
              type="button"
              onClick={onClose}
              disabled={addMemberMutation.isPending}
              aria-label="Đóng"
              className="text-gray-400 hover:text-gray-600 text-xl leading-none disabled:opacity-50"
            >
              &times;
            </button>
          </div>

          <form onSubmit={handleSubmit(onSubmit)} className="mt-4 space-y-4">
            {serverError && (
              <div
                role="alert"
                className="rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-700"
              >
                {serverError}
              </div>
            )}

            {!organizationId ? (
              <div className="rounded-md border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800">
                Không xác định được tổ chức của dự án để tải danh sách thành viên.
              </div>
            ) : isOrgMembersLoading ? (
              <div className="py-4 text-center text-sm text-gray-500 animate-pulse">
                Đang tải danh sách thành viên tổ chức...
              </div>
            ) : isOrgMembersError ? (
              <div className="rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-700 space-y-2">
                <p>
                  {normalizeError(orgMembersError).message ||
                    "Không thể tải danh sách thành viên tổ chức."}
                </p>
                <button
                  type="button"
                  onClick={() => refetchOrgMembers()}
                  className="text-xs font-medium underline hover:text-red-900"
                >
                  Thử lại
                </button>
              </div>
            ) : availableOrgMembers.length === 0 ? (
              <div className="rounded-md border border-gray-200 bg-gray-50 p-4 text-center text-sm text-gray-600">
                Tất cả thành viên hoạt động của tổ chức đã tham gia dự án này.
              </div>
            ) : (
              <>
                <div>
                  <label
                    htmlFor="project-member-user"
                    className="block text-sm font-medium text-gray-700 mb-1"
                  >
                    Thành viên tổ chức <span className="text-red-500">*</span>
                  </label>
                  <select
                    id="project-member-user"
                    {...register("userId")}
                    className="w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  >
                    <option value="">-- Chọn thành viên --</option>
                    {availableOrgMembers.map((member) => (
                      <option key={member.userId} value={member.userId}>
                        {getName(member.userId)} ({member.role})
                      </option>
                    ))}
                  </select>
                  {errors.userId && (
                    <p className="mt-1 text-xs text-red-600">
                      {errors.userId.message}
                    </p>
                  )}
                </div>

                <div>
                  <label
                    htmlFor="project-member-role"
                    className="block text-sm font-medium text-gray-700 mb-1"
                  >
                    Vai trò trong dự án
                  </label>
                  <select
                    id="project-member-role"
                    {...register("role")}
                    className="w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
                  >
                    {ROLE_OPTIONS.map((opt) => (
                      <option key={opt.value} value={opt.value}>
                        {opt.label}
                      </option>
                    ))}
                  </select>
                  {errors.role && (
                    <p className="mt-1 text-xs text-red-600">
                      {errors.role.message}
                    </p>
                  )}
                </div>
              </>
            )}

            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={onClose}
                disabled={addMemberMutation.isPending}
                className="rounded-md border border-gray-300 bg-white px-4 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                Hủy
              </button>
              <button
                type="submit"
                disabled={
                  addMemberMutation.isPending ||
                  !organizationId ||
                  isOrgMembersLoading ||
                  availableOrgMembers.length === 0
                }
                className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                {addMemberMutation.isPending && (
                  <svg
                    className="h-4 w-4 animate-spin text-white"
                    fill="none"
                    viewBox="0 0 24 24"
                  >
                    <circle
                      className="opacity-25"
                      cx="12"
                      cy="12"
                      r="10"
                      stroke="currentColor"
                      strokeWidth="4"
                    />
                    <path
                      className="opacity-75"
                      fill="currentColor"
                      d="M4 12a8 8 0 018-8v8H4z"
                    />
                  </svg>
                )}
                Thêm thành viên
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
