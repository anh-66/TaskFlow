import { useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useParams } from "react-router-dom";
import toast from "react-hot-toast";
import { adminReportApi, type AdminReportEvent, type AdminReportComment, type SupportReportStatus } from "../../api/admin";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { ReportStatusBadge } from "./AdminReportsPage";

const TRANSITIONS: Record<SupportReportStatus, SupportReportStatus[]> = {
  OPEN: ["IN_PROGRESS", "REJECTED"],
  IN_PROGRESS: ["RESOLVED", "REJECTED"],
  RESOLVED: ["IN_PROGRESS"],
  REJECTED: ["IN_PROGRESS"],
};

export default function AdminReportDetailPage() {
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
      toast.success("Đã cập nhật báo cáo.");
      setNextStatus("");
      setPageError("");
      await refresh();
    },
    onError: (error: unknown) => setPageError(apiErrorMessage(error)),
  });
  const commentMutation = useMutation({
    mutationFn: () => adminReportApi.addComment(reportId, { content: comment.trim(), internal }),
    onSuccess: async () => {
      setComment("");
      setPageError("");
      toast.success(internal ? "Đã thêm ghi chú nội bộ." : "Đã gửi phản hồi.");
      await refresh();
    },
    onError: (error: unknown) => setPageError(apiErrorMessage(error)),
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

  if (reportQuery.isLoading) return <p role="status" className="p-8 text-sm text-slate-500">Đang tải báo cáo...</p>;
  if (reportQuery.isError || !report) {
    return <p role="alert" className="rounded-lg bg-red-50 p-5 text-sm text-red-800">{apiErrorMessage(reportQuery.error)}</p>;
  }

  return (
    <section className="mx-auto max-w-5xl space-y-6">
      <Link to="/admin/reports" className="text-sm font-medium text-indigo-700 hover:underline">← Tất cả báo cáo</Link>
      <header className="flex flex-col gap-4 rounded-xl border border-slate-200 bg-white p-5 shadow-sm sm:flex-row sm:items-start sm:justify-between sm:p-6">
        <div className="min-w-0">
          <p className="text-xs font-semibold uppercase tracking-wider text-indigo-700">{report.type} · {shortId(report.id)}</p>
          <h1 className="mt-2 break-words text-2xl font-bold text-slate-950">{report.title}</h1>
          <div className="mt-3 flex flex-wrap items-center gap-2 text-sm text-slate-500">
            <ReportStatusBadge status={report.status} />
            <span>Người gửi: {shortId(report.reporterUserId)}</span>
            <span>{formatDate(report.createdAt)}</span>
          </div>
        </div>
        <button
          type="button"
          disabled={!adminId || report.assignedAdminId === adminId || mutation.isPending}
          onClick={() => adminId && mutation.mutate({ assignedAdminId: adminId })}
          className="shrink-0 rounded-lg border border-indigo-200 px-4 py-2 text-sm font-semibold text-indigo-700 hover:bg-indigo-50 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {report.assignedAdminId === adminId ? "Đã nhận xử lý" : "Nhận xử lý"}
        </button>
      </header>

      {pageError && <p className="rounded-lg bg-red-50 p-3 text-sm text-red-800" role="alert">{pageError}</p>}

      <div className="grid gap-6 lg:grid-cols-[minmax(0,1.5fr)_minmax(260px,1fr)]">
        <article className="space-y-6">
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">Nội dung báo cáo</h2>
            <p className="mt-3 whitespace-pre-wrap break-words text-sm leading-6 text-slate-700">{report.description}</p>
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">Lịch sử và trao đổi</h2>
            {timeline.length === 0 ? (
              <p className="mt-4 text-sm text-slate-500">Chưa có hoạt động nào.</p>
            ) : (
              <ol className="mt-4 space-y-4">
                {timeline.map((entry) => (
                  <li key={`${entry.kind}-${entry.item.id}`} className="border-l-2 border-slate-200 pl-4">
                    {entry.kind === "event" ? (
                      <EventItem event={entry.item} />
                    ) : (
                      <CommentItem comment={entry.item} />
                    )}
                  </li>
                ))}
              </ol>
            )}
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">Trả lời báo cáo</h2>
            <label className="mt-3 block text-sm font-medium text-slate-700">
              Nội dung
              <textarea value={comment} onChange={(event) => setComment(event.target.value)} maxLength={2000} rows={4} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" placeholder="Viết phản hồi..." />
            </label>
            <label className="mt-3 inline-flex items-center gap-2 text-sm text-slate-700">
              <input type="checkbox" checked={internal} onChange={(event) => setInternal(event.target.checked)} />
              Chỉ admin thấy (ghi chú nội bộ)
            </label>
            <div className="mt-4 flex items-center justify-between">
              <span className="text-xs text-slate-500">{comment.length}/2000</span>
              <button type="button" disabled={!comment.trim() || comment.length > 2000 || commentMutation.isPending} onClick={() => commentMutation.mutate()} className="rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Gửi phản hồi</button>
            </div>
          </section>
        </article>

        <aside className="space-y-6">
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">Ngữ cảnh đính kèm</h2>
            <dl className="mt-4 space-y-4 text-sm">
              <ContextValue label="URL trang" value={report.pageUrl} />
              <ContextValue label="Organization ID" value={report.organizationId} />
              <ContextValue label="Project ID" value={report.projectId} />
            </dl>
          </section>
          <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="font-semibold text-slate-900">Trạng thái</h2>
            <label className="mt-3 block text-sm font-medium text-slate-700">
              Chuyển sang
              <select value={nextStatus} onChange={(event) => { setNextStatus(event.target.value as SupportReportStatus | ""); setPageError(""); }} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2">
                <option value="">Chọn trạng thái</option>
                {TRANSITIONS[report.status].map((status) => <option key={status} value={status}>{status}</option>)}
              </select>
            </label>
            {closesReport && (
              <label className="mt-3 block text-sm font-medium text-slate-700">
                Ghi chú xử lý <span className="text-red-600">*</span>
                <textarea value={resolutionNote} onChange={(event) => setResolutionNote(event.target.value)} rows={3} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" />
              </label>
            )}
            {resolutionRequired && <p className="mt-2 text-xs text-red-700">Cần ghi chú xử lý để đóng báo cáo.</p>}
            <button type="button" disabled={!nextStatus || resolutionRequired || mutation.isPending} onClick={() => nextStatus && mutation.mutate({ status: nextStatus, ...(closesReport ? { resolutionNote: resolutionNote.trim() } : {}) })} className="mt-4 w-full rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Cập nhật trạng thái</button>
          </section>
          {report.resolutionNote && (
            <section className="rounded-xl border border-emerald-200 bg-emerald-50 p-5">
              <h2 className="font-semibold text-emerald-900">Ghi chú xử lý</h2>
              <p className="mt-2 whitespace-pre-wrap break-words text-sm text-emerald-900">{report.resolutionNote}</p>
            </section>
          )}
        </aside>
      </div>
    </section>
  );
}

function EventItem({ event }: { event: AdminReportEvent }) {
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm font-semibold text-slate-800">{event.eventType.replaceAll("_", " ")}</p>
        <time className="text-xs text-slate-500">{formatDate(event.createdAt)}</time>
      </div>
      <p className="mt-1 text-xs text-slate-500">Admin {shortId(event.actorUserId)}</p>
      {(event.oldValue || event.newValue) && <p className="mt-1 break-words text-sm text-slate-700">{event.oldValue || "—"} → {event.newValue || "—"}</p>}
    </>
  );
}

