import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { AuthLayout } from "./AuthLayout";
import { GoogleLoginButton } from "../../components/auth/GoogleLoginButton";
import { useLanguage } from "../../i18n/LanguageContext";

const loginSchema = z.object({
  email: z.string().email("Email không hợp lệ"),
  password: z.string().min(8, "Mật khẩu tối thiểu 8 ký tự"),
});

type LoginFormValues = z.infer<typeof loginSchema>;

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

const ArrowRightIcon = () => (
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
    <path d="M5 12h14" />
    <path d="m12 5 7 7-7 7" />
  </svg>
);

const fieldClassName =
  "w-full rounded-xl border bg-white px-4 py-[11px] text-[15px] text-slate-800 outline-none transition placeholder:text-slate-400 focus:border-blue-500 focus:ring-4 focus:ring-blue-100";

export const LoginPage = () => {
  const { language, text } = useLanguage();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [showPassword, setShowPassword] = useState(false);
  const { login } = useAuth();

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    mode: "onBlur",
  });

  const onSubmit = async (data: LoginFormValues) => {
    setErrorMessage(null);
    const result = await login(data);
    if (!result.success && result.error) {
      setErrorMessage(language === "vi" ? result.error.message || "Đăng nhập thất bại" : "Sign in failed.");
    }
  };

  return (
    <AuthLayout
      title={text("Đăng nhập tài khoản", "Sign in to your account")}
      subtitle={text("Chào mừng bạn quay trở lại với TaskFlow!", "Welcome back to TaskFlow!")}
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

      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <div className="mb-5">
          <label
            htmlFor="email"
            className="mb-2 flex items-center gap-3 text-sm font-semibold text-[#263957]"
          >
            <span className="text-[#263957]"><MailIcon /></span>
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
          <div className="mb-2 flex items-center justify-between">
            <label
              htmlFor="password"
              className="flex items-center gap-3 text-sm font-semibold text-[#263957]"
            >
              <span className="text-[#263957]"><LockIcon /></span>
              {text("Mật khẩu", "Password")}
            </label>
            <Link
              to="/forgot-password"
              className="text-sm font-medium text-blue-600 transition hover:text-blue-700"
            >
              {text("Quên mật khẩu?", "Forgot password?")}
            </Link>
          </div>
          <div className="relative">
            <input
              id="password"
              type={showPassword ? "text" : "password"}
              autoComplete="current-password"
              {...register("password")}
              className={`${fieldClassName} pr-12 ${errors.password ? "border-red-500" : "border-slate-300"}`}
              disabled={isSubmitting}
              placeholder={text("Nhập mật khẩu...", "Enter your password...")}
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
            <p className="mt-2 text-sm text-red-500">{language === "vi" ? errors.password.message : "Password must be at least 8 characters."}</p>
          )}
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          className="mt-1 flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-blue-700 px-4 py-[13px] font-semibold text-white shadow-md shadow-blue-200 transition hover:from-blue-700 hover:to-blue-800 focus:outline-none focus:ring-4 focus:ring-blue-200 disabled:cursor-not-allowed disabled:opacity-70"
        >
          {isSubmitting ? text("Đang đăng nhập...", "Signing in...") : text("Đăng nhập", "Sign in")}
          {!isSubmitting && <ArrowRightIcon />}
        </button>

        <div className="my-5 flex items-center gap-4 text-sm text-slate-400">
          <span className="h-px flex-1 bg-slate-200" />
          {text("Hoặc", "Or")}
          <span className="h-px flex-1 bg-slate-200" />
        </div>

        <GoogleLoginButton />

        <p className="text-center text-sm text-slate-500">
          {text("Bạn chưa có tài khoản?", "Don't have an account?")}{" "}
          <Link
            to="/register"
            className="font-semibold text-blue-600 transition hover:text-blue-700"
          >
            {text("Đăng ký ngay", "Create an account")}
          </Link>
        </p>
      </form>
    </AuthLayout>
  );
};
