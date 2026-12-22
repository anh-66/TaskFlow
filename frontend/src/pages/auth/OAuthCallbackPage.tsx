import { useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { authApi } from "../../api/auth";
import { normalizeError } from "../../api/client";
import { userApi } from "../../api/user";
import { useAuthStore } from "../../store/auth";
import { useLanguage } from "../../i18n/LanguageContext";

export const OAuthCallbackPage = () => {
  const { language, text, toggleLanguage, t } = useLanguage();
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
          ? text("Không thể đăng nhập bằng Google. Vui lòng thử lại.", "Could not sign in with Google. Please try again.")
          : text("Liên kết đăng nhập không hợp lệ hoặc đã hết hạn.", "This sign-in link is invalid or has expired.")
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
        setErrorMessage(language === "vi" ? normalizeError(error).message || "Đăng nhập bằng Google thất bại." : "Google sign-in failed.");
      }
    };

    void completeLogin();
  }, [navigate]);

  return (
    <main className="relative flex min-h-screen items-center justify-center bg-slate-50 px-4">
      <button type="button" onClick={toggleLanguage} aria-label={t("switchLanguage")} title={t("switchLanguage")} className="absolute right-5 top-5 inline-flex items-center gap-1 rounded-full p-2 text-sm font-semibold text-slate-600 hover:bg-white">
        <span aria-hidden="true">◎</span>{language.toUpperCase()}
      </button>
      <section className="w-full max-w-md rounded-2xl bg-white p-8 text-center shadow-lg shadow-slate-200/60">
        {errorMessage ? (
          <>
            <h1 className="text-xl font-bold text-slate-800">{text("Không thể đăng nhập", "Sign-in failed")}</h1>
            <p role="alert" className="mt-3 text-sm text-red-600">{errorMessage}</p>
            <Link
              to="/login"
              className="mt-6 inline-flex rounded-xl bg-blue-600 px-5 py-3 font-semibold text-white transition hover:bg-blue-700"
            >
              {text("Quay lại đăng nhập", "Back to sign in")}
            </Link>
          </>
        ) : (
          <div role="status">
            <div className="mx-auto h-8 w-8 animate-spin rounded-full border-4 border-blue-100 border-t-blue-600" />
            <h1 className="mt-5 text-xl font-bold text-slate-800">{text("Đang đăng nhập", "Signing in")}</h1>
            <p className="mt-2 text-sm text-slate-500">{text("Đang hoàn tất đăng nhập bằng Google…", "Completing Google sign-in…")}</p>
          </div>
        )}
      </section>
    </main>
  );
};
