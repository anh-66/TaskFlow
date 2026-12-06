import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { adminReportApi, adminUserApi } from "../../api/admin";
import { normalizeError } from "../../api/client";

const DAY_OPTIONS = [7, 30, 90] as const;

export default function AdminOverviewPage() {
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
          <p className="text-sm font-semibold uppercase tracking-wider text-indigo-700">Admin</p>
          <h1 className="mt-1 text-2xl font-bold text-slate-950">Tổng quan</h1>
          <p className="mt-1 text-sm text-slate-500">Chỉ số tài khoản và báo cáo do người dùng gửi.</p>
        </div>
        <label className="text-sm font-medium text-slate-700">
          Khoảng biểu đồ
          <select
            value={days}
            onChange={(event) => setDays(Number(event.target.value) as (typeof DAY_OPTIONS)[number])}
            className="ml-2 rounded-lg border border-slate-300 bg-white px-3 py-2"
          >
            {DAY_OPTIONS.map((option) => <option key={option} value={option}>{option} ngày</option>)}
          </select>
        </label>
      </header>

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <MetricCard title="Tổng người dùng" query={userStats} value={(data) => data.total} />
        <MetricCard title="Đang hoạt động" query={userStats} value={(data) => data.active} />
        <MetricCard title="Đã khóa" query={userStats} value={(data) => data.locked} />
        <MetricCard title="Người dùng mới · 7 ngày" query={userStats} value={(data) => data.new7d} />
        <MetricCard title="Báo cáo đang mở" query={reportStats} value={(data) => data.byStatus.OPEN} />
        <MetricCard title="Mở quá 7 ngày" query={reportStats} value={(data) => data.openOlderThan7Days} />
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:p-6">
        <div className="mb-5">
          <h2 className="text-lg font-semibold text-slate-950">Lượt đăng ký theo ngày</h2>
          <p className="text-sm text-slate-500">Số tài khoản mới trong {days} ngày gần nhất.</p>
        </div>
        {userStats.isLoading ? (
          <div className="h-64 animate-pulse rounded-lg bg-slate-100" role="status">Đang tải biểu đồ...</div>
        ) : userStats.isError ? (
          <ErrorPanel error={userStats.error} fallback="Không thể tải dữ liệu đăng ký." />
        ) : !userStats.data ? (
          <p className="py-12 text-center text-sm text-slate-500">Không có dữ liệu biểu đồ.</p>
        ) : (
          <SignupChart points={userStats.data.signupsPerDay} />
        )}
      </section>

      <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50 p-5 text-sm text-slate-500">
        Số liệu tổ chức và dự án sẽ được bổ sung sau.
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
}: {
  title: string;
  query: StatsQuery<T>;
  value: (data: T) => number;
}) {
  return (
    <article className="min-h-32 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="text-sm font-medium text-slate-500">{title}</h2>
      {query.isLoading ? (
        <div className="mt-4 h-8 w-24 animate-pulse rounded bg-slate-100" role="status" />
      ) : query.isError || !query.data ? (
        <p className="mt-4 text-sm text-red-700">{errorMessage(query.error, "Không tải được số liệu.")}</p>
      ) : (
        <p className="mt-3 text-3xl font-bold tracking-tight text-slate-950">{value(query.data).toLocaleString("vi-VN")}</p>
      )}
    </article>
  );
}

function SignupChart({ points }: { points: Array<{ date: string; count: number }> }) {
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
    return <p className="py-12 text-center text-sm text-slate-500">Chưa có dữ liệu đăng ký.</p>;
  }

  return (
    <div className="overflow-x-auto">
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label="Biểu đồ số lượt đăng ký theo ngày" className="h-auto min-w-[560px] w-full">
        <title>Biểu đồ số lượt đăng ký theo ngày</title>
        <text x="16" y={margin.top + plotHeight / 2} transform={`rotate(-90 16 ${margin.top + plotHeight / 2})`} className="fill-slate-600 text-[12px]">Số đăng ký</text>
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
        <polyline points={polyline} fill="none" className="stroke-indigo-600" strokeWidth="3" strokeLinejoin="round" strokeLinecap="round" />
        {coordinates.map((point) => <circle key={point.date} cx={point.x} cy={point.y} r="3" className="fill-indigo-600" />)}
        {labels.map((point) => (
          <text key={point.date} x={point.x} y={height - 24} textAnchor="middle" className="fill-slate-500 text-[10px]">
            {formatChartDate(point.date)}
          </text>
        ))}
        <text x={width / 2} y={height - 5} textAnchor="middle" className="fill-slate-600 text-[12px]">Ngày</text>
      </svg>
    </div>
  );
}

function formatChartDate(value: string) {
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat("vi-VN", { day: "2-digit", month: "2-digit" }).format(date);
}

function ErrorPanel({ error, fallback }: { error: unknown; fallback: string }) {
  return <p className="rounded-lg bg-red-50 p-4 text-sm text-red-800" role="alert">{errorMessage(error, fallback)}</p>;
}

function errorMessage(error: unknown, fallback: string) {
  const normalized = normalizeError(error);
  if (normalized.status === 403) return "Bạn không có quyền xem thống kê này.";
  return normalized.message || fallback;
}
