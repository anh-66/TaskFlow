import { useState } from "react";
import type { FormEvent } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useLocation } from "react-router-dom";
import toast from "react-hot-toast";
import { normalizeError } from "../../api/client";
import { supportReportApi, type CreateSupportReport } from "../../api/support";
import type { SupportReportType } from "../../api/admin";

interface ReportIssueModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export function ReportIssueModal({ isOpen, onClose }: ReportIssueModalProps) {
  const location = useLocation();
  const queryClient = useQueryClient();
  const [type, setType] = useState<SupportReportType>("BUG");
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [includeContext, setIncludeContext] = useState(true);
  const [errorMessage, setErrorMessage] = useState("");

  const mutation = useMutation({
    mutationFn: (request: CreateSupportReport) => supportReportApi.create(request),
    onSuccess: async () => {
      toast.success("Đã gửi báo cáo sự cố.");
      setTitle("");
      setDescription("");
      setErrorMessage("");
      await queryClient.invalidateQueries({ queryKey: ["my-reports"] });
      onClose();
    },
    onError: (error: unknown) => {
      const errorInfo = normalizeError(error);
      if (errorInfo.status === 429) {
        setErrorMessage("Bạn đã đạt giới hạn 10 báo cáo trong 24 giờ. Vui lòng thử lại sau.");
      } else if (errorInfo.status === 403) {
        setErrorMessage("Phiên đăng nhập không thể gửi báo cáo. Vui lòng đăng nhập lại.");
      } else {
        setErrorMessage(errorInfo.message || "Không thể gửi báo cáo. Vui lòng thử lại.");
      }
    },
  });

  if (!isOpen) return null;

  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setErrorMessage("");
    const request: CreateSupportReport = { type, title: title.trim(), description };
    if (includeContext) {
      const pageUrl = window.location.href;
      if (pageUrl.length <= 500) request.pageUrl = pageUrl;
      const organizationId = getOrganizationId(location.pathname);
      const projectId = getProjectId(location.pathname);
      if (organizationId) request.organizationId = organizationId;
      if (projectId) request.projectId = projectId;
    }
    mutation.mutate(request);
  };

  return (
    <div className="fixed inset-0 z-[70] grid place-items-center overflow-y-auto bg-slate-950/50 p-4">
      <form
        role="dialog"
        aria-modal="true"
        aria-labelledby="report-issue-title"
        onSubmit={submit}
        className="my-8 w-full max-w-xl rounded-2xl bg-white p-5 shadow-2xl sm:p-7"
      >
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-blue-700">Hỗ trợ TaskFlow</p>
            <h2 id="report-issue-title" className="mt-1 text-xl font-bold text-slate-950">Báo cáo sự cố</h2>
            <p className="mt-1 text-sm text-slate-500">Chỉ gửi thông tin bạn muốn đội ngũ hỗ trợ xem.</p>
          </div>
          <button type="button" aria-label="Đóng báo cáo" onClick={onClose} disabled={mutation.isPending} className="rounded-lg border border-slate-200 px-3 py-1.5 text-sm">Đóng</button>
        </div>

        <div className="mt-5 space-y-4">
          <label className="block text-sm font-medium text-slate-700">
            Loại báo cáo
            <select value={type} onChange={(event) => setType(event.target.value as SupportReportType)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2">
              <option value="BUG">Lỗi (BUG)</option>
              <option value="FEEDBACK">Góp ý (FEEDBACK)</option>
              <option value="ABUSE">Lạm dụng (ABUSE)</option>
              <option value="OTHER">Khác (OTHER)</option>
            </select>
          </label>
          <label className="block text-sm font-medium text-slate-700">
            Tiêu đề <span className="text-red-600">*</span>
            <input required maxLength={200} value={title} onChange={(event) => setTitle(event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
            <span className="mt-1 block text-right text-xs font-normal text-slate-500">{title.length}/200</span>
          </label>
          <label className="block text-sm font-medium text-slate-700">
            Mô tả <span className="text-red-600">*</span>
            <textarea required maxLength={5000} rows={6} value={description} onChange={(event) => setDescription(event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" />
            <span className="mt-1 block text-right text-xs font-normal text-slate-500">{description.length}/5000</span>
          </label>
          <label className="flex items-start gap-2 text-sm text-slate-700">
            <input type="checkbox" checked={includeContext} onChange={(event) => setIncludeContext(event.target.checked)} className="mt-0.5" />
            <span>Đính kèm URL hiện tại và mã tổ chức/dự án nếu có</span>
          </label>
          {errorMessage && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-800">{errorMessage}</p>}
          <div className="flex justify-end gap-2 border-t border-slate-100 pt-4">
            <button type="button" onClick={onClose} disabled={mutation.isPending} className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700">Hủy</button>
            <button type="submit" disabled={!title.trim() || !description.trim() || mutation.isPending} className="rounded-lg bg-blue-700 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-800 disabled:opacity-50">
              {mutation.isPending ? "Đang gửi..." : "Gửi báo cáo"}
            </button>
          </div>
        </div>
      </form>
    </div>
  );
}

function getOrganizationId(pathname: string) {
  return pathname.match(/^\/orgs\/([^/]+)/)?.[1];
}

function getProjectId(pathname: string) {
  return pathname.match(/(?:^|\/)projects\/([^/]+)/)?.[1];
}
