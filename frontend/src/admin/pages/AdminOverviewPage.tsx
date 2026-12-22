import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { adminReportApi, adminUserApi } from "../../api/admin";
import { normalizeError } from "../../api/client";
import { useLanguage } from "../../i18n/LanguageContext";

const DAY_OPTIONS = [7, 30, 90] as const;

export default function AdminOverviewPage() {
  const { language, text } = useLanguage();
  const [days, setDays] = useState<(typeof DAY_OPTIONS)[number]>(30);
  const userStats = useQuery({
    queryKey: ["admin-user-stats", days],
    queryFn: () => adminUserApi.getUserStats(days),
  });
  const reportStats = useQuery({
    queryKey: ["admin-report-stats"],
    queryFn: adminReportApi.getStats,
  });

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-sm font-semibold uppercase tracking-wider text-blue-700">Admin</p>
          <h1 className="mt-1 text-2xl font-bold text-slate-950">{text("Tổng quan", "Overview")}</h1>
          <p className="mt-1 text-sm text-slate-500">{text("Chỉ số tài khoản và báo cáo do người dùng gửi.", "Account and user report statistics.")}</p>
        </div>
        <label className="text-sm font-medium text-slate-700">
          {text("Khoảng biểu đồ", "Chart range")}
          <select
            value={days}
            onChange={(event) => setDays(Number(event.target.value) as (typeof DAY_OPTIONS)[number])}
            className="ml-2 rounded-lg border border-slate-300 bg-white px-3 py-2"
          >
            {DAY_OPTIONS.map((option) => <option key={option} value={option}>{option} {text("ngày", "days")}</option>)}
          </select>
        </label>
      </header>

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <MetricCard title={text("Tổng người dùng", "Total users")} query={userStats} value={(data) => data.total} language={language} text={text} />
        <MetricCard title={text("Đang hoạt động", "Active")} query={userStats} value={(data) => data.active} language={language} text={text} />
        <MetricCard title={text("Đã khóa", "Locked")} query={userStats} value={(data) => data.locked} language={language} text={text} />
        <MetricCard title={text("Người dùng mới · 7 ngày", "New users · 7 days")} query={userStats} value={(data) => data.new7d} language={language} text={text} />
        <MetricCard title={text("Báo cáo đang mở", "Open reports")} query={reportStats} value={(data) => data.byStatus.OPEN} language={language} text={text} />
        <MetricCard title={text("Mở quá 7 ngày", "Open for over 7 days")} query={reportStats} value={(data) => data.openOlderThan7Days} language={language} text={text} />
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:p-6">
        <div className="mb-5">
          <h2 className="text-lg font-semibold text-slate-950">{text("Lượt đăng ký theo ngày", "Daily sign-ups")}</h2>
          <p className="text-sm text-slate-500">{text(`Số tài khoản mới trong ${days} ngày gần nhất.`, `${days} day(s) of new accounts.`)}</p>
        </div>
        {userStats.isLoading ? (
          <div className="h-64 animate-pulse rounded-lg bg-slate-100" role="status">{text("Đang tải biểu đồ...", "Loading chart...")}</div>
        ) : userStats.isError ? (
          <ErrorPanel error={userStats.error} fallback={text("Không thể tải dữ liệu đăng ký.", "Could not load sign-up data.")} language={language} />
        ) : !userStats.data ? (
          <p className="py-12 text-center text-sm text-slate-500">{text("Không có dữ liệu biểu đồ.", "No chart data available.")}</p>
        ) : (
          <SignupChart points={userStats.data.signupsPerDay} language={language} text={text} />
        )}
      </section>

      <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50 p-5 text-sm text-slate-500">
        {text("Số liệu tổ chức và dự án sẽ được bổ sung sau.", "Organization and project statistics will be added later.")}
      </div>
    </section>
  );
}

type StatsQuery<T> = {
  data: T | undefined;
  isLoading: boolean;
  isError: boolean;
  error: unknown;
};

