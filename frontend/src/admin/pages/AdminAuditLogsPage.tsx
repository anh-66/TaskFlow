import { useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { useSearchParams } from "react-router-dom";
import { adminUserApi, type AdminAuditFilters } from "../../api/admin";
import { normalizeError } from "../../api/client";
import { useUserNames } from "../../hooks/useUserNames";
import { useLanguage } from "../../i18n/LanguageContext";

const PAGE_SIZES = [20, 50, 100];

export default function AdminAuditLogsPage() {
  const { language, text } = useLanguage();
  const [params, setParams] = useSearchParams();
  const queryString = params.toString();
  const filters = useMemo(() => parseFilters(params), [queryString]);
  const logsQuery = useQuery({
    queryKey: ["admin-audit-logs", queryString],
    queryFn: () => adminUserApi.listAuditLogs(filters),
  });
  const logs = logsQuery.data?.content ?? [];
  const { getName } = useUserNames(logs.flatMap((log) => [log.adminUserId, log.targetId]));

  const changeFilter = (key: string, value: string) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    next.set("page", "0");
    setParams(next, { replace: true });
  };
  const changePage = (page: number) => {
    const next = new URLSearchParams(params);
    next.set("page", String(page));
    setParams(next, { replace: true });
  };

  return (
    <section className="space-y-6">
      <header>
        <p className="text-sm font-semibold uppercase tracking-wider text-blue-700">{text("Admin · chỉ đọc", "Admin · read only")}</p>
        <h1 className="mt-1 text-2xl font-bold text-slate-950">{text("Nhật ký hoạt động", "Audit log")}</h1>
        <p className="mt-1 text-sm text-slate-500">{text("Các thao tác quản trị được ghi nhận để truy vết.", "Administrative actions are recorded for auditing.")}</p>
      </header>

      <div className="grid gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 xl:grid-cols-4">
        <label className="text-sm font-medium">Admin ID
          <input value={filters.adminUserId ?? ""} onChange={(event) => changeFilter("adminUserId", event.target.value)} placeholder={text("UUID admin", "Admin UUID")} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Hành động", "Action")}
          <select value={filters.action ?? ""} onChange={(event) => changeFilter("action", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="">{text("Tất cả", "All")}</option><option value="USER_LOCKED">USER_LOCKED</option><option value="USER_UNLOCKED">USER_UNLOCKED</option>
          </select>
        </label>
        <label className="text-sm font-medium">{text("Loại đối tượng", "Target type")}
          <input value={filters.targetType ?? ""} onChange={(event) => changeFilter("targetType", event.target.value)} placeholder="USER" className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Từ ngày", "From date")}
          <input type="date" value={filters.createdFrom ?? ""} onChange={(event) => changeFilter("createdFrom", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Đến ngày", "To date")}
          <input type="date" value={filters.createdTo ?? ""} onChange={(event) => changeFilter("createdTo", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium">{text("Số dòng", "Rows")}
          <select value={filters.size} onChange={(event) => changeFilter("size", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            {PAGE_SIZES.map((size) => <option key={size} value={size}>{size}</option>)}
          </select>
        </label>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {logsQuery.isLoading ? (
          <p role="status" className="p-8 text-center text-sm text-slate-500">{text("Đang tải nhật ký...", "Loading audit log...")}</p>
        ) : logsQuery.isError ? (
          <p role="alert" className="p-8 text-center text-sm text-red-700">
            {language === "vi" ? normalizeError(logsQuery.error).message || "Không thể tải nhật ký." : "Could not load the audit log."}
          </p>
        ) : logs.length === 0 ? (
          <p className="p-8 text-center text-sm text-slate-500">{text("Chưa có hoạt động phù hợp.", "No matching activity.")}</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-[760px] w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                <tr><th className="px-4 py-3">{text("Thời điểm", "Time")}</th><th className="px-4 py-3">Admin</th><th className="px-4 py-3">{text("Hành động", "Action")}</th><th className="px-4 py-3">{text("Đối tượng", "Target")}</th><th className="px-4 py-3">{text("Chi tiết", "Details")}</th></tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {logs.map((log) => (
                  <tr key={log.id} className="align-top">
                    <td className="whitespace-nowrap px-4 py-3 text-slate-600">{formatDate(log.createdAt, language)}</td>
                    <td className="px-4 py-3 font-medium text-slate-800">{getName(log.adminUserId)}</td>
                    <td className="px-4 py-3"><span className="rounded bg-blue-50 px-2 py-1 text-xs font-semibold text-blue-800">{log.action}</span></td>
                    <td className="px-4 py-3 text-slate-700">
                      <span className="font-medium">{log.targetType}</span>
                      <span className="block text-xs text-slate-500">{log.targetId ? getName(log.targetId) : "—"}</span>
                    </td>
                    <td className="max-w-sm whitespace-pre-wrap break-words px-4 py-3 text-slate-600">{log.details || "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {logsQuery.data && (
          <footer className="flex items-center justify-between border-t border-slate-200 px-4 py-3 text-sm text-slate-500">
            <span>{text("Trang", "Page")} {filters.page + 1} / {Math.max(logsQuery.data.totalPages, 1)}</span>
            <div className="flex gap-2">
              <button type="button" disabled={filters.page === 0} onClick={() => changePage(filters.page - 1)} className="rounded border px-3 py-1.5 disabled:opacity-40">{text("Trước", "Previous")}</button>
              <button type="button" disabled={filters.page + 1 >= logsQuery.data.totalPages} onClick={() => changePage(filters.page + 1)} className="rounded border px-3 py-1.5 disabled:opacity-40">{text("Tiếp", "Next")}</button>
            </div>
          </footer>
        )}
      </div>
    </section>
  );
}

function parseFilters(params: URLSearchParams): AdminAuditFilters {
  const page = Number.parseInt(params.get("page") ?? "0", 10);
  const size = Number.parseInt(params.get("size") ?? "20", 10);
  return {
    adminUserId: params.get("adminUserId") || undefined,
    action: params.get("action") || undefined,
    targetType: params.get("targetType") || undefined,
    createdFrom: params.get("createdFrom") || undefined,
    createdTo: params.get("createdTo") || undefined,
    page: Number.isFinite(page) && page >= 0 ? page : 0,
    size: PAGE_SIZES.includes(size) ? size : 20,
  };
}

function formatDate(value: string, language: "vi" | "en") {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(language === "vi" ? "vi-VN" : "en-US", { dateStyle: "medium", timeStyle: "short" }).format(date);
}
