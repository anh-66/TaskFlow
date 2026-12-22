import { useEffect, useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useNavigate, useSearchParams } from "react-router-dom";
import { adminReportApi, type AdminReportFilters, type SupportReportStatus } from "../../api/admin";
import { normalizeError } from "../../api/client";
import { useLanguage } from "../../i18n/LanguageContext";

const PAGE_SIZES = [20, 50, 100];

export default function AdminReportsPage() {
  const { language, text } = useLanguage();
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const queryString = params.toString();
  const filters = useMemo(() => parseReportFilters(params), [queryString]);
  const [searchText, setSearchText] = useState(filters.q ?? "");

  useEffect(() => setSearchText(filters.q ?? ""), [filters.q]);
  useEffect(() => {
    if (searchText.trim() === (filters.q ?? "")) return;
    const timer = window.setTimeout(() => updateParams(params, setParams, { q: searchText.trim(), page: "0" }), 300);
    return () => window.clearTimeout(timer);
  }, [searchText, filters.q, params, setParams]);

  const reports = useQuery({
    queryKey: ["admin-reports", queryString],
    queryFn: () => adminReportApi.listReports(filters),
  });

  const changeFilter = (key: string, value: string) => updateParams(params, setParams, { [key]: value, page: "0" });

  return (
    <section className="space-y-6">
      <header>
        <p className="text-sm font-semibold uppercase tracking-wider text-blue-700">Admin</p>
        <h1 className="mt-1 text-2xl font-bold text-slate-950">{text("Báo cáo sự cố", "Issue reports")}</h1>
        <p className="mt-1 text-sm text-slate-500">{text("Chỉ xem nội dung người dùng chủ động gửi.", "Review reports submitted by users.")}</p>
      </header>

      <div className="grid gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 xl:grid-cols-4">
        <label className="text-sm font-medium">{text("Tìm theo tiêu đề", "Search by title")}
          <input type="search" value={searchText} onChange={(event) => setSearchText(event.target.value)} placeholder={text("Từ khóa", "Keyword")} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Trạng thái", "Status")}
          <select value={filters.status ?? ""} onChange={(event) => changeFilter("status", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="">{text("Tất cả", "All")}</option>
            <option value="OPEN">{text("Mới", "Open")}</option><option value="IN_PROGRESS">{text("Đang xử lý", "In progress")}</option>
            <option value="RESOLVED">{text("Đã giải quyết", "Resolved")}</option><option value="REJECTED">{text("Đã từ chối", "Rejected")}</option>
          </select>
        </label>
        <label className="text-sm font-medium">{text("Loại", "Type")}
          <select value={filters.type ?? ""} onChange={(event) => changeFilter("type", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="">{text("Tất cả", "All")}</option>
            <option value="BUG">BUG</option><option value="FEEDBACK">FEEDBACK</option>
            <option value="ABUSE">ABUSE</option><option value="OTHER">OTHER</option>
          </select>
        </label>
        <label className="text-sm font-medium">{text("Được gán cho (admin ID)", "Assigned to (admin ID)")}
          <input value={filters.assignedAdminId ?? ""} onChange={(event) => changeFilter("assignedAdminId", event.target.value)} placeholder="UUID" className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Tạo từ", "Created from")}
          <input type="date" value={filters.createdFrom ?? ""} onChange={(event) => changeFilter("createdFrom", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Tạo đến", "Created to")}
          <input type="date" value={filters.createdTo ?? ""} onChange={(event) => changeFilter("createdTo", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Sắp xếp", "Sort by")}
          <select value={filters.sort} onChange={(event) => changeFilter("sort", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="createdAt">{text("Ngày tạo", "Created date")}</option><option value="updatedAt">{text("Cập nhật", "Updated date")}</option>
          </select>
        </label>
        <label className="text-sm font-medium">{text("Số dòng", "Rows")}
          <select value={filters.size} onChange={(event) => changeFilter("size", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            {PAGE_SIZES.map((size) => <option key={size} value={size}>{size}</option>)}
          </select>
        </label>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {reports.isLoading ? (
          <p role="status" className="p-8 text-center text-sm text-slate-500">{text("Đang tải báo cáo...", "Loading reports...")}</p>
        ) : reports.isError ? (
          <div className="p-8 text-center text-sm text-red-700" role="alert">
            {language === "vi" ? normalizeError(reports.error).message || "Không thể tải báo cáo." : "Could not load reports."}
          </div>
        ) : reports.data?.content.length === 0 ? (
          <p className="p-8 text-center text-sm text-slate-500">{text("Không có báo cáo phù hợp.", "No matching reports.")}</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-[700px] w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                <tr><th className="px-4 py-3">{text("Báo cáo", "Report")}</th><th className="px-4 py-3">{text("Loại", "Type")}</th><th className="px-4 py-3">{text("Trạng thái", "Status")}</th><th className="px-4 py-3">{text("Admin được gán", "Assigned admin")}</th><th className="px-4 py-3">{text("Ngày tạo", "Created")}</th></tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {reports.data?.content.map((report) => (
                  <tr key={report.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <button type="button" onClick={() => navigate(`/admin/reports/${report.id}`)} className="text-left font-medium text-blue-700 hover:underline">{report.title}</button>
                      <p className="mt-1 text-xs text-slate-500">{text("Người gửi:", "Reporter:")} {shortId(report.reporterUserId)}</p>
                    </td>
                    <td className="px-4 py-3 text-slate-600">{report.type}</td>
                    <td className="px-4 py-3"><ReportStatusBadge status={report.status} /></td>
                    <td className="px-4 py-3 text-slate-600">{report.assignedAdminId ? shortId(report.assignedAdminId) : text("Chưa gán", "Unassigned")}</td>
                    <td className="px-4 py-3 text-slate-600">{new Date(report.createdAt).toLocaleDateString(language === "vi" ? "vi-VN" : "en-US")}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {reports.data && (
          <footer className="flex items-center justify-between border-t border-slate-200 px-4 py-3 text-sm text-slate-500">
            <span>{text("Trang", "Page")} {filters.page + 1} / {Math.max(reports.data.totalPages, 1)}</span>
            <div className="flex gap-2">
              <button type="button" disabled={filters.page === 0} onClick={() => changeFilter("page", String(filters.page - 1))} className="rounded border px-3 py-1.5 disabled:opacity-40">{text("Trước", "Previous")}</button>
              <button type="button" disabled={filters.page + 1 >= reports.data.totalPages} onClick={() => changeFilter("page", String(filters.page + 1))} className="rounded border px-3 py-1.5 disabled:opacity-40">{text("Tiếp", "Next")}</button>
            </div>
          </footer>
        )}
      </div>
    </section>
  );
}

export function ReportStatusBadge({ status }: { status: SupportReportStatus }) {
  const { text } = useLanguage();
  const styles: Record<SupportReportStatus, string> = {
    OPEN: "bg-amber-50 text-amber-800",
    IN_PROGRESS: "bg-blue-50 text-blue-800",
    RESOLVED: "bg-emerald-50 text-emerald-800",
    REJECTED: "bg-slate-100 text-slate-700",
  };
  const labels: Record<SupportReportStatus, [string, string]> = {
    OPEN: ["Mới", "Open"], IN_PROGRESS: ["Đang xử lý", "In progress"],
    RESOLVED: ["Đã giải quyết", "Resolved"], REJECTED: ["Đã từ chối", "Rejected"],
  };
  return <span className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${styles[status]}`}>{text(...labels[status])}</span>;
}

function parseReportFilters(params: URLSearchParams): AdminReportFilters {
  const page = Number.parseInt(params.get("page") ?? "0", 10);
  const size = Number.parseInt(params.get("size") ?? "20", 10);
  const status = params.get("status");
  const type = params.get("type");
  const sort = params.get("sort");
  return {
    status: status === "OPEN" || status === "IN_PROGRESS" || status === "RESOLVED" || status === "REJECTED" ? status : undefined,
    type: type === "BUG" || type === "FEEDBACK" || type === "ABUSE" || type === "OTHER" ? type : undefined,
    createdFrom: params.get("createdFrom") || undefined,
    createdTo: params.get("createdTo") || undefined,
    q: params.get("q") || undefined,
    assignedAdminId: params.get("assignedAdminId") || undefined,
    page: Number.isFinite(page) && page >= 0 ? page : 0,
    size: PAGE_SIZES.includes(size) ? size : 20,
    sort: sort === "updatedAt" ? "updatedAt" : "createdAt",
  };
}

function updateParams(current: URLSearchParams, setParams: (params: URLSearchParams, options?: { replace?: boolean }) => void, values: Record<string, string>) {
  const next = new URLSearchParams(current);
  Object.entries(values).forEach(([key, value]) => value ? next.set(key, value) : next.delete(key));
  setParams(next, { replace: true });
}

function shortId(id: string) {
  return `${id.slice(0, 8)}…`;
}
