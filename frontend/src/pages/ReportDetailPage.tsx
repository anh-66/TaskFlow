import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useParams } from "react-router-dom";
import toast from "react-hot-toast";
import { supportReportApi } from "../api/support";
import { normalizeError } from "../api/client";
import { ReportStatus } from "./ReportsPage";
import { useLanguage } from "../i18n/LanguageContext";

export default function ReportDetailPage() {
  const { language, text } = useLanguage();
  const { reportId = "" } = useParams();
  const queryClient = useQueryClient();
  const [comment, setComment] = useState("");
  const [actionError, setActionError] = useState("");
  const reportQuery = useQuery({
    queryKey: ["my-report", reportId],
    queryFn: () => supportReportApi.getMine(reportId),
    enabled: Boolean(reportId),
  });
  const report = reportQuery.data;
  const closed = report?.status === "RESOLVED" || report?.status === "REJECTED";
  const comments = report?.comments.filter((item) => !item.internal) ?? [];

  const commentMutation = useMutation({
    mutationFn: () => supportReportApi.addComment(reportId, comment.trim()),
    onSuccess: async () => {
      setComment("");
      setActionError("");
      toast.success(text("Đã gửi phản hồi.", "Reply sent."));
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["my-report", reportId] }),
        queryClient.invalidateQueries({ queryKey: ["my-reports"] }),
      ]);
    },
    onError: (error: unknown) => setActionError(userError(error, language)),
  });

  if (reportQuery.isLoading) return <p role="status" className="p-8 text-sm text-slate-500">{text("Đang tải báo cáo...", "Loading report...")}</p>;
  if (reportQuery.isError || !report) {
    return <p role="alert" className="rounded-lg bg-red-50 p-5 text-sm text-red-800">{userError(reportQuery.error, language)}</p>;
  }

  return (
    <section className="mx-auto max-w-4xl space-y-6">
      <Link to="/reports" className="text-sm font-medium text-indigo-700 hover:underline">← {text("Báo cáo của tôi", "My reports")}</Link>
      <header className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
        <p className="text-xs font-semibold uppercase tracking-wider text-indigo-700">{report.type} · {report.id.slice(0, 8)}</p>
        <h1 className="mt-2 break-words text-2xl font-bold text-slate-950">{report.title}</h1>
        <div className="mt-3 flex flex-wrap items-center gap-3 text-sm text-slate-500">
          <ReportStatus status={report.status} />
          <span>{text("Gửi lúc", "Submitted")} {formatDate(report.createdAt, language)}</span>
        </div>
        <p className="mt-5 whitespace-pre-wrap break-words text-sm leading-6 text-slate-700">{report.description}</p>
      </header>

      {report.resolutionNote && (
        <section className="rounded-xl border border-emerald-200 bg-emerald-50 p-5">
          <h2 className="font-semibold text-emerald-900">{text("Ghi chú xử lý", "Resolution note")}</h2>
          <p className="mt-2 whitespace-pre-wrap break-words text-sm text-emerald-900">{report.resolutionNote}</p>
        </section>
      )}

      <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-lg font-semibold text-slate-950">{text("Trao đổi", "Conversation")}</h2>
        {comments.length === 0 ? (
          <p className="mt-4 text-sm text-slate-500">{text("Chưa có phản hồi.", "No replies yet.")}</p>
        ) : (
          <ol className="mt-4 space-y-4">
            {comments.map((item) => (
              <li key={item.id} className="rounded-lg bg-slate-50 p-4">
                <div className="flex flex-wrap justify-between gap-2">
                  <span className="text-sm font-semibold text-slate-800">{item.authorType === "ADMIN" ? text("Đội ngũ hỗ trợ", "Support team") : text("Bạn", "You")}</span>
                  <time className="text-xs text-slate-500">{formatDate(item.createdAt, language)}</time>
                </div>
                <p className="mt-2 whitespace-pre-wrap break-words text-sm leading-6 text-slate-700">{item.content}</p>
              </li>
            ))}
          </ol>
        )}
      </section>

      {!closed && (
        <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="font-semibold text-slate-950">{text("Gửi thêm thông tin", "Add more information")}</h2>
          <label className="mt-3 block text-sm font-medium text-slate-700">
            {text("Bình luận", "Reply")}
            <textarea value={comment} onChange={(event) => setComment(event.target.value)} maxLength={2000} rows={4} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" />
          </label>
          <div className="mt-3 flex items-center justify-between">
            <span className="text-xs text-slate-500">{comment.length}/2000</span>
            <button type="button" disabled={!comment.trim() || comment.length > 2000 || commentMutation.isPending} onClick={() => commentMutation.mutate()} className="rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{commentMutation.isPending ? text("Đang gửi...", "Sending...") : text("Gửi phản hồi", "Send reply")}</button>
          </div>
          {actionError && <p role="alert" className="mt-3 text-sm text-red-700">{actionError}</p>}
        </section>
      )}
    </section>
  );
}

function userError(error: unknown, language: "vi" | "en") {
  const normalized = normalizeError(error);
  if (language === "en") {
    if (normalized.status === 403) return "You cannot perform this action.";
    if (normalized.status === 404) return "Report not found.";
    if (normalized.status === 422) return "This report is closed and no longer accepts replies.";
    return "Could not load the report.";
  }
  if (normalized.status === 403) return "Bạn không có quyền thực hiện thao tác này.";
  if (normalized.status === 404) return "Không tìm thấy báo cáo.";
  if (normalized.status === 422) return "Báo cáo đã đóng và không nhận thêm phản hồi.";
  return normalized.message || "Không thể tải báo cáo.";
}

function formatDate(value: string, language: "vi" | "en") {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(language === "vi" ? "vi-VN" : "en-US", { dateStyle: "medium", timeStyle: "short" }).format(date);
}
