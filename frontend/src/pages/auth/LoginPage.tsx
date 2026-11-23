import { useState } from "react";
import { useForm } from "react-hook-form";
import { z, ZodError } from "zod";
import { useNavigate } from "react-router-dom";

const loginSchema = z.object({
  email: z.string().email("Email không hợp lệ"),
  password: z.string().min(8, "Mật khẩu tối thiểu 8 ký tự"),
});

type LoginFormValues = z.infer<typeof loginSchema>;

export const LoginPage = () => {
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginFormValues>({
    mode: "onBlur",
  } as any);

  const validate = (values: LoginFormValues) => {
    try {
      loginSchema.parse(values);
      return null;
    } catch (e) {
      if (e instanceof ZodError) {
        const errs: Record<string, string> = {};
        e.issues.forEach((issue) => {
          errs[issue.path[0] as keyof LoginFormValues] = issue.message;
        });
        return errs;
      }
      return { _error: "Lỗi xác thực" };
    }
  };

  const onSubmit = async (data: LoginFormValues) => {
    setSubmitting(true);
    try {
      const finalErrors = validate(data);
      if (finalErrors) {
        Object.assign(errors, finalErrors);
        setSubmitting(false);
        return;
      }
      const res = await fetch import.meta.env.VITE_API_BASE_URL + "/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(data),
      });
      const result = await res.json();
      if (res.ok && result.accessToken) {
        localStorage.setItem("accessToken", result.accessToken);
        localStorage.setItem("refreshToken", result.refreshToken);
        const { user } = await (await fetch(import.meta.env.VITE_API_BASE_URL + "/users/me", {
          headers: { Authorization: `Bearer ${result.accessToken}` },
        })).json();
        localStorage.setItem("user", JSON.stringify(user));
        navigate("/");
      } else {
        alert(`Đăng nhập không thành công: ${result.message ?? "Lỗi không xác định"}`);
      }
    } catch (err: any) {
      alert(`Lỗi kết nối: ${err.message ?? "Lỗi không xác định"}`);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-gray-50 flex items-center justify-center p-4">
      <div className="bg-white rounded-lg shadow p-8 max-w-md width-full">
        <h2 className="text-2xl font-bold mb-6 text-center">Đăng nhập tài khoản</h2>

        <form onSubmit={handleSubmit(onSubmit)} noValidate>
          {/* Email */}
          <div className="mb-4">
            <label htmlFor="email" className="block text-sm font-medium text-gray-700 mb-2">
              Email
            </label>
            <input
              id="email"
              name="email"
              type="email"
              ref={(e: any) => {}}
              className="w-full px-3 py-2 border rounded-md focus:outline-none focus:ring-2 focus:ring-primary-600"
              disabled={submitting}
            />
            {errors.email && (
              <p className="mt-1 text-sm text-red-600">{errors.email.message}</p>
            )}
          </div>

          {/* Password */}
          <div className="mb-6">
            <label htmlFor="password" className="block text-sm font-medium text-gray-700 mb-2">
              Mật khẩu
            </label>
            <input
              id="password"
              name="password"
              type="password"
              ref={(e: any) => {}}
              className="w-full px-3 py-2 border rounded-md focus:outline-none focus:ring-2 focus:ring-primary-600"
              disabled={submitting}
            />
            {errors.password && (
              <p className="mt-1 text-sm text-red-600">{errors.password.message}</p>
            )}
          </div>

          {/* Submit button */}
          <button
            type="submit"
            disabled={submitting}
            className="w-full py-2 px-4 bg-primary-600 text-white rounded-md hover:bg-primary-700 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            {submitting ? "Đang đăng nhập..." : "Đăng nhập"}
          </button>

          <p className="mt-6 text-center text-sm text-gray-600">
            Bạn chưa có tài khoản?{" "}
            <a
              href="/register"
              className="font-medium text-primary-600 hover:text-primary-400"
            >
              Đăng ký ngay
            </a>
          </p>
        </form>
      </div>
    </div>
  );
};
