import React, { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { userApi } from "../api/user";
import { useAuthStore } from "../store/auth";
import { normalizeError } from "../api/client";
import type { User } from "../types";
import { useLanguage } from "../i18n/LanguageContext";

const profileSchema = z.object({
  displayName: z
    .string()
    .min(1, "Tên hiển thị không được để trống")
    .max(255, "Tên hiển thị không được vượt quá 255 ký tự"),
});

type ProfileFormValues = z.infer<typeof profileSchema>;

const passwordSchema = z
  .object({
    currentPassword: z
      .string()
      .min(1, "Vui lòng nhập mật khẩu hiện tại")
      .max(72, "Mật khẩu không được vượt quá 72 ký tự"),
    newPassword: z
      .string()
      .min(8, "Mật khẩu mới phải có ít nhất 8 ký tự")
      .max(72, "Mật khẩu mới không được vượt quá 72 ký tự"),
    confirmPassword: z
      .string()
      .min(1, "Vui lòng xác nhận mật khẩu mới"),
    otp: z
      .string()
      .regex(/^\d{6}$/, "Mã OTP phải gồm đúng 6 chữ số"),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmPassword"],
  });

type PasswordFormValues = z.infer<typeof passwordSchema>;

const localizedValidationMessage = (message: string | undefined, language: "vi" | "en") => {
  if (language === "vi" || !message) return message;
  const translations: Record<string, string> = {
    "Tên hiển thị không được để trống": "Display name is required.",
    "Tên hiển thị không được vượt quá 255 ký tự": "Display name must be 255 characters or fewer.",
    "Vui lòng nhập mật khẩu hiện tại": "Enter your current password.",
    "Mật khẩu không được vượt quá 72 ký tự": "Password must be 72 characters or fewer.",
    "Mật khẩu mới phải có ít nhất 8 ký tự": "The new password must be at least 8 characters.",
    "Mật khẩu mới không được vượt quá 72 ký tự": "The new password must be 72 characters or fewer.",
    "Vui lòng xác nhận mật khẩu mới": "Confirm your new password.",
    "Mã OTP phải gồm đúng 6 chữ số": "The verification code must contain exactly 6 digits.",
    "Mật khẩu xác nhận không khớp": "The passwords do not match.",
  };
  return translations[message] || message;
};

export const ProfilePage: React.FC = () => {
  const { language, text } = useLanguage();
  const queryClient = useQueryClient();
  const setUser = useAuthStore((s) => s.setUser);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [avatarPreview, setAvatarPreview] = useState<string | null>(null);
  const [avatarFile, setAvatarFile] = useState<File | null>(null);
  const [passwordSuccess, setPasswordSuccess] = useState<string | null>(null);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [passwordOtpInfo, setPasswordOtpInfo] = useState<string | null>(null);
  const [passwordOtpCountdown, setPasswordOtpCountdown] = useState(0);

  // Lấy thông tin user hiện tại qua GET /users/me
  const {
    data: user,
    isLoading,
    isError,
    error,
  } = useQuery({
    queryKey: ["currentUser"],
    queryFn: () => userApi.getMe(),
  });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isDirty },
  } = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      displayName: "",
    },
  });

  // Khi tải xong user info, điền vào form và đồng bộ vào auth store
  useEffect(() => {
    if (user) {
      reset({ displayName: user.displayName });
      setUser(user);
      setAvatarPreview(user.avatarUrl || null);
      setAvatarFile(null);
    }
  }, [user, reset]);

  const avatarMutation = useMutation<User, unknown, File>({
    mutationFn: (file: File) => userApi.uploadAvatar(file),
    onSuccess: (updatedUser: User) => {
      setSuccessMessage(text("Cập nhật ảnh đại diện thành công!", "Profile picture updated."));
      setErrorMessage(null);
      setAvatarFile(null);
      setAvatarPreview(updatedUser.avatarUrl || null);
      setUser(updatedUser);
      queryClient.setQueryData(["currentUser"], updatedUser);
    },
    onError: (err: unknown) => {
      const normalized = normalizeError(err);
      setErrorMessage(language === "vi" ? normalized.message || "Cập nhật ảnh đại diện thất bại" : "Could not update the profile picture.");
      setSuccessMessage(null);
    },
  });

  const removeAvatarMutation = useMutation<User, unknown, void>({
    mutationFn: () => userApi.removeAvatar(),
    onSuccess: (updatedUser: User) => {
      setSuccessMessage(text("Đã xóa ảnh đại diện!", "Profile picture removed."));
      setErrorMessage(null);
      setAvatarFile(null);
      setAvatarPreview(null);
      setUser(updatedUser);
      queryClient.setQueryData(["currentUser"], updatedUser);
    },
    onError: (err: unknown) => {
      const normalized = normalizeError(err);
      setErrorMessage(language === "vi" ? normalized.message || "Không thể xóa ảnh đại diện" : "Could not remove the profile picture.");
      setSuccessMessage(null);
    },
  });

  const handleAvatarChange = (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;

    setSuccessMessage(null);
    setErrorMessage(null);

    if (!["image/jpeg", "image/png", "image/gif", "image/webp"].includes(file.type)) {
      setErrorMessage(text("Chỉ hỗ trợ ảnh JPEG, PNG, GIF hoặc WebP", "Only JPEG, PNG, GIF, or WebP images are supported."));
      return;
    }
    if (file.size > 2 * 1024 * 1024) {
      setErrorMessage(text("Ảnh đại diện không được vượt quá 2 MB", "Profile pictures must be 2 MB or smaller."));
      return;
    }

    setAvatarFile(file);
    const reader = new FileReader();
    reader.onload = () => {
      setAvatarPreview(typeof reader.result === "string" ? reader.result : null);
    };
    reader.readAsDataURL(file);
  };

  const handleCancelAvatar = () => {
    setAvatarFile(null);
    setAvatarPreview(user?.avatarUrl || null);
  };

  // Mutation cập nhật profile qua PUT /users/me
  const updateMutation = useMutation<User, unknown, ProfileFormValues>({
    mutationFn: (values: ProfileFormValues) =>
      userApi.updateProfile({ displayName: values.displayName }),
    onSuccess: (updatedUser: User) => {
      setSuccessMessage(text("Cập nhật hồ sơ thành công!", "Profile updated successfully."));
      setErrorMessage(null);
      setUser(updatedUser);
      queryClient.setQueryData(["currentUser"], updatedUser);
      reset({ displayName: updatedUser.displayName });
    },
    onError: (err: unknown) => {
      const normalized = normalizeError(err);
      setErrorMessage(language === "vi" ? normalized.message || "Cập nhật hồ sơ thất bại" : "Could not update your profile.");
      setSuccessMessage(null);
    },
  });

  const onSubmit = (data: ProfileFormValues) => {
    setSuccessMessage(null);
    setErrorMessage(null);
    updateMutation.mutate(data);
  };

  const {
    register: registerPassword,
    handleSubmit: handleSubmitPassword,
    reset: resetPasswordForm,
    formState: { errors: passwordErrors },
  } = useForm<PasswordFormValues>({
    resolver: zodResolver(passwordSchema),
    defaultValues: {
      currentPassword: "",
      newPassword: "",
      confirmPassword: "",
      otp: "",
    },
  });

  useEffect(() => {
    if (passwordOtpCountdown <= 0) return;
    const timer = window.setInterval(() => {
      setPasswordOtpCountdown((prev) => (prev > 1 ? prev - 1 : 0));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [passwordOtpCountdown]);

  const sendPasswordOtpMutation = useMutation({
    mutationFn: () => userApi.sendPasswordOtp(),
    onSuccess: (res) => {
      setPasswordOtpInfo(language === "vi" ? res.message || "Mã OTP đã được gửi đến email của bạn" : "A verification code was sent to your email.");
      setPasswordError(null);
      setPasswordOtpCountdown(res.resendAfterSeconds || 60);
    },
    onError: (err: unknown) => {
      const normalized = normalizeError(err);
      setPasswordError(language === "vi" ? normalized.message || "Không thể gửi mã OTP" : "Could not send the verification code.");
      setPasswordOtpInfo(null);
    },
  });

  const changePasswordMutation = useMutation<void, unknown, PasswordFormValues>({
    mutationFn: (values: PasswordFormValues) =>
      userApi.changePassword({
        currentPassword: values.currentPassword,
        newPassword: values.newPassword,
        otp: values.otp,
      }),
    onSuccess: () => {
      setPasswordSuccess(text("Đặt lại mật khẩu thành công!", "Password changed successfully."));
      setPasswordError(null);
      setPasswordOtpInfo(null);
      setPasswordOtpCountdown(0);
      resetPasswordForm();
    },
    onError: (err: unknown) => {
      const normalized = normalizeError(err);
      setPasswordError(language === "vi" ? normalized.message || "Không thể đặt lại mật khẩu" : "Could not change your password.");
      setPasswordSuccess(null);
    },
  });

  const onSubmitPassword = (data: PasswordFormValues) => {
    setPasswordSuccess(null);
    setPasswordError(null);
    changePasswordMutation.mutate(data);
  };

  if (isLoading) {
    return (
      <div className="max-w-2xl mx-auto py-8">
        <div className="bg-white rounded-lg shadow p-6 animate-pulse space-y-4">
          <div className="h-6 bg-gray-200 rounded w-1/4"></div>
          <div className="h-10 bg-gray-200 rounded"></div>
          <div className="h-10 bg-gray-200 rounded"></div>
        </div>
      </div>
    );
  }

  if (isError) {
    const normErr = normalizeError(error);
    return (
      <div className="max-w-2xl mx-auto py-8">
        <div className="bg-red-50 border border-red-200 text-red-700 p-4 rounded-md">
          <h3 className="font-semibold text-lg mb-1">{text("Không thể tải thông tin hồ sơ", "Could not load your profile")}</h3>
          <p className="text-sm">{language === "vi" ? normErr.message : text("Đã có lỗi xảy ra", "Something went wrong")}</p>
        </div>
      </div>
    );
  }

  return (
    <div className="max-w-2xl mx-auto py-4">
      <div className="bg-white rounded-lg shadow-sm border border-gray-200 overflow-hidden">
        {/* Header */}
        <div className="px-6 py-4 border-b border-gray-200 bg-gray-50/50">
          <h1 className="text-xl font-bold text-gray-800">{text("Hồ sơ cá nhân", "Personal profile")}</h1>
          <p className="text-sm text-gray-500 mt-0.5">
            {text("Xem và cập nhật thông tin tài khoản của bạn", "View and update your account information")}
          </p>
        </div>

        {/* Form Body */}
        <div className="p-6">
          {successMessage && (
            <div className="mb-6 p-3 bg-green-50 border border-green-200 text-green-700 rounded-md text-sm flex items-center gap-2">
              <svg className="w-5 h-5 text-green-500 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M5 13l4 4L19 7" />
              </svg>
              <span>{successMessage}</span>
            </div>
          )}

          <div className="mb-6 flex flex-col items-center gap-4 rounded-lg border border-gray-200 bg-gray-50 p-5 sm:flex-row">
            <div className="flex h-24 w-24 shrink-0 items-center justify-center overflow-hidden rounded-full border-4 border-white bg-blue-700 text-3xl font-bold text-white shadow-md">
              {avatarPreview ? (
                <img
                  src={avatarPreview}
                  alt={text("Ảnh đại diện", "Profile picture")}
                  className="h-full w-full object-cover"
                />
              ) : (
                (user?.displayName || "U").charAt(0).toUpperCase()
              )}
            </div>

            <div className="flex-1 text-center sm:text-left">
              <h2 className="text-sm font-semibold text-gray-900">{text("Ảnh đại diện", "Profile picture")}</h2>
              <p className="mt-1 text-xs text-gray-500">
                {text("JPEG, PNG, GIF hoặc WebP. Tối đa 2 MB.", "JPEG, PNG, GIF, or WebP. Up to 2 MB.")}
              </p>
              <div className="mt-3 flex flex-wrap justify-center gap-2 sm:justify-start">
                <label className="cursor-pointer rounded-md border border-gray-300 bg-white px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50">
                  {text("Chọn ảnh", "Choose image")}
                  <input
                    type="file"
                    accept="image/jpeg,image/png,image/gif,image/webp"
                    className="hidden"
                    onChange={handleAvatarChange}
                    disabled={avatarMutation.isPending || removeAvatarMutation.isPending}
                  />
                </label>
                {avatarFile && (
                  <>
                    <button
                      type="button"
                      onClick={() => avatarMutation.mutate(avatarFile)}
                      disabled={avatarMutation.isPending}
                      className="rounded-md bg-blue-700 px-3 py-2 text-sm font-medium text-white hover:bg-blue-800 disabled:opacity-50"
                    >
                      {avatarMutation.isPending ? text("Đang tải...", "Uploading...") : text("Tải lên", "Upload")}
                    </button>
                    <button
                      type="button"
                      onClick={handleCancelAvatar}
                      disabled={avatarMutation.isPending}
                      className="rounded-md border border-gray-300 bg-white px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50"
                    >
                      {text("Hủy ảnh", "Cancel selection")}
                    </button>
                  </>
                )}
                {user?.avatarUrl && !avatarFile && (
                  <button
                    type="button"
                    onClick={() => removeAvatarMutation.mutate()}
                    disabled={removeAvatarMutation.isPending || avatarMutation.isPending}
                    className="rounded-md px-3 py-2 text-sm font-medium text-red-600 hover:bg-red-50 disabled:opacity-50"
                  >
                    {removeAvatarMutation.isPending ? text("Đang xóa...", "Removing...") : text("Xóa ảnh", "Remove picture")}
                  </button>
                )}
              </div>
            </div>
          </div>

          {errorMessage && (
            <div className="mb-6 p-3 bg-red-50 border border-red-200 text-red-600 rounded-md text-sm flex items-center gap-2">
              <svg className="w-5 h-5 text-red-500 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
              </svg>
              <span>{errorMessage}</span>
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-5">
            {/* Email (Readonly) */}
            <div>
              <label
                htmlFor="email"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Địa chỉ Email", "Email address")}
              </label>
              <input
                id="email"
                type="email"
                value={user?.email || ""}
                disabled
                className="w-full px-3.5 py-2 border border-gray-200 bg-gray-100 text-gray-500 rounded-md cursor-not-allowed text-sm"
              />
              <p className="mt-1 text-xs text-gray-500">
                {text("Email được dùng làm tên đăng nhập và không thể thay đổi", "Your email is your username and cannot be changed")}
              </p>
            </div>

            {/* Display Name */}
            <div>
              <label
                htmlFor="displayName"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Tên hiển thị", "Display name")} <span className="text-red-500">*</span>
              </label>
              <input
                id="displayName"
                type="text"
                {...register("displayName")}
                className={`w-full px-3.5 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  errors.displayName ? "border-red-500" : "border-gray-300"
                }`}
                disabled={updateMutation.isPending}
              />
              {errors.displayName && (
                <p className="mt-1 text-sm text-red-600">
                  {localizedValidationMessage(errors.displayName.message, language)}
                </p>
              )}
            </div>

            {/* Buttons */}
            <div className="flex items-center justify-end gap-3 pt-4 border-t border-gray-100">
              <button
                type="button"
                onClick={() => reset({ displayName: user?.displayName || "" })}
                disabled={!isDirty || updateMutation.isPending}
                className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed transition"
              >
                {text("Hủy bỏ", "Cancel")}
              </button>

              <button
                type="submit"
                disabled={!isDirty || updateMutation.isPending}
                className="px-4 py-2 text-sm font-medium text-white bg-blue-700 rounded-md hover:bg-blue-800 disabled:opacity-50 disabled:cursor-not-allowed transition flex items-center gap-2"
              >
                {updateMutation.isPending && (
                  <svg className="animate-spin h-4 w-4 text-white" fill="none" viewBox="0 0 24 24">
                    <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                    <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z" />
                  </svg>
                )}
                {updateMutation.isPending ? text("Đang lưu...", "Saving...") : text("Lưu thay đổi", "Save changes")}
              </button>
            </div>
          </form>
        </div>
      </div>

      {/* Đặt lại mật khẩu */}
      <div className="mt-6 bg-white rounded-lg shadow-sm border border-gray-200 overflow-hidden">
        <div className="px-6 py-4 border-b border-gray-200 bg-gray-50/50">
          <h2 className="text-lg font-bold text-gray-800">{text("Đặt lại mật khẩu", "Change password")}</h2>
          <p className="text-sm text-gray-500 mt-0.5">
            {text("Cập nhật mật khẩu để bảo vệ tài khoản của bạn", "Update your password to protect your account")}
          </p>
        </div>

        <div className="p-6">
          {passwordSuccess && (
            <div className="mb-5 p-3 bg-green-50 border border-green-200 text-green-700 rounded-md text-sm flex items-center gap-2">
              <svg className="w-5 h-5 text-green-500 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M5 13l4 4L19 7" />
              </svg>
              <span>{passwordSuccess}</span>
            </div>
          )}

          {passwordError && (
            <div className="mb-5 p-3 bg-red-50 border border-red-200 text-red-600 rounded-md text-sm flex items-center gap-2">
              <svg className="w-5 h-5 text-red-500 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
              </svg>
              <span>{passwordError}</span>
            </div>
          )}

          <form onSubmit={handleSubmitPassword(onSubmitPassword)} noValidate className="space-y-4">
            <div>
              <label
                htmlFor="currentPassword"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Mật khẩu hiện tại", "Current password")} <span className="text-red-500">*</span>
              </label>
              <input
                id="currentPassword"
                type="password"
                autoComplete="current-password"
                {...registerPassword("currentPassword")}
                className={`w-full px-3.5 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  passwordErrors.currentPassword ? "border-red-500" : "border-gray-300"
                }`}
                disabled={changePasswordMutation.isPending}
              />
              {passwordErrors.currentPassword && (
                <p className="mt-1 text-sm text-red-600">
                  {localizedValidationMessage(passwordErrors.currentPassword.message, language)}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="newPassword"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Mật khẩu mới", "New password")} <span className="text-red-500">*</span>
              </label>
              <input
                id="newPassword"
                type="password"
                autoComplete="new-password"
                {...registerPassword("newPassword")}
                className={`w-full px-3.5 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  passwordErrors.newPassword ? "border-red-500" : "border-gray-300"
                }`}
                disabled={changePasswordMutation.isPending}
              />
              {passwordErrors.newPassword && (
                <p className="mt-1 text-sm text-red-600">
                  {localizedValidationMessage(passwordErrors.newPassword.message, language)}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="confirmPassword"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Xác nhận mật khẩu mới", "Confirm new password")} <span className="text-red-500">*</span>
              </label>
              <input
                id="confirmPassword"
                type="password"
                autoComplete="new-password"
                {...registerPassword("confirmPassword")}
                className={`w-full px-3.5 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  passwordErrors.confirmPassword ? "border-red-500" : "border-gray-300"
                }`}
                disabled={changePasswordMutation.isPending}
              />
              {passwordErrors.confirmPassword && (
                <p className="mt-1 text-sm text-red-600">
                  {localizedValidationMessage(passwordErrors.confirmPassword.message, language)}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="passwordOtp"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Mã OTP xác thực email", "Email verification code")} <span className="text-red-500">*</span>
              </label>
              <div className="flex gap-2">
                <input
                  id="passwordOtp"
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  autoComplete="one-time-code"
                  placeholder={text("Nhập 6 chữ số OTP", "Enter the 6-digit code")}
                  {...registerPassword("otp")}
                  className={`w-full px-3.5 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                    passwordErrors.otp ? "border-red-500" : "border-gray-300"
                  }`}
                  disabled={changePasswordMutation.isPending}
                />
                <button
                  type="button"
                  onClick={() => sendPasswordOtpMutation.mutate()}
                  disabled={
                    sendPasswordOtpMutation.isPending ||
                    changePasswordMutation.isPending ||
                    passwordOtpCountdown > 0
                  }
                  className="shrink-0 px-3.5 py-2 text-sm font-medium text-blue-700 bg-blue-50 border border-blue-200 rounded-md hover:bg-blue-100 disabled:opacity-50 disabled:cursor-not-allowed transition"
                >
                  {sendPasswordOtpMutation.isPending
                    ? text("Đang gửi...", "Sending...")
                    : passwordOtpCountdown > 0
                      ? `${text("Gửi lại", "Resend")} (${passwordOtpCountdown}s)`
                      : text("Gửi mã OTP", "Send code")}
                </button>
              </div>
              {passwordOtpInfo && (
                <p className="mt-1 text-xs text-green-700">{passwordOtpInfo}</p>
              )}
              {passwordErrors.otp && (
                <p className="mt-1 text-sm text-red-600">
                  {localizedValidationMessage(passwordErrors.otp.message, language)}
                </p>
              )}
            </div>

            <div className="flex items-center justify-end gap-3 pt-4 border-t border-gray-100">
              <button
                type="button"
                onClick={() => {
                  resetPasswordForm();
                  setPasswordError(null);
                  setPasswordSuccess(null);
                  setPasswordOtpInfo(null);
                }}
                disabled={changePasswordMutation.isPending}
                className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed transition"
              >
                {text("Làm mới", "Reset")}
              </button>

              <button
                type="submit"
                disabled={changePasswordMutation.isPending}
                className="px-4 py-2 text-sm font-medium text-white bg-blue-700 rounded-md hover:bg-blue-800 disabled:opacity-50 disabled:cursor-not-allowed transition flex items-center gap-2"
              >
                {changePasswordMutation.isPending ? text("Đang cập nhật...", "Updating...") : text("Đặt lại mật khẩu", "Change password")}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};

export default ProfilePage;
