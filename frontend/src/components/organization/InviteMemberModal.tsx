import React, { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../../api/organization";
import { normalizeError } from "../../api/client";

const inviteSchema = z.object({
  email: z.string().email("Địa chỉ email không hợp lệ"),
  role: z.enum(["ADMIN", "MEMBER"], {
    errorMap: () => ({ message: "Vui lòng chọn vai trò hợp lệ" }),
  }),
});

type InviteFormValues = z.infer<typeof inviteSchema>;

interface InviteMemberModalProps {
  isOpen: boolean;
  orgId: string;
  onClose: () => void;
}

export const InviteMemberModal: React.FC<InviteMemberModalProps> = ({
  isOpen,
  orgId,
  onClose,
}) => {
  const queryClient = useQueryClient();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [invitationLink, setInvitationLink] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<InviteFormValues>({
    resolver: zodResolver(inviteSchema),
    defaultValues: {
      email: "",
      role: "MEMBER",
    },
  });

  const inviteMutation = useMutation({
    mutationFn: (values: InviteFormValues) =>
      organizationApi.inviteMember(orgId, {
        email: values.email.trim(),
        role: values.role,
      }),
    onSuccess: (data) => {
      // Invalidate danh sách lời mời
      queryClient.invalidateQueries({ queryKey: ["orgInvitations", orgId] });
      // Lấy token và tạo link gửi thủ công (MVP)
      const token = data.token;
      const fullUrl = `${window.location.origin}/invitations/${token}`;
      setInvitationLink(fullUrl);
      reset();
      setErrorMessage(null);
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setErrorMessage("Bạn không có quyền mời thành viên vào tổ chức này.");
      } else if (norm.status === 409) {
        setErrorMessage("Thành viên hoặc lời mời cho email này đã tồn tại.");
      } else {
        setErrorMessage(norm.message || "Gửi lời mời thất bại");
      }
    },
  });

  if (!isOpen) return null;

  const handleClose = () => {
    if (!inviteMutation.isPending) {
      reset();
      setErrorMessage(null);
      setInvitationLink(null);
      setCopied(false);
      onClose();
    }
  };

  const handleCopyLink = async () => {
    if (invitationLink) {
      await navigator.clipboard.writeText(invitationLink);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  };

  const onSubmit = (data: InviteFormValues) => {
    setErrorMessage(null);
    setInvitationLink(null);
    inviteMutation.mutate(data);
  };

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      {/* Backdrop */}
      <div
        className="fixed inset-0 bg-black/50 transition-opacity"
        onClick={handleClose}
        aria-hidden="true"
      />

      <div className="flex min-h-full items-center justify-center p-4 text-center">
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="invite-modal-title"
          className="w-full max-w-lg transform overflow-hidden rounded-lg bg-white p-6 text-left shadow-xl transition-all relative z-10"
        >
          {/* Header */}
          <div className="flex items-center justify-between pb-3 border-b border-gray-100">
            <h3
              id="invite-modal-title"
              className="text-lg font-semibold text-gray-900"
            >
              Mời thành viên mới
            </h3>
            <button
              type="button"
              onClick={handleClose}
              disabled={inviteMutation.isPending}
              aria-label="Đóng"
              className="rounded-md text-gray-400 hover:text-gray-500 focus:outline-none"
            >
              <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
          </div>

          {/* Success MVP Token Alert */}
          {invitationLink ? (
            <div className="mt-4 p-4 bg-green-50 border border-green-200 rounded-md">
              <div className="flex items-center gap-2 text-green-800 font-semibold mb-1">
                <svg className="w-5 h-5 text-green-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M5 13l4 4L19 7" />
                </svg>
                <span>Tạo lời mời thành công!</span>
              </div>
              <p className="text-xs text-green-700 mb-3">
                Do hệ thống đang trong giai đoạn MVP chưa kích hoạt dịch vụ email, vui lòng sao chép liên kết dưới đây và gửi thủ công cho người nhận:
              </p>
              <div className="flex items-center gap-2">
                <input
                  type="text"
                  readOnly
                  value={invitationLink}
                  className="w-full px-2.5 py-1.5 text-xs bg-white border border-green-300 rounded font-mono text-gray-700 select-all"
                />
                <button
                  type="button"
                  onClick={handleCopyLink}
                  className="px-3 py-1.5 bg-green-600 hover:bg-green-700 text-white text-xs font-medium rounded transition flex-shrink-0"
                >
                  {copied ? "Đã sao chép!" : "Sao chép"}
                </button>
              </div>

              <div className="mt-4 flex justify-end">
                <button
                  type="button"
                  onClick={handleClose}
                  className="px-4 py-1.5 bg-white border border-gray-300 text-sm font-medium text-gray-700 rounded hover:bg-gray-50 transition"
                >
                  Hoàn tất
                </button>
              </div>
            </div>
          ) : (
            <form onSubmit={handleSubmit(onSubmit)} noValidate className="mt-4 space-y-4">
              {errorMessage && (
                <div className="p-3 bg-red-50 border border-red-200 text-red-600 rounded text-sm">
                  {errorMessage}
                </div>
              )}

              <div>
                <label
                  htmlFor="invite-email"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  Địa chỉ Email <span className="text-red-500">*</span>
                </label>
                <input
                  id="invite-email"
                  type="email"
                  placeholder="name@example.com"
                  {...register("email")}
                  className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 ${
                    errors.email ? "border-red-500" : "border-gray-300"
                  }`}
                  disabled={inviteMutation.isPending}
                />
                {errors.email && (
                  <p className="mt-1 text-sm text-red-600">{errors.email.message}</p>
                )}
              </div>

              <div>
                <label
                  htmlFor="invite-role"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  Vai trò trong tổ chức <span className="text-red-500">*</span>
                </label>
                <select
                  id="invite-role"
                  {...register("role")}
                  className={`w-full px-3 py-2 border rounded-md text-sm bg-white focus:outline-none focus:ring-2 focus:ring-indigo-500 ${
                    errors.role ? "border-red-500" : "border-gray-300"
                  }`}
                  disabled={inviteMutation.isPending}
                >
                  <option value="MEMBER">Thành viên (Member)</option>
                  <option value="ADMIN">Quản trị viên (Admin)</option>
                </select>
                {errors.role && (
                  <p className="mt-1 text-sm text-red-600">{errors.role.message}</p>
                )}
              </div>

              <div className="mt-6 flex justify-end gap-3 pt-3 border-t border-gray-100">
                <button
                  type="button"
                  onClick={handleClose}
                  disabled={inviteMutation.isPending}
                  className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50 transition"
                >
                  Hủy bỏ
                </button>
                <button
                  type="submit"
                  disabled={inviteMutation.isPending}
                  className="px-4 py-2 text-sm font-medium text-white bg-indigo-600 rounded-md hover:bg-indigo-700 disabled:opacity-50 transition flex items-center gap-2"
                >
                  {inviteMutation.isPending && (
                    <svg className="animate-spin h-4 w-4 text-white" fill="none" viewBox="0 0 24 24">
                      <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                      <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z" />
                    </svg>
                  )}
                  {inviteMutation.isPending ? "Đang gửi..." : "Gửi lời mời"}
                </button>
              </div>
            </form>
          )}
        </div>
      </div>
    </div>
  );
};
