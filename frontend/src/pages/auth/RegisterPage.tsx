import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { authApi } from "../../api/auth";
import { normalizeError } from "../../api/client";
import { AuthLayout } from "./AuthLayout";
import { GoogleLoginButton } from "../../components/auth/GoogleLoginButton";
import { useLanguage } from "../../i18n/LanguageContext";

const registerSchema = z.object({
  email: z.string().email("Email không hợp lệ"),
  password: z
    .string()
    .min(8, "Mật khẩu tối thiểu 8 ký tự")
    .regex(/[A-Za-z]/, "Mật khẩu phải chứa ít nhất một chữ cái")
    .regex(/[0-9]/, "Mật khẩu phải chứa ít nhất một chữ số"),
  displayName: z.string().min(1, "Tên hiển thị không được để trống"),
  otp: z.string().regex(/^\d{6}$/, "Mã OTP phải gồm đúng 6 chữ số"),
});

type RegisterFormValues = z.infer<typeof registerSchema>;

const FieldIcon = ({ type }: { type: "email" | "password" | "name" }) => {
  const commonProps = {
    xmlns: "http://www.w3.org/2000/svg",
    width: 18,
    height: 18,
    viewBox: "0 0 24 24",
    fill: "none",
    stroke: "currentColor",
    strokeWidth: 2,
    strokeLinecap: "round" as const,
    strokeLinejoin: "round" as const,
    "aria-hidden": true as const,
  };

  if (type === "email") {
    return (
      <svg {...commonProps}>
        <rect x="3" y="5" width="18" height="14" rx="2" />
        <path d="m3 7 9 6 9-6" />
      </svg>
    );
  }
  if (type === "password") {
    return (
      <svg {...commonProps}>
        <rect x="4" y="10" width="16" height="11" rx="2" />
        <path d="M8 10V7a4 4 0 0 1 8 0v3" />
      </svg>
    );
  }
  return (
    <svg {...commonProps}>
      <circle cx="12" cy="8" r="4" />
      <path d="M5 21a7 7 0 0 1 14 0" />
    </svg>
  );
};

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

export const RegisterPage = () => {
  const { language, text } = useLanguage();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [otpSuccessMessage, setOtpSuccessMessage] = useState<string | null>(null);
  const [isSendingOtp, setIsSendingOtp] = useState(false);
  const [otpCountdown, setOtpCountdown] = useState(0);
  const [showPassword, setShowPassword] = useState(false);
  const navigate = useNavigate();
  const { register: registerAuth } = useAuth();

  const {
    register,
    handleSubmit,
    getValues,
    trigger,
    formState: { errors, isSubmitting },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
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
    const validEmail = await trigger("email");
    if (!validEmail) return;

    setIsSendingOtp(true);
    try {
      const res = await authApi.sendRegisterOtp(getValues("email").trim());
      setOtpSuccessMessage(language === "vi" ? res.message || "Mã OTP đã được gửi đến email của bạn" : "A verification code was sent to your email.");
      setOtpCountdown(res.resendAfterSeconds || 60);
    } catch (err: unknown) {
      const normalized = normalizeError(err);
      setErrorMessage(language === "vi" ? normalized.message || "Không thể gửi mã OTP" : "Could not send the verification code.");
    } finally {
      setIsSendingOtp(false);
    }
  };

  const onSubmit = async (data: RegisterFormValues) => {
    setErrorMessage(null);
    setOtpSuccessMessage(null);
    const result = await registerAuth(data);
    if (result.success) {
      navigate("/login");
    } else if (result.error) {
      setErrorMessage(language === "vi" ? result.error.message || "Đăng ký thất bại" : "Registration failed.");
    }
  };

  return (
    <AuthLayout
      title={text("Tạo tài khoản mới", "Create your account")}
      subtitle={text("Bắt đầu quản lý công việc hiệu quả cùng TaskFlow.", "Start managing your work with TaskFlow.")}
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

      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <div className="mb-4">
          <label
            htmlFor="displayName"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><FieldIcon type="name" /></span>
            {text("Tên hiển thị", "Display name")}
          </label>
          <input
            id="displayName"
            type="text"
            autoComplete="name"
            {...register("displayName")}
            className={`${fieldClassName} ${errors.displayName ? "border-red-500" : "border-slate-300"}`}
            disabled={isSubmitting}
            placeholder={text("Nhập tên của bạn...", "Enter your name...")}
          />
          {errors.displayName && (
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.displayName.message : "Display name is required."}</p>
          )}
        </div>

        <div className="mb-4">
          <label
            htmlFor="email"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><FieldIcon type="email" /></span>
            Email
          </label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            {...register("email")}
            className={`${fieldClassName} ${errors.email ? "border-red-500" : "border-slate-300"}`}
            disabled={isSubmitting}
            placeholder={text("Nhập email của bạn...", "Enter your email...")}
          />
          {errors.email && (
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.email.message : "Enter a valid email address."}</p>
          )}
        </div>

        <div className="mb-5">
          <label
            htmlFor="password"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><FieldIcon type="password" /></span>
            {text("Mật khẩu", "Password")}
          </label>
          <div className="relative">
            <input
              id="password"
              type={showPassword ? "text" : "password"}
              autoComplete="new-password"
              {...register("password")}
              className={`${fieldClassName} pr-12 ${errors.password ? "border-red-500" : "border-slate-300"}`}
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
          {errors.password && (
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.password.message : errors.password.message === "Mật khẩu tối thiểu 8 ký tự" ? "Password must be at least 8 characters." : errors.password.message === "Mật khẩu phải chứa ít nhất một chữ cái" ? "Password must contain at least one letter." : "Password must contain at least one number."}</p>
          )}
        </div>

        <div className="mb-5">
          <label
            htmlFor="otp"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span><FieldIcon type="password" /></span>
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

        <button
          type="submit"
          disabled={isSubmitting}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-blue-700 px-4 py-[13px] font-semibold text-white shadow-md shadow-blue-200 transition hover:from-blue-700 hover:to-blue-800 focus:outline-none focus:ring-4 focus:ring-blue-200 disabled:cursor-not-allowed disabled:opacity-70"
        >
          {isSubmitting ? text("Đang đăng ký...", "Creating account...") : text("Tạo tài khoản", "Create account")}
        </button>

        <div className="my-5 flex items-center gap-4 text-sm text-slate-400">
          <span className="h-px flex-1 bg-slate-200" />
          {text("Hoặc", "Or")}
          <span className="h-px flex-1 bg-slate-200" />
        </div>

        <GoogleLoginButton />

        <p className="text-center text-sm text-slate-500">
          {text("Bạn đã có tài khoản?", "Already have an account?")}{" "}
          <Link
            to="/login"
            className="font-semibold text-blue-600 transition hover:text-blue-700"
          >
            {text("Đăng nhập ngay", "Sign in")}
          </Link>
        </p>
      </form>
    </AuthLayout>
  );
};
