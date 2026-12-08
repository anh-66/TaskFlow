import { useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { authApi } from "../../api/auth";
import { normalizeError } from "../../api/client";
import { userApi } from "../../api/user";
import { useAuthStore } from "../../store/auth";

export const OAuthCallbackPage = () => {
  const navigate = useNavigate();
  const started = useRef(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    if (started.current) return;
    started.current = true;

    const callback = new URLSearchParams(window.location.hash.slice(1));
    const code = callback.get("code");
    if (!code) {
      setErrorMessage(
        callback.get("error")
          ? "Không thể đăng nhập bằng Google. Vui lòng thử lại."
          : "Liên kết đăng nhập không hợp lệ hoặc đã hết hạn."
      );
      return;
    }

    const completeLogin = async () => {
      try {
        const { accessToken, refreshToken } = await authApi.exchangeGoogleLoginCode({ code });
        useAuthStore.getState().setAccessToken(accessToken);
        const user = await userApi.getMe();
        useAuthStore.getState().setSession({ accessToken, refreshToken, user });

        const returnTo = sessionStorage.getItem("taskflow_google_return_to");
        sessionStorage.removeItem("taskflow_google_return_to");
        const safeReturnTo = returnTo?.startsWith("/") && !returnTo.startsWith("//")
          ? returnTo
          : "/";
        navigate(safeReturnTo, { replace: true });
      } catch (error: unknown) {
        useAuthStore.getState().clearSession();
        setErrorMessage(normalizeError(error).message || "Đăng nhập bằng Google thất bại.");
      }
    };

    void completeLogin();
  }, [navigate]);

  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 px-4">
      <section className="w-full max-w-md rounded-2xl bg-white p-8 text-center shadow-lg shadow-slate-200/60">
        {errorMessage ? (
          <>
            <h1 className="text-xl font-bold text-slate-800">Không thể đăng nhập</h1>
            <p role="alert" className="mt-3 text-sm text-red-600">{errorMessage}</p>
            <Link
              to="/login"
              className="mt-6 inline-flex rounded-xl bg-blue-600 px-5 py-3 font-semibold text-white transition hover:bg-blue-700"
            >
              Quay lại đăng nhập
            </Link>
          </>
        ) : (
          <div role="status">
            <div className="mx-auto h-8 w-8 animate-spin rounded-full border-4 border-blue-100 border-t-blue-600" />
            <h1 className="mt-5 text-xl font-bold text-slate-800">Đang đăng nhập</h1>
            <p className="mt-2 text-sm text-slate-500">Đang hoàn tất đăng nhập bằng Google…</p>
          </div>
        )}
      </section>
    </main>
  );
};
