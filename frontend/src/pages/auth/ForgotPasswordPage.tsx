import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link } from "react-router-dom";
import { authApi } from "../../api/auth";
import { normalizeError } from "../../api/client";
import { AuthLayout } from "./AuthLayout";
import { useLanguage } from "../../i18n/LanguageContext";

const forgotPasswordSchema = z
  .object({
    email: z.string().email("Email không hợp lệ"),
    otp: z.string().regex(/^\d{6}$/, "Mã OTP phải gồm đúng 6 chữ số"),
    newPassword: z
      .string()
      .min(8, "Mật khẩu mới tối thiểu 8 ký tự")
      .max(72, "Mật khẩu mới không được vượt quá 72 ký tự")
      .regex(/[A-Za-z]/, "Mật khẩu phải chứa ít nhất một chữ cái")
      .regex(/[0-9]/, "Mật khẩu phải chứa ít nhất một chữ số"),
    confirmPassword: z.string().min(1, "Vui lòng xác nhận mật khẩu mới"),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: "Mật khẩu xác nhận không khớp",
    path: ["confirmPassword"],
  });

type ForgotPasswordFormValues = z.infer<typeof forgotPasswordSchema>;

const MailIcon = () => (
  <svg
    xmlns="http://www.w3.org/2000/svg"
    width="18"
    height="18"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    strokeWidth="2"
    strokeLinecap="round"
    strokeLinejoin="round"
    aria-hidden="true"
  >
    <rect x="3" y="5" width="18" height="14" rx="2" />
    <path d="m3 7 9 6 9-6" />
  </svg>
);

const LockIcon = () => (
  <svg
    xmlns="http://www.w3.org/2000/svg"
    width="18"
    height="18"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    strokeWidth="2"
    strokeLinecap="round"
    strokeLinejoin="round"
    aria-hidden="true"
  >
    <rect x="4" y="10" width="16" height="11" rx="2" />
    <path d="M8 10V7a4 4 0 0 1 8 0v3" />
  </svg>
);

const EyeIcon = ({ crossed = false }: { crossed?: boolean }) => (
  <svg
    xmlns="http://www.w3.org/2000/svg"
    width="18"
    height="18"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    strokeWidth="2"
    strokeLinecap="round"
    strokeLinejoin="round"
    aria-hidden="true"
  >
    {crossed ? (
      <>
        <path d="m3 3 18 18" />
        <path d="M10.6 10.6a2 2 0 0 0 2.8 2.8" />
        <path d="M9.9 5.2A10.7 10.7 0 0 1 12 5c5.5 0 9 7 9 7a15.7 15.7 0 0 1-3.1 3.9" />
        <path d="M6.2 6.2C3.9 7.7 3 12 3 12s3.5 7 9 7a9.5 9.5 0 0 0 3-.5" />
      </>
    ) : (
      <>
        <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" />
        <circle cx="12" cy="12" r="3" />
      </>
    )}
  </svg>
);

const fieldClassName =
  "w-full rounded-xl border bg-white px-4 py-[11px] text-[15px] text-slate-800 outline-none transition placeholder:text-slate-400 focus:border-blue-500 focus:ring-4 focus:ring-blue-100";

