import type { ReactNode } from "react";
import { useLanguage } from "../../i18n/LanguageContext";

interface AuthLayoutProps {
  title: string;
  subtitle: string;
  children: ReactNode;
}

const CheckIcon = ({ className = "" }: { className?: string }) => (
  <svg
    xmlns="http://www.w3.org/2000/svg"
    width="32"
    height="32"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    strokeWidth="3"
    strokeLinecap="round"
    strokeLinejoin="round"
    className={className}
    aria-hidden="true"
  >
    <path d="M20 6 9 17l-5-5" />
  </svg>
);

const AuthIllustration = ({ label }: { label: string }) => (
  <svg
    viewBox="0 0 440 250"
    className="h-auto w-full max-w-[440px]"
    role="img"
    aria-label={label}
  >
    <defs>
      <linearGradient id="task-card" x1="0" x2="1" y1="0" y2="1">
        <stop offset="0" stopColor="#fff" />
        <stop offset="1" stopColor="#eaf1ff" />
      </linearGradient>
      <linearGradient id="clock-face" x1="0" x2="1" y1="0" y2="1">
        <stop offset="0" stopColor="#76b4ff" />
        <stop offset="1" stopColor="#1761ef" />
      </linearGradient>
    </defs>
    <ellipse cx="225" cy="224" rx="202" ry="17" fill="#b9cffb" opacity=".32" />
    <g transform="rotate(-7 216 135)">
      <rect x="95" y="38" width="236" height="178" rx="22" fill="#a8c8ff" opacity=".42" />
      <rect x="108" y="28" width="224" height="178" rx="20" fill="url(#task-card)" stroke="#d7e5ff" strokeWidth="3" />
      {[0, 1, 2].map((row) => (
        <g key={row} transform={`translate(0 ${row * 42})`}>
          <circle cx="151" cy="78" r="15" fill="#5c9bfa" />
          <path d="m144 78 5 5 10-11" fill="none" stroke="#fff" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" />
          <rect x="179" y="69" width="112" height="8" rx="4" fill="#d9e4fa" />
          <rect x="179" y="83" width="72" height="7" rx="3.5" fill="#e5ecfb" />
        </g>
      ))}
    </g>
    <g>
      <circle cx="321" cy="168" r="49" fill="#fff" opacity=".8" />
      <circle cx="321" cy="164" r="43" fill="url(#clock-face)" />
      <circle cx="321" cy="164" r="32" fill="#fff" />
      <path d="M321 143v22l15 10" fill="none" stroke="#3479ec" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round" />
      <circle cx="321" cy="164" r="4" fill="#3479ec" />
    </g>
    <g>
      <path d="M53 195c-6-27 4-50 24-64 4 25-2 48-24 64Z" fill="#45c5a3" />
      <path d="M56 194c-24-9-35-27-33-50 23 9 37 25 33 50Z" fill="#36b995" />
      <path d="M60 196c13-23 31-31 50-26-12 21-28 31-50 26Z" fill="#57d2ac" />
      <path d="m37 194 51 0-7 33c-1 5-5 8-10 8H54c-5 0-9-3-10-8Z" fill="#fff" stroke="#d9e5fb" strokeWidth="3" />
    </g>
  </svg>
);

export const AuthLayout = ({ title, subtitle, children }: AuthLayoutProps) => {
  const { language, toggleLanguage, t, text } = useLanguage();
  return (
  <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-[#f3f6ff] px-4 py-8 sm:px-8 lg:py-12">
    <button type="button" onClick={toggleLanguage} aria-label={t("switchLanguage")} title={t("switchLanguage")} className="absolute right-5 top-5 z-20 inline-flex items-center gap-1 rounded-full p-2 text-sm font-semibold text-slate-600 hover:bg-white/80">
      <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true"><path strokeLinecap="round" strokeWidth={1.8} d="M3 12h18M12 3a15 15 0 010 18M12 3a15 15 0 000 18" /></svg>
      {language.toUpperCase()}
    </button>
    <div className="pointer-events-none absolute -right-36 -top-56 h-[440px] w-[440px] rounded-full border-[64px] border-blue-100/60" />
    <div className="pointer-events-none absolute -bottom-64 -left-48 h-[470px] w-[650px] rounded-[50%] bg-gradient-to-tr from-blue-200/60 to-blue-50/20" />
    <div className="pointer-events-none absolute -left-28 -top-40 h-[360px] w-[360px] rounded-full bg-white/70 blur-3xl" />

    <div className="relative z-10 grid w-full max-w-[1136px] items-center gap-8 lg:grid-cols-[minmax(0,1fr)_496px] lg:gap-16">
      <section className="hidden px-2 lg:block" aria-label={text("Giới thiệu TaskFlow", "About TaskFlow")}>
        <div className="mb-9 flex items-center gap-4">
          <span className="flex h-[50px] w-[50px] items-center justify-center rounded-xl bg-gradient-to-br from-blue-500 to-blue-700 text-white shadow-lg shadow-blue-200">
            <CheckIcon />
          </span>
          <span className="text-[30px] font-bold tracking-tight text-[#17294e]">
            Task<span className="text-blue-600">Flow</span>
          </span>
        </div>

        <h1 className="max-w-[510px] text-[44px] font-bold leading-[1.13] tracking-tight text-[#17294e] xl:text-[48px]">
          {text("Sắp xếp công việc,", "Organize your work,")}
          <span className="relative mt-1 block w-fit text-blue-600">
            {text("hoàn thành nhiều hơn", "get more done")}
            <span className="absolute -bottom-1 left-[56%] h-[3px] w-28 -rotate-2 rounded-full bg-blue-400" />
          </span>
        </h1>
        <p className="mt-7 max-w-[370px] text-[18px] leading-7 text-slate-500">
          {text("Lên kế hoạch, theo dõi tiến độ và hoàn thành công việc dễ dàng hơn.", "Plan, track progress, and get your work done with ease.")}
        </p>
        <div className="mt-7">
          <AuthIllustration label={text("Minh họa danh sách công việc và đồng hồ", "Task list and clock illustration")} />
        </div>
      </section>

      <section className="mx-auto w-full max-w-[496px] rounded-[22px] border border-blue-100/80 bg-white/90 p-6 shadow-[0_12px_35px_rgba(54,91,165,0.12)] backdrop-blur sm:p-9 lg:p-11">
        <div className="mb-7 text-center sm:mb-8">
          <div className="mb-5 flex items-center justify-center gap-2 lg:hidden">
            <span className="flex h-10 w-10 items-center justify-center rounded-lg bg-gradient-to-br from-blue-500 to-blue-700 text-white">
              <CheckIcon className="h-6 w-6" />
            </span>
            <span className="text-2xl font-bold tracking-tight text-[#17294e]">
              Task<span className="text-blue-600">Flow</span>
            </span>
          </div>
          <h2 className="text-[26px] font-bold tracking-tight text-[#17294e] sm:text-[30px]">
            {title}
          </h2>
          <p className="mt-2 text-[15px] leading-6 text-slate-600">{subtitle}</p>
        </div>
        {children}
      </section>
    </div>
  </main>
  );
};
