import React, { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { taskApi } from "../../api/task";
import { normalizeError } from "../../api/client";
import { useUserNames } from "../../hooks/useUserNames";
import type { TaskStatus } from "../../types";
import { useLanguage } from "../../i18n/LanguageContext";

interface ProjectHistoryTabProps {
  projectId: string;
}

const PAGE_SIZE = 20;

const STATUS_LABELS: Record<TaskStatus, string> = {
  TODO: "Cần làm",
  IN_PROGRESS: "Đang thực hiện",
  REVIEW: "Đang duyệt",
  DONE: "Hoàn thành",
};

const STATUS_BADGE_CLASSES: Record<TaskStatus, string> = {
  TODO: "bg-gray-100 text-gray-800 border border-gray-200",
  IN_PROGRESS: "bg-blue-50 text-blue-700 border border-blue-200",
  REVIEW: "bg-amber-50 text-amber-700 border border-amber-200",
  DONE: "bg-emerald-50 text-emerald-700 border border-emerald-200",
};

const formatDateTime = (value: string, language: "vi" | "en"): string => {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString(language === "vi" ? "vi-VN" : "en-US", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
  });
};

export const ProjectHistoryTab: React.FC<ProjectHistoryTabProps> = ({
  projectId,
}) => {
  const { language, text } = useLanguage();
  const [page, setPage] = useState(0);

  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ["projectHistory", projectId, page],
    queryFn: () => taskApi.getProjectHistory(projectId, page, PAGE_SIZE),
    enabled: Boolean(projectId),
  });

  const items = data?.content ?? [];
  const totalPages = data?.totalPages ?? 0;
  const totalElements = data?.totalElements ?? 0;

  const userIds = useMemo(
    () => items.map((item) => item.changedBy),
    [items]
  );
  const { getName } = useUserNames(userIds);

  if (isLoading) {
    return (
      <div className="bg-white p-8 rounded-lg shadow-sm border border-gray-200 text-center text-sm text-gray-500 animate-pulse">
        {text("Đang tải lịch sử thay đổi trạng thái...", "Loading status history...")}
      </div>
    );
  }

  if (isError) {
    const norm = normalizeError(error);
    return (
      <div className="bg-white p-6 rounded-lg shadow-sm border border-red-200 text-center space-y-3">
        <p className="text-sm font-medium text-red-700">
          {language === "vi" ? norm.message || "Không thể tải lịch sử thay đổi trạng thái." : "Could not load status history."}
        </p>
        <button
          type="button"
          onClick={() => refetch()}
          className="px-4 py-2 text-sm font-medium text-blue-700 border border-blue-200 rounded-md hover:bg-blue-50"
        >
          {text("Thử lại", "Try again")}
        </button>
      </div>
    );
  }

  return (
    <div className="bg-white p-6 rounded-lg shadow-sm border border-gray-200 space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
        <div>
          <h2 className="text-lg font-semibold text-gray-900">
            {text("Lịch sử thay đổi trạng thái", "Status history")} ({totalElements})
          </h2>
          <p className="text-sm text-gray-500">
            {text("Theo dõi các lần chuyển trạng thái công việc của thành viên trong dự án.", "Track task status changes made by project members.")}
          </p>
        </div>
      </div>

      {items.length === 0 ? (
        <div className="py-10 text-center text-sm text-gray-500 border border-dashed border-gray-200 rounded-lg">
          {text("Chưa có lịch sử thay đổi trạng thái công việc nào trong dự án này.", "This project has no task status changes yet.")}
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-sm">
            <thead className="bg-gray-50">
              <tr>
                <th className="px-4 py-3 text-left font-medium text-gray-600">
                  {text("Người thực hiện", "Changed by")}
                </th>
                <th className="px-4 py-3 text-left font-medium text-gray-600">
                  {text("Tên công việc", "Task")}
                </th>
                <th className="px-4 py-3 text-left font-medium text-gray-600">
                  {text("Thay đổi trạng thái", "Status change")}
                </th>
                <th className="px-4 py-3 text-left font-medium text-gray-600">
                  {text("Ngày và giờ", "Date and time")}
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200 bg-white">
              {items.map((item) => (
                <tr key={item.id} className="hover:bg-gray-50">
                  <td className="px-4 py-3 font-medium text-gray-900 whitespace-nowrap">
                    {getName(item.changedBy)}
                  </td>
                  <td className="px-4 py-3 text-gray-800">{item.taskTitle}</td>
                  <td className="px-4 py-3 whitespace-nowrap">
                    <div className="inline-flex items-center gap-2">
                      {item.fromStatus ? (
                        <span
                          className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${
                            STATUS_BADGE_CLASSES[item.fromStatus] ||
                            "bg-gray-100 text-gray-700"
                          }`}
                        >
                          {text(STATUS_LABELS[item.fromStatus] || item.fromStatus, ({ TODO: "To do", IN_PROGRESS: "In progress", REVIEW: "Review", DONE: "Done" } as Record<string, string>)[item.fromStatus] || item.fromStatus)}
                        </span>
                      ) : (
                        <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium bg-sky-50 text-sky-700 border border-sky-200">
                          {text("Thêm task", "Task created")}
                        </span>
                      )}
                      <span className="text-gray-400" aria-hidden="true">
                        →
                      </span>
                      {item.toStatus ? (
                        <span
                          className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${
                            STATUS_BADGE_CLASSES[item.toStatus] ||
                            "bg-gray-100 text-gray-700"
                          }`}
                        >
                          {text(STATUS_LABELS[item.toStatus] || item.toStatus, ({ TODO: "To do", IN_PROGRESS: "In progress", REVIEW: "Review", DONE: "Done" } as Record<string, string>)[item.toStatus] || item.toStatus)}
                        </span>
                      ) : (
                        <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium bg-red-50 text-red-700 border border-red-200">
                          {text("Đã xóa task", "Task deleted")}
                        </span>
                      )}
                    </div>
                  </td>
                  <td className="px-4 py-3 text-gray-600 whitespace-nowrap">
                    {formatDateTime(item.changedAt, language)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-between pt-2 border-t border-gray-100 text-sm">
          <span className="text-gray-500">
            {text("Trang", "Page")} {page + 1} / {totalPages}
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              disabled={page === 0}
              className="px-3 py-1.5 rounded-md border border-gray-200 text-gray-700 hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {text("Trước", "Previous")}
            </button>
            <button
              type="button"
              onClick={() => setPage((p) => p + 1)}
              disabled={page + 1 >= totalPages}
              className="px-3 py-1.5 rounded-md border border-gray-200 text-gray-700 hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {text("Sau", "Next")}
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
