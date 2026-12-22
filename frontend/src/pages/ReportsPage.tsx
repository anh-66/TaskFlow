import { useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { supportReportApi } from "../api/support";
import type { SupportReportStatus } from "../api/admin";
import { normalizeError } from "../api/client";
import { useLanguage } from "../i18n/LanguageContext";

const STATUSES: SupportReportStatus[] = ["OPEN", "IN_PROGRESS", "RESOLVED", "REJECTED"];

export default function ReportsPage() {
  const { language, text } = useLanguage();
  const [params, setParams] = useSearchParams();
  const queryString = params.toString();
  const status = asStatus(params.get("status"));
  const page = parsePage(params.get("page"));
  const size = parsePage(params.get("size")) || 20;
  const queryParams = useMemo(() => ({ status, page, size }), [status, page, size]);
  const reports = useQuery({
    queryKey: ["my-reports", queryString],
    queryFn: () => supportReportApi.listMine(queryParams),
  });

  const changeFilter = (value: string) => {
    const next = new URLSearchParams(params);
    if (value) next.set("status", value);
    else next.delete("status");
    next.set("page", "0");
    setParams(next, { replace: true });
  };
  const changePage = (nextPage: number) => {
    const next = new URLSearchParams(params);
    next.set("page", String(nextPage));
    setParams(next, { replace: true });
  };

  return (
    <section className="mx-auto max-w-5xl space-y-6">
      <header className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-sm font-semibold uppercase tracking-wider text-indigo-700">{text("Hỗ trợ", "Support")}</p>
          <h1 className="mt-1 text-2xl font-bold text-slate-950">{text("Báo cáo của tôi", "My reports")}</h1>
          <p className="mt-1 text-sm text-slate-500">{text("Theo dõi phản hồi cho các báo cáo bạn đã gửi.", "Track updates on the reports you have submitted.")}</p>
        </div>
        <label className="text-sm font-medium text-slate-700">
          {text("Trạng thái", "Status")}
          <select value={status ?? ""} onChange={(event) => changeFilter(event.target.value)} className="ml-2 rounded-lg border border-slate-300 bg-white px-3 py-2">
            <option value="">{text("Tất cả", "All")}</option>
            {STATUSES.map((item) => <option key={item} value={item}>{reportStatusLabel(item, text)}</option>)}
          </select>
        </label>
      </header>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {reports.isLoading ? (
          <p role="status" className="p-8 text-center text-sm text-slate-500">{text("Đang tải báo cáo...", "Loading reports...")}</p>
        ) : reports.isError ? (
          <p role="alert" className="p-8 text-center text-sm text-red-700">{userError(reports.error, language)}</p>
        ) : reports.data?.content.length === 0 ? (
          <div className="p-8 text-center">
            <p className="text-sm text-slate-500">{text("Bạn chưa gửi báo cáo nào.", "You have not submitted any reports yet.")}</p>
          </div>
        ) : (
          <ul className="divide-y divide-slate-100">
            {reports.data?.content.map((report) => (
              <li key={report.id} className="flex flex-col gap-2 p-4 sm:flex-row sm:items-center sm:justify-between sm:px-5">
                <div>
                  <Link to={`/reports/${report.id}`} className="font-semibold text-indigo-700 hover:underline">{text("Báo cáo", "Report")} #{report.id.slice(0, 8)}</Link>
                  <p className="mt-1 text-xs text-slate-500">{text("Gửi lúc", "Submitted")} {formatDate(report.createdAt, language)}</p>
                </div>
                <ReportStatus status={report.status} />
              </li>
            ))}
          </ul>
        )}
        {reports.data && (
          <footer className="flex items-center justify-between border-t border-slate-200 px-4 py-3 text-sm text-slate-500">
            <span>{text("Trang", "Page")} {page + 1} / {Math.max(reports.data.totalPages, 1)}</span>
            <div className="flex gap-2">
              <button type="button" disabled={page === 0} onClick={() => changePage(page - 1)} className="rounded border px-3 py-1.5 disabled:opacity-40">{text("Trước", "Previous")}</button>
              <button type="button" disabled={page + 1 >= reports.data.totalPages} onClick={() => changePage(page + 1)} className="rounded border px-3 py-1.5 disabled:opacity-40">{text("Tiếp", "Next")}</button>
            </div>
          </footer>
        )}
      </div>
    </section>
  );
}

export function ReportStatus({ status }: { status: SupportReportStatus }) {
  const { text } = useLanguage();
  const styles: Record<SupportReportStatus, string> = {
    OPEN: "bg-amber-50 text-amber-800",
    IN_PROGRESS: "bg-blue-50 text-blue-800",
    RESOLVED: "bg-emerald-50 text-emerald-800",
    REJECTED: "bg-slate-100 text-slate-700",
  };
  return <span className={`inline-flex w-fit rounded-full px-2.5 py-1 text-xs font-semibold ${styles[status]}`}>{reportStatusLabel(status, text)}</span>;
}

function reportStatusLabel(status: SupportReportStatus, text: (vietnamese: string, english: string) => string) {
  const labels: Record<SupportReportStatus, [string, string]> = {
    OPEN: ["Mới", "Open"], IN_PROGRESS: ["Đang xử lý", "In progress"],
    RESOLVED: ["Đã giải quyết", "Resolved"], REJECTED: ["Đã từ chối", "Rejected"],
  };
  return text(...labels[status]);
}

function asStatus(value: string | null): SupportReportStatus | undefined {
  return STATUSES.includes(value as SupportReportStatus) ? value as SupportReportStatus : undefined;
}

function parsePage(value: string | null) {
  const parsed = Number.parseInt(value ?? "0", 10);
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : 0;
}

function formatDate(value: string, language: "vi" | "en") {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(language === "vi" ? "vi-VN" : "en-US", { dateStyle: "medium", timeStyle: "short" }).format(date);
}

function userError(error: unknown, language: "vi" | "en") {
  const normalized = normalizeError(error);
  if (language === "en") return normalized.status === 403 ? "You cannot view these reports." : "Could not load your reports.";
  if (normalized.status === 403) return "Bạn không có quyền xem các báo cáo này.";
  return normalized.message || "Không thể tải báo cáo của bạn.";
}