function CommentItem({ comment }: { comment: AdminReportComment }) {
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm font-semibold text-slate-800">{comment.authorType === "ADMIN" ? "Admin" : "Người gửi"} · {shortId(comment.authorUserId)}</p>
        <time className="text-xs text-slate-500">{formatDate(comment.createdAt)}</time>
      </div>
      {comment.internal && <span className="mt-2 inline-flex rounded bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-900">Nội bộ · chỉ admin</span>}
      <p className="mt-2 whitespace-pre-wrap break-words text-sm leading-6 text-slate-700">{comment.content}</p>
    </>
  );
}

function ContextValue({ label, value }: { label: string; value: string | null }) {
  return <div><dt className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</dt><dd className="mt-1 break-all text-sm text-slate-800">{value || "Không có"}</dd></div>;
}

function apiErrorMessage(error: unknown) {
  const normalized = normalizeError(error);
  if (normalized.status === 403) return "Bạn không có quyền xử lý báo cáo này.";
  if (normalized.status === 422) return normalized.message || "Trạng thái hoặc ghi chú xử lý không hợp lệ.";
  if (normalized.status === 404) return "Không tìm thấy báo cáo.";
  return normalized.message || "Không thể cập nhật báo cáo.";
}

function formatDate(value: string) {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat("vi-VN", { dateStyle: "medium", timeStyle: "short" }).format(date);
}

function shortId(id: string) {
  return `${id.slice(0, 8)}…`;
}
