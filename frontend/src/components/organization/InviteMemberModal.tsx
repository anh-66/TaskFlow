import React, { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../../api/organization";
import { normalizeError } from "../../api/client";
import { useLanguage } from "../../i18n/LanguageContext";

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
  const { language, text } = useLanguage();
  const validationMessage = (field: "email" | "role", message?: string) => {
    if (language === "vi") return message;
    return field === "email" ? "Enter a valid email address." : "Select a valid role.";
  };
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [invitedEmail, setInvitedEmail] = useState<string | null>(null);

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
      setInvitedEmail(data.email);
      reset();
      setErrorMessage(null);
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setErrorMessage(text("Bạn không có quyền mời thành viên vào tổ chức này.", "You cannot invite members to this organization."));
      } else if (norm.status === 409) {
        setErrorMessage(text("Thành viên hoặc lời mời cho email này đã tồn tại.", "A member or invitation for this email already exists."));
      } else {
        setErrorMessage(language === "vi" ? norm.message || "Gửi lời mời thất bại" : "Could not send the invitation.");
      }
    },
  });

  if (!isOpen) return null;

  const handleClose = () => {
    if (!inviteMutation.isPending) {
      reset();
      setErrorMessage(null);
      setInvitedEmail(null);
      onClose();
    }
  };

  const onSubmit = (data: InviteFormValues) => {
    setErrorMessage(null);
    setInvitedEmail(null);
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
              {text("Mời thành viên mới", "Invite a member")}
            </h3>
            <button
              type="button"
              onClick={handleClose}
              disabled={inviteMutation.isPending}
              aria-label={text("Đóng", "Close")}
              className="rounded-md text-gray-400 hover:text-gray-500 focus:outline-none"
            >
              <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
          </div>

          {invitedEmail ? (
            <div className="mt-4 p-4 bg-green-50 border border-green-200 rounded-md">
              <div className="flex items-center gap-2 text-green-800 font-semibold mb-1">
                <svg className="w-5 h-5 text-green-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M5 13l4 4L19 7" />
                </svg>
                <span>{text("Tạo lời mời thành công!", "Invitation created!")}</span>
              </div>
              <p className="text-xs text-green-700 mb-3">
                {text("Lời mời đã được tạo cho email", "An invitation was created for")} <strong>{invitedEmail}</strong>. {text("Nếu email này có tài khoản TaskFlow, người nhận có thể mở chuông thông báo để chấp nhận hoặc từ chối.", "If this email has a TaskFlow account, the recipient can use the notifications menu to accept or decline.")}
              </p>

              <div className="mt-4 flex justify-end">
                <button
                  type="button"
                  onClick={handleClose}
                  className="px-4 py-1.5 bg-white border border-gray-300 text-sm font-medium text-gray-700 rounded hover:bg-gray-50 transition"
                >
                  {text("Hoàn tất", "Done")}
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
                  {text("Địa chỉ Email", "Email address")} <span className="text-red-500">*</span>
                </label>
                <input
                  id="invite-email"
                  type="email"
                  placeholder="name@example.com"
                  {...register("email")}
                  className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                    errors.email ? "border-red-500" : "border-gray-300"
                  }`}
                  disabled={inviteMutation.isPending}
                />
                {errors.email && (
                  <p className="mt-1 text-sm text-red-600">{validationMessage("email", errors.email.message)}</p>
                )}
              </div>

              <div>
                <label
                  htmlFor="invite-role"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  {text("Vai trò trong tổ chức", "Organization role")} <span className="text-red-500">*</span>
                </label>
                <select
                  id="invite-role"
                  {...register("role")}
                  className={`w-full px-3 py-2 border rounded-md text-sm bg-white focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                    errors.role ? "border-red-500" : "border-gray-300"
                  }`}
                  disabled={inviteMutation.isPending}
                >
                  <option value="MEMBER">{text("Thành viên", "Member")}</option>
                </select>
                {errors.role && (
                  <p className="mt-1 text-sm text-red-600">{validationMessage("role", errors.role.message)}</p>
                )}
              </div>

              <div className="mt-6 flex justify-end gap-3 pt-3 border-t border-gray-100">
                <button
                  type="button"
                  onClick={handleClose}
                  disabled={inviteMutation.isPending}
                  className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50 transition"
                >
                  {text("Hủy bỏ", "Cancel")}
                </button>
                <button
                  type="submit"
                  disabled={inviteMutation.isPending}
                  className="px-4 py-2 text-sm font-medium text-white bg-blue-700 rounded-md hover:bg-blue-800 disabled:opacity-50 transition flex items-center gap-2"
                >
                  {inviteMutation.isPending && (
                    <svg className="animate-spin h-4 w-4 text-white" fill="none" viewBox="0 0 24 24">
                      <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                      <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z" />
                    </svg>
                  )}
                  {inviteMutation.isPending ? text("Đang gửi...", "Sending...") : text("Gửi lời mời", "Send invitation")}
                </button>
              </div>
            </form>
          )}
        </div>
      </div>
    </div>
  );
};