function MetricCard<T>({
  title,
  query,
  value,
  language,
  text,
}: {
  title: string;
  query: StatsQuery<T>;
  value: (data: T) => number;
  language: "vi" | "en";
  text: (vi: string, en: string) => string;
}) {
  return (
    <article className="min-h-32 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="text-sm font-medium text-slate-500">{title}</h2>
      {query.isLoading ? (
        <div className="mt-4 h-8 w-24 animate-pulse rounded bg-slate-100" role="status" />
      ) : query.isError || !query.data ? (
        <p className="mt-4 text-sm text-red-700">{errorMessage(query.error, text("Không tải được số liệu.", "Could not load statistics."), language)}</p>
      ) : (
        <p className="mt-3 text-3xl font-bold tracking-tight text-slate-950">{value(query.data).toLocaleString(language === "vi" ? "vi-VN" : "en-US")}</p>
      )}
    </article>
  );
}

function SignupChart({ points, language, text }: { points: Array<{ date: string; count: number }>; language: "vi" | "en"; text: (vi: string, en: string) => string }) {
  const width = 720;
  const height = 280;
  const margin = { top: 16, right: 18, bottom: 52, left: 58 };
  const plotWidth = width - margin.left - margin.right;
  const plotHeight = height - margin.top - margin.bottom;
  const maximum = Math.max(1, ...points.map((point) => point.count));
  const coordinates = points.map((point, index) => ({
    ...point,
    x: margin.left + (points.length <= 1 ? plotWidth / 2 : (index / (points.length - 1)) * plotWidth),
    y: margin.top + plotHeight - (point.count / maximum) * plotHeight,
  }));
  const polyline = coordinates.map((point) => `${point.x},${point.y}`).join(" ");
  const labels = coordinates.filter((_, index) =>
    index === 0 || index === coordinates.length - 1 || index % Math.ceil(coordinates.length / 6) === 0
  );

  if (points.length === 0) {
    return <p className="py-12 text-center text-sm text-slate-500">{text("Chưa có dữ liệu đăng ký.", "No sign-up data yet.")}</p>;
  }

  return (
    <div className="overflow-x-auto">
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label={text("Biểu đồ số lượt đăng ký theo ngày", "Daily sign-up chart")} className="h-auto min-w-[560px] w-full">
        <title>{text("Biểu đồ số lượt đăng ký theo ngày", "Daily sign-up chart")}</title>
        <text x="16" y={margin.top + plotHeight / 2} transform={`rotate(-90 16 ${margin.top + plotHeight / 2})`} className="fill-slate-600 text-[12px]">{text("Số đăng ký", "Sign-ups")}</text>
        {[0, 0.5, 1].map((fraction) => {
          const y = margin.top + plotHeight * fraction;
          const value = Math.round(maximum * (1 - fraction));
          return (
            <g key={fraction}>
              <line x1={margin.left} y1={y} x2={width - margin.right} y2={y} className="stroke-slate-200" />
              <text x={margin.left - 10} y={y + 4} textAnchor="end" className="fill-slate-500 text-[11px]">{value}</text>
            </g>
          );
        })}
        <polyline points={polyline} fill="none" className="stroke-blue-600" strokeWidth="3" strokeLinejoin="round" strokeLinecap="round" />
        {coordinates.map((point) => <circle key={point.date} cx={point.x} cy={point.y} r="3" className="fill-blue-600" />)}
        {labels.map((point) => (
          <text key={point.date} x={point.x} y={height - 24} textAnchor="middle" className="fill-slate-500 text-[10px]">
            {formatChartDate(point.date, language)}
          </text>
        ))}
        <text x={width / 2} y={height - 5} textAnchor="middle" className="fill-slate-600 text-[12px]">{text("Ngày", "Date")}</text>
      </svg>
    </div>
  );
}

function formatChartDate(value: string, language: "vi" | "en") {
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat(language === "vi" ? "vi-VN" : "en-US", { day: "2-digit", month: "2-digit" }).format(date);
}

function ErrorPanel({ error, fallback, language }: { error: unknown; fallback: string; language: "vi" | "en" }) {
  return <p className="rounded-lg bg-red-50 p-4 text-sm text-red-800" role="alert">{errorMessage(error, fallback, language)}</p>;
}

function errorMessage(error: unknown, fallback: string, language: "vi" | "en") {
  const normalized = normalizeError(error);
  if (normalized.status === 403) return language === "vi" ? "Bạn không có quyền xem thống kê này." : "You cannot view these statistics.";
  return language === "vi" ? normalized.message || fallback : fallback;
}
