import React, { useState } from "react";
import { useParams, useNavigate, Link } from "react-router-dom";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../api/organization";
import { useAuthStore } from "../store/auth";
import { normalizeError, type ApiError } from "../api/client";
import { useLanguage } from "../i18n/LanguageContext";

export const InvitationPage: React.FC = () => {
  const { token } = useParams<{ token: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);
  const { language, text } = useLanguage();

  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [errorType, setErrorType] = useState<"wrong_email" | "invalid_or_expired" | "conflict" | "general" | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [isRejected, setIsRejected] = useState(false);

  const handleApiError = (err: unknown) => {
    const norm: ApiError = normalizeError(err);
    const messageLower = norm.message.toLowerCase();

    if (
      norm.status === 403 ||
      messageLower.includes("email") ||
      messageLower.includes("recipient") ||
      messageLower.includes("not sent to your email")
    ) {
      setErrorType("wrong_email");
      setErrorMessage(
        text("Lời mời này được gửi đến một địa chỉ email khác. Vui lòng đăng nhập đúng tài khoản email được mời để tiếp tục.", "This invitation was sent to a different email address. Sign in with the invited account to continue.")
      );
    } else if (norm.status === 409 || messageLower.includes("already a member")) {
      setErrorType("conflict");
      setErrorMessage(
        text("Bạn hiện đã là thành viên của tổ chức này rồi.", "You are already a member of this organization.")
      );
    } else if (
      norm.status === 422 ||
      norm.status === 404 ||
      messageLower.includes("expired") ||
      messageLower.includes("invalid") ||
      messageLower.includes("accepted") ||
      messageLower.includes("revoked") ||
      messageLower.includes("already been")
    ) {
      setErrorType("invalid_or_expired");
      setErrorMessage(
        text("Lời mời không hợp lệ, đã hết hạn hoặc đã được sử dụng trước đó.", "This invitation is invalid, expired, or has already been used.")
      );
    } else {
      setErrorType("general");
      setErrorMessage(language === "vi" ? norm.message || "Đã xảy ra lỗi khi xử lý lời mời." : "Could not process the invitation.");
    }
  };

  // Mutation Chấp nhận lời mời
  const acceptMutation = useMutation({
    mutationFn: () => organizationApi.acceptInvitation(token!),
    onSuccess: (data) => {
      setErrorMessage(null);
      setErrorType(null);
      setSuccessMessage(text("Bạn đã tham gia tổ chức thành công!", "You joined the organization successfully!"));
      queryClient.invalidateQueries({ queryKey: ["organizations"] });

      // Lưu orgId mới vào localStorage và chuyển đến trang Organization
      const orgId = data.organizationId;
      if (orgId) {
        localStorage.setItem("taskflow_selected_org_id", orgId);
        setTimeout(() => {
          navigate(`/orgs/${orgId}`);
        }, 1200);
      } else {
        setTimeout(() => {
          navigate("/organizations");
        }, 1200);
      }
    },
    onError: (err) => {
      handleApiError(err);
    },
  });

  // Mutation Từ chối lời mời
  const rejectMutation = useMutation({
    mutationFn: () => organizationApi.rejectInvitation(token!),
    onSuccess: () => {
      setErrorMessage(null);
      setErrorType(null);
      setIsRejected(true);
      queryClient.invalidateQueries({ queryKey: ["organizations"] });
    },
    onError: (err) => {
      handleApiError(err);
    },
  });

  if (!token) {
    return (
      <div className="min-h-screen bg-gray-50 flex items-center justify-center p-4">
        <div className="bg-white rounded-lg shadow-sm border border-gray-200 p-8 max-w-md w-full text-center">
          <h2 className="text-xl font-bold text-gray-900 mb-2">
            {text("Mã lời mời không hợp lệ", "Invalid invitation")}
          </h2>
          <p className="text-sm text-gray-500 mb-6">
            {text("Đường dẫn lời mời thiếu mã token xác thực. Vui lòng kiểm tra lại liên kết.", "This invitation link is missing its token. Please check the link.")}
          </p>
          <Link
            to="/organizations"
            className="inline-flex px-4 py-2 bg-blue-700 text-white rounded-md text-sm font-medium hover:bg-blue-800 transition"
          >
            {text("Quay về danh sách tổ chức", "Back to organizations")}
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gray-50 flex items-center justify-center p-4">
      <div className="bg-white rounded-xl shadow-md border border-gray-100 p-8 max-w-md w-full relative">
        {/* Brand / Logo icon */}
        <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-blue-50 text-blue-700 mb-5">
          <svg className="w-7 h-7" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={1.75}
              d="M18 9v3m0 0v3m0-3h3m-3 0h-3m-2-5a4 4 0 11-8 0 4 4 0 018 0zM3 20a6 6 0 0112 0v1H3v-1z"
            />
          </svg>
        </div>

        <h1 className="text-2xl font-bold text-center text-gray-900 mb-2">
          {text("Lời mời tham gia Tổ chức", "Organization invitation")}
        </h1>
        <p className="text-sm text-center text-gray-500 mb-6">
          {text("Bạn đã nhận được lời mời tham gia làm việc trên TaskFlow.", "You have been invited to collaborate on TaskFlow.")}
        </p>

        {/* Current user info banner */}
        <div className="mb-6 p-3 bg-gray-50 border border-gray-200 rounded-lg text-xs text-gray-600 flex items-center justify-between">
          <span className="truncate">
            {text("Đang đăng nhập: ", "Signed in as: ")}<strong className="text-gray-900 font-semibold">{currentUser?.email || currentUser?.displayName}</strong>
          </span>
          <Link
            to="/login"
            state={{ from: { pathname: `/invitations/${token}` } }}
            className="text-blue-700 hover:underline flex-shrink-0 ml-2 font-medium"
          >
            {text("Đổi tài khoản", "Switch account")}
          </Link>
        </div>

        {/* Success message */}
        {successMessage && (
          <div className="mb-6 p-4 bg-green-50 border border-green-200 text-green-700 rounded-lg text-sm text-center font-medium flex items-center justify-center gap-2">
            <svg className="w-5 h-5 text-green-600" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M5 13l4 4L19 7" />
            </svg>
            <span>{successMessage} {text("Đang chuyển hướng...", "Redirecting...")}</span>
          </div>
        )}

        {/* Rejected view */}
        {isRejected && (
          <div className="mb-6 p-4 bg-gray-50 border border-gray-200 rounded-lg text-center space-y-4">
            <p className="text-sm text-gray-700 font-medium">
              {text("Bạn đã từ chối lời mời tham gia tổ chức này.", "You declined this organization invitation.")}
            </p>
            <Link
              to="/organizations"
              className="inline-block px-4 py-2 bg-blue-700 text-white rounded-md text-sm font-medium hover:bg-blue-800 transition"
            >
              {text("Về trang tổ chức của tôi", "Go to my organizations")}
            </Link>
          </div>
        )}

        {/* Error message */}
        {errorMessage && (
          <div className="mb-6 p-4 bg-red-50 border border-red-200 text-red-700 rounded-lg text-sm">
            <div className="font-semibold mb-1 flex items-center gap-1.5">
              <svg className="w-4 h-4 text-red-500" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
              </svg>
              <span>{text("Không thể xử lý lời mời", "Could not process invitation")}</span>
            </div>
            <p className="text-xs text-red-600 leading-relaxed mb-3">
              {errorMessage}
            </p>

            {errorType === "wrong_email" && (
              <div className="pt-2 border-t border-red-100 flex justify-end">
                <Link
                  to="/login"
                  state={{ from: { pathname: `/invitations/${token}` } }}
                  className="text-xs font-semibold text-red-800 hover:underline"
                >
                  {text("Đăng xuất và đăng nhập đúng email", "Sign out and use the invited email")} &rarr;
                </Link>
              </div>
            )}

            {errorType === "conflict" && (
              <div className="pt-2 border-t border-red-100 flex justify-end">
                <Link
                  to="/organizations"
                  className="text-xs font-semibold text-red-800 hover:underline"
                >
                  {text("Xem danh sách tổ chức của bạn", "View your organizations")} &rarr;
                </Link>
              </div>
            )}
          </div>
        )}

        {/* Action Buttons: Chấp nhận & Từ chối */}
        {!successMessage && !isRejected && (
          <div className="flex flex-col sm:flex-row items-center gap-3 pt-2">
            <button
              type="button"
              disabled={acceptMutation.isPending || rejectMutation.isPending}
              onClick={() => acceptMutation.mutate()}
              className="w-full sm:flex-1 py-2.5 px-4 bg-blue-700 hover:bg-blue-800 text-white font-medium rounded-lg text-sm shadow-sm transition disabled:opacity-50 flex items-center justify-center gap-2"
            >
              {acceptMutation.isPending && (
                <svg className="animate-spin h-4 w-4 text-white" fill="none" viewBox="0 0 24 24">
                  <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                  <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z" />
                </svg>
              )}
              {acceptMutation.isPending ? text("Đang xử lý...", "Processing...") : text("Chấp nhận", "Accept")}
            </button>

            <button
              type="button"
              disabled={acceptMutation.isPending || rejectMutation.isPending}
              onClick={() => rejectMutation.mutate()}
              className="w-full sm:flex-1 py-2.5 px-4 bg-white border border-gray-300 hover:bg-gray-50 text-gray-700 font-medium rounded-lg text-sm transition disabled:opacity-50 flex items-center justify-center gap-2"
            >
              {rejectMutation.isPending && (
                <svg className="animate-spin h-4 w-4 text-gray-600" fill="none" viewBox="0 0 24 24">
                  <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                  <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z" />
                </svg>
              )}
              {rejectMutation.isPending ? text("Đang từ chối...", "Declining...") : text("Từ chối", "Decline")}
            </button>
          </div>
        )}
      </div>
    </div>
  );
};

export default InvitationPage;
