import { useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useParams } from "react-router-dom";
import toast from "react-hot-toast";
import { adminReportApi, type AdminReportEvent, type AdminReportComment, type SupportReportStatus } from "../../api/admin";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { ReportStatusBadge } from "./AdminReportsPage";
import { useLanguage } from "../../i18n/LanguageContext";

const TRANSITIONS: Record<SupportReportStatus, SupportReportStatus[]> = {
  OPEN: ["IN_PROGRESS", "REJECTED"],
  IN_PROGRESS: ["RESOLVED", "REJECTED"],
  RESOLVED: ["IN_PROGRESS"],
  REJECTED: ["IN_PROGRESS"],
};

export default function AdminReportDetailPage() {
  const { language, text } = useLanguage();
  const { reportId = "" } = useParams();
  const queryClient = useQueryClient();
  const adminId = useAuthStore((state) => state.user?.id);
  const [nextStatus, setNextStatus] = useState<SupportReportStatus | "">("");
  const [resolutionNote, setResolutionNote] = useState("");
  const [comment, setComment] = useState("");
  const [internal, setInternal] = useState(false);
  const [pageError, setPageError] = useState("");

  const reportQuery = useQuery({
    queryKey: ["admin-report", reportId],
    queryFn: () => adminReportApi.getReport(reportId),
    enabled: Boolean(reportId),
  });
  const report = reportQuery.data;

  const refresh = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["admin-report", reportId] }),
      queryClient.invalidateQueries({ queryKey: ["admin-reports"] }),
      queryClient.invalidateQueries({ queryKey: ["admin-report-stats"] }),
    ]);
  };
  const mutation = useMutation({
    mutationFn: (patch: { status?: SupportReportStatus; assignedAdminId?: string | null; resolutionNote?: string | null }) =>
      adminReportApi.updateReport(reportId, patch),
    onSuccess: async () => {
      toast.success(text("Đã cập nhật báo cáo.", "Report updated."));
      setNextStatus("");
      setPageError("");
      await refresh();
    },
    onError: (error: unknown) => setPageError(apiErrorMessage(error, language)),
  });
  const commentMutation = useMutation({
    mutationFn: () => adminReportApi.addComment(reportId, { content: comment.trim(), internal }),
    onSuccess: async () => {
      setComment("");
      setPageError("");
      toast.success(internal ? text("Đã thêm ghi chú nội bộ.", "Internal note added.") : text("Đã gửi phản hồi.", "Reply sent."));
      await refresh();
    },
    onError: (error: unknown) => setPageError(apiErrorMessage(error, language)),
  });

  const timeline = useMemo(() => {
    if (!report) return [];
    return [
      ...report.events.map((event) => ({ kind: "event" as const, item: event })),
      ...report.comments.map((item) => ({ kind: "comment" as const, item })),
    ].sort((a, b) => a.item.createdAt.localeCompare(b.item.createdAt));
  }, [report]);
  const closesReport = nextStatus === "RESOLVED" || nextStatus === "REJECTED";
  const resolutionRequired = closesReport && !resolutionNote.trim();

  if (reportQuery.isLoading) return <p role="status" className="p-8 text-sm text-slate-500">{text("Đang tải báo cáo...", "Loading report...")}</p>;
  if (reportQuery.isError || !report) {
    return <p role="alert" className="rounded-lg bg-red-50 p-5 text-sm text-red-800">{apiErrorMessage(reportQuery.error, language)}</p>;
  }

  return (
    <section className="mx-auto max-w-5xl space-y-6">
      <Link to="/admin/reports" className="text-sm font-medium text-blue-700 hover:underline">← {text("Tất cả báo cáo", "All reports")}</Link>
      <header className="flex flex-col gap-4 rounded-xl border border-slate-200 bg-white p-5 shadow-sm sm:flex-row sm:items-start sm:justify-between sm:p-6">
        <div className="min-w-0">
          <p className="text-xs font-semibold uppercase tracking-wider text-blue-700">{report.type} · {shortId(report.id)}</p>
          <h1 className="mt-2 break-words text-2xl font-bold text-slate-950">{report.title}</h1>
          <div className="mt-3 flex flex-wrap items-center gap-2 text-sm text-slate-500">
            <ReportStatusBadge status={report.status} />
            <span>{text("Người gửi:", "Reporter:")} {shortId(report.reporterUserId)}</span>
            <span>{formatDate(report.createdAt, language)}</span>
          </div>
        </div>
        <button
          type="button"
          disabled={!adminId || report.assignedAdminId === adminId || mutation.isPending}
          onClick={() => adminId && mutation.mutate({ assignedAdminId: adminId })}
          className="shrink-0 rounded-lg border border-blue-200 px-4 py-2 text-sm font-semibold text-blue-700 hover:bg-blue-50 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {report.assignedAdminId === adminId ? text("Đã nhận xử lý", "Assigned to you") : text("Nhận xử lý", "Assign to me")}
        </button>
      </header>

      {pageError && <p className="rounded-lg bg-red-50 p-3 text-sm text-red-800" role="alert">{pageError}</p>}

      <div className="grid gap-6 lg:grid-cols-[minmax(0,1.5fr)_minmax(260px,1fr)]">
        <article className="space-y-6">
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">{text("Nội dung báo cáo", "Report description")}</h2>
            <p className="mt-3 whitespace-pre-wrap break-words text-sm leading-6 text-slate-700">{report.description}</p>
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">{text("Lịch sử và trao đổi", "History and discussion")}</h2>
            {timeline.length === 0 ? (
              <p className="mt-4 text-sm text-slate-500">{text("Chưa có hoạt động nào.", "No activity yet.")}</p>
            ) : (
              <ol className="mt-4 space-y-4">
                {timeline.map((entry) => (
                  <li key={`${entry.kind}-${entry.item.id}`} className="border-l-2 border-slate-200 pl-4">
                    {entry.kind === "event" ? (
                      <EventItem event={entry.item} language={language} text={text} />
                    ) : (
                      <CommentItem comment={entry.item} language={language} text={text} />
                    )}
                  </li>
                ))}
              </ol>
            )}
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">{text("Trả lời báo cáo", "Reply to report")}</h2>
            <label className="mt-3 block text-sm font-medium text-slate-700">
              {text("Nội dung", "Message")}
              <textarea value={comment} onChange={(event) => setComment(event.target.value)} maxLength={2000} rows={4} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" placeholder={text("Viết phản hồi...", "Write a reply...")} />
            </label>
            <label className="mt-3 inline-flex items-center gap-2 text-sm text-slate-700">
              <input type="checkbox" checked={internal} onChange={(event) => setInternal(event.target.checked)} />
              {text("Chỉ admin thấy (ghi chú nội bộ)", "Visible to admins only (internal note)")}
            </label>
            <div className="mt-4 flex items-center justify-between">
              <span className="text-xs text-slate-500">{comment.length}/2000</span>
              <button type="button" disabled={!comment.trim() || comment.length > 2000 || commentMutation.isPending} onClick={() => commentMutation.mutate()} className="rounded-lg bg-blue-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{text("Gửi phản hồi", "Send reply")}</button>
            </div>
          </section>
        </article>

        <aside className="space-y-6">
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">{text("Ngữ cảnh đính kèm", "Attached context")}</h2>
            <dl className="mt-4 space-y-4 text-sm">
              <ContextValue label={text("URL trang", "Page URL")} value={report.pageUrl} text={text} />
              <ContextValue label="Organization ID" value={report.organizationId} text={text} />
              <ContextValue label="Project ID" value={report.projectId} text={text} />
            </dl>
          </section>
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">{text("Trạng thái", "Status")}</h2>
            <label className="mt-3 block text-sm font-medium text-slate-700">
              {text("Chuyển sang", "Change to")}
              <select value={nextStatus} onChange={(event) => { setNextStatus(event.target.value as SupportReportStatus | ""); setPageError(""); }} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2">
                <option value="">{text("Chọn trạng thái", "Select a status")}</option>
                {TRANSITIONS[report.status].map((status) => <option key={status} value={status}>{text(...({ OPEN: ["Mới", "Open"], IN_PROGRESS: ["Đang xử lý", "In progress"], RESOLVED: ["Đã giải quyết", "Resolved"], REJECTED: ["Đã từ chối", "Rejected"] } as Record<SupportReportStatus, [string, string]>)[status])}</option>)}
              </select>
            </label>
            {closesReport && (
              <label className="mt-3 block text-sm font-medium text-slate-700">
                {text("Ghi chú xử lý", "Resolution note")} <span className="text-red-600">*</span>
                <textarea value={resolutionNote} onChange={(event) => setResolutionNote(event.target.value)} rows={3} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" />
              </label>
            )}
            {resolutionRequired && <p className="mt-2 text-xs text-red-700">{text("Cần ghi chú xử lý để đóng báo cáo.", "A resolution note is required to close this report.")}</p>}
            <button type="button" disabled={!nextStatus || resolutionRequired || mutation.isPending} onClick={() => nextStatus && mutation.mutate({ status: nextStatus, ...(closesReport ? { resolutionNote: resolutionNote.trim() } : {}) })} className="mt-4 w-full rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{text("Cập nhật trạng thái", "Update status")}</button>
          </section>
          {report.resolutionNote && (
            <section className="rounded-xl border border-emerald-200 bg-emerald-50 p-5">
              <h2 className="font-semibold text-emerald-900">{text("Ghi chú xử lý", "Resolution note")}</h2>
              <p className="mt-2 whitespace-pre-wrap break-words text-sm text-emerald-900">{report.resolutionNote}</p>
            </section>
          )}
        </aside>
      </div>
    </section>
  );
}