export const ForgotPasswordPage = () => {
  const { language, text } = useLanguage();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [otpSuccessMessage, setOtpSuccessMessage] = useState<string | null>(null);
  const [resetSuccessMessage, setResetSuccessMessage] = useState<string | null>(null);
  const [isSendingOtp, setIsSendingOtp] = useState(false);
  const [otpCountdown, setOtpCountdown] = useState(0);
  const [showPassword, setShowPassword] = useState(false);

  const {
    register,
    handleSubmit,
    getValues,
    trigger,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
    mode: "onBlur",
  });

  useEffect(() => {
    if (otpCountdown <= 0) return;
    const timer = window.setInterval(() => {
      setOtpCountdown((prev) => (prev > 1 ? prev - 1 : 0));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [otpCountdown]);

  const handleSendOtp = async () => {
    setErrorMessage(null);
    setOtpSuccessMessage(null);
    setResetSuccessMessage(null);
    const validEmail = await trigger("email");
    if (!validEmail) return;

    setIsSendingOtp(true);
    try {
      const res = await authApi.sendResetPasswordOtp(getValues("email").trim());
      setOtpSuccessMessage(language === "vi" ? res.message || "Mã OTP đã được gửi đến email của bạn" : "A verification code was sent to your email.");
      setOtpCountdown(res.resendAfterSeconds || 60);
    } catch (err: unknown) {
      const normalized = normalizeError(err);
      setErrorMessage(language === "vi" ? normalized.message || "Không thể gửi mã OTP" : "Could not send the verification code.");
    } finally {
      setIsSendingOtp(false);
    }
  };

  const onSubmit = async (data: ForgotPasswordFormValues) => {
    setErrorMessage(null);
    setOtpSuccessMessage(null);
    setResetSuccessMessage(null);
    try {
      await authApi.resetPassword({
        email: data.email.trim(),
        otp: data.otp.trim(),
        newPassword: data.newPassword,
      });
      setResetSuccessMessage(
        text("Đặt lại mật khẩu thành công! Bạn có thể đăng nhập bằng mật khẩu mới.", "Password reset successfully. You can now sign in with your new password.")
      );
      setOtpCountdown(0);
      reset();
    } catch (err: unknown) {
      const normalized = normalizeError(err);
      setErrorMessage(language === "vi" ? normalized.message || "Không thể đặt lại mật khẩu" : "Could not reset your password.");
    }
  };

  return (
    <AuthLayout
      title={text("Quên mật khẩu", "Forgot password")}
      subtitle={text("Nhập email tài khoản để nhận mã OTP và đặt lại mật khẩu mới.", "Enter your account email to receive a code and reset your password.")}
    >
      {errorMessage && (
        <div
          role="alert"
          className="mb-5 flex items-start gap-2 rounded-lg border border-red-100 bg-red-50 p-3 text-sm text-red-600"
        >
          <span className="mt-0.5 shrink-0" aria-hidden="true">!</span>
          {errorMessage}
        </div>
      )}

      {otpSuccessMessage && (
        <div
          role="status"
          className="mb-5 flex items-start gap-2 rounded-lg border border-green-200 bg-green-50 p-3 text-sm text-green-700"
        >
          {otpSuccessMessage}
        </div>
      )}

      {resetSuccessMessage && (
        <div
          role="status"
          className="mb-5 flex items-start gap-2 rounded-lg border border-green-200 bg-green-50 p-3 text-sm text-green-700"
        >
          {resetSuccessMessage}
        </div>
      )}

      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <div className="mb-4">
          <label
            htmlFor="email"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><MailIcon /></span>
            {text("Email tài khoản", "Account email")}
          </label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            {...register("email")}
            className={`${fieldClassName} ${errors.email ? "border-red-500" : "border-slate-300"}`}
            disabled={isSubmitting}
            placeholder={text("Nhập email tài khoản của bạn...", "Enter your account email...")}
          />
          {errors.email && (
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.email.message : "Enter a valid email address."}</p>
          )}
        </div>

        <div className="mb-4">
          <label
            htmlFor="otp"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><LockIcon /></span>
            {text("Mã OTP xác thực email", "Email verification code")}
          </label>
          <div className="flex gap-2">
            <input
              id="otp"
              type="text"
              inputMode="numeric"
              maxLength={6}
              autoComplete="one-time-code"
              {...register("otp")}
              className={`${fieldClassName} ${errors.otp ? "border-red-500" : "border-slate-300"}`}
              disabled={isSubmitting}
              placeholder={text("Nhập 6 chữ số OTP", "Enter the 6-digit code")}
            />
            <button
              type="button"
              onClick={handleSendOtp}
              disabled={isSendingOtp || isSubmitting || otpCountdown > 0}
              className="shrink-0 rounded-xl border border-blue-200 bg-blue-50 px-4 py-[11px] text-sm font-semibold text-blue-700 transition hover:bg-blue-100 focus:outline-none focus:ring-4 focus:ring-blue-100 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isSendingOtp
                ? text("Đang gửi...", "Sending...")
                : otpCountdown > 0
                  ? `${text("Gửi lại", "Resend")} (${otpCountdown}s)`
                  : text("Gửi mã OTP", "Send code")}
            </button>
          </div>
          {errors.otp && (
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.otp.message : "The verification code must contain exactly 6 digits."}</p>
          )}
        </div>

        <div className="mb-4">
          <label
            htmlFor="newPassword"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><LockIcon /></span>
            {text("Mật khẩu mới", "New password")}
          </label>
          <div className="relative">
            <input
              id="newPassword"
              type={showPassword ? "text" : "password"}
              autoComplete="new-password"
              {...register("newPassword")}
              className={`${fieldClassName} pr-12 ${errors.newPassword ? "border-red-500" : "border-slate-300"}`}
              disabled={isSubmitting}
              placeholder={text("Tối thiểu 8 ký tự", "At least 8 characters")}
            />
            <button
              type="button"
              onClick={() => setShowPassword((visible) => !visible)}
              className="absolute right-3 top-1/2 -translate-y-1/2 rounded p-1 text-slate-400 transition hover:text-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-500"
              aria-label={showPassword ? text("Ẩn mật khẩu", "Hide password") : text("Hiện mật khẩu", "Show password")}
            >
              <EyeIcon crossed={!showPassword} />
            </button>
          </div>
          {errors.newPassword && (
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.newPassword.message : errors.newPassword.message.includes("tối thiểu") ? "Password must be at least 8 characters." : errors.newPassword.message.includes("tối đa") ? "Password must be 72 characters or fewer." : errors.newPassword.message.includes("chữ cái") ? "Password must contain at least one letter." : "Password must contain at least one number."}</p>
          )}
        </div>

        <div className="mb-5">
          <label
            htmlFor="confirmPassword"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><LockIcon /></span>
            {text("Xác nhận mật khẩu mới", "Confirm new password")}
          </label>
          <input
            id="confirmPassword"
            type={showPassword ? "text" : "password"}
            autoComplete="new-password"
            {...register("confirmPassword")}
            className={`${fieldClassName} ${errors.confirmPassword ? "border-red-500" : "border-slate-300"}`}
            disabled={isSubmitting}
            placeholder={text("Nhập lại mật khẩu mới", "Enter your new password again")}
          />
          {errors.confirmPassword && (
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.confirmPassword.message : errors.confirmPassword.message.includes("không khớp") ? "The passwords do not match." : "Confirm your new password."}</p>
          )}
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-blue-700 px-4 py-[13px] font-semibold text-white shadow-md shadow-blue-200 transition hover:from-blue-700 hover:to-blue-800 focus:outline-none focus:ring-4 focus:ring-blue-200 disabled:cursor-not-allowed disabled:opacity-70"
        >
          {isSubmitting ? text("Đang đặt lại...", "Resetting...") : text("Đặt lại mật khẩu", "Reset password")}
        </button>

        <p className="mt-5 text-center text-sm text-slate-500">
          {text("Đã nhớ mật khẩu?", "Remembered your password?")}{" "}
          <Link
            to="/login"
            className="font-semibold text-blue-600 transition hover:text-blue-700"
          >
            {text("Quay lại đăng nhập", "Back to sign in")}
          </Link>
        </p>
      </form>
    </AuthLayout>
  );
};