function EventItem({ event, language, text }: { event: AdminReportEvent; language: "vi" | "en"; text: (vi: string, en: string) => string }) {
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm font-semibold text-slate-800">{event.eventType.replaceAll("_", " ")}</p>
        <time className="text-xs text-slate-500">{formatDate(event.createdAt, language)}</time>
      </div>
      <p className="mt-1 text-xs text-slate-500">Admin {shortId(event.actorUserId)}</p>
      {(event.oldValue || event.newValue) && <p className="mt-1 break-words text-sm text-slate-700">{event.oldValue || "—"} → {event.newValue || "—"}</p>}
    </>
  );
}

function CommentItem({ comment, language, text }: { comment: AdminReportComment; language: "vi" | "en"; text: (vi: string, en: string) => string }) {
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm font-semibold text-slate-800">{comment.authorType === "ADMIN" ? "Admin" : text("Người gửi", "Reporter")} · {shortId(comment.authorUserId)}</p>
        <time className="text-xs text-slate-500">{formatDate(comment.createdAt, language)}</time>
      </div>
      {comment.internal && <span className="mt-2 inline-flex rounded bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-900">{text("Nội bộ · chỉ admin", "Internal · admin only")}</span>}
      <p className="mt-2 whitespace-pre-wrap break-words text-sm leading-6 text-slate-700">{comment.content}</p>
    </>
  );
}

function ContextValue({ label, value, text }: { label: string; value: string | null; text: (vi: string, en: string) => string }) {
  return <div><dt className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</dt><dd className="mt-1 break-all text-sm text-slate-800">{value || text("Không có", "None")}</dd></div>;
}

function apiErrorMessage(error: unknown, language: "vi" | "en") {
  const normalized = normalizeError(error);
  if (language === "en") {
    if (normalized.status === 403) return "You cannot manage this report.";
    if (normalized.status === 422) return "The status or resolution note is invalid.";
    if (normalized.status === 404) return "Report not found.";
    return "Could not update the report.";
  }
  if (normalized.status === 403) return "Bạn không có quyền xử lý báo cáo này.";
  if (normalized.status === 422) return normalized.message || "Trạng thái hoặc ghi chú xử lý không hợp lệ.";
  if (normalized.status === 404) return "Không tìm thấy báo cáo.";
  return normalized.message || "Không thể cập nhật báo cáo.";
}

function formatDate(value: string, language: "vi" | "en") {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(language === "vi" ? "vi-VN" : "en-US", { dateStyle: "medium", timeStyle: "short" }).format(date);
}

function shortId(id: string) {
  return `${id.slice(0, 8)}…`;
}
