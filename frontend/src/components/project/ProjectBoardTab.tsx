import React, { useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { taskApi } from "../../api/task";
import { normalizeError } from "../../api/client";
import { useUserNames } from "../../hooks/useUserNames";
import type { BoardColumn, BoardTask, TaskPriority } from "../../types";

interface ProjectBoardTabProps {
  projectId: string;
}

const COLUMN_FALLBACK_NAMES: Record<string, string> = {
  TODO: "Cần làm",
  IN_PROGRESS: "Đang thực hiện",
  REVIEW: "Đang duyệt",
  DONE: "Hoàn thành",
};

const COLUMN_HEADER_ACCENTS: Record<string, string> = {
  TODO: "border-t-slate-400",
  IN_PROGRESS: "border-t-blue-500",
  REVIEW: "border-t-amber-500",
  DONE: "border-t-emerald-500",
};

const PRIORITY_LABELS: Record<TaskPriority, string> = {
  LOW: "Thấp",
  MEDIUM: "Trung bình",
  HIGH: "Cao",
  URGENT: "Khẩn cấp",
};

const PRIORITY_BADGE_CLASSES: Record<TaskPriority, string> = {
  LOW: "bg-emerald-50 text-emerald-700 border border-emerald-200",
  MEDIUM: "bg-blue-50 text-blue-700 border border-blue-200",
  HIGH: "bg-orange-50 text-orange-700 border border-orange-200",
  URGENT: "bg-red-50 text-red-700 border border-red-200",
};

const PRIORITY_BORDER_CLASSES: Record<TaskPriority, string> = {
  LOW: "border-l-emerald-500",
  MEDIUM: "border-l-blue-500",
  HIGH: "border-l-orange-500",
  URGENT: "border-l-red-500",
};

const getTodayLocalIso = (): string => {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
};

const isTaskOverdue = (
  dueDate: string | null | undefined,
  isDoneColumn: boolean
): boolean => {
  if (!dueDate || isDoneColumn) return false;
  return dueDate.slice(0, 10) < getTodayLocalIso();
};

const formatDueDate = (dueDate: string): string => {
  const dateOnly = dueDate.slice(0, 10);
  const parts = dateOnly.split("-");
  if (parts.length === 3) {
    return `${parts[2]}/${parts[1]}/${parts[0]}`;
  }
  const parsed = new Date(dueDate);
  return Number.isNaN(parsed.getTime())
    ? dueDate
    : parsed.toLocaleDateString("vi-VN");
};

interface TaskCardProps {
  task: BoardTask;
  isDoneColumn: boolean;
  getName: (userId?: string | null) => string;
}

const TaskCard: React.FC<TaskCardProps> = ({
  task,
  isDoneColumn,
  getName,
}) => {
  const overdue = isTaskOverdue(task.dueDate, isDoneColumn);
  const priorityLabel = PRIORITY_LABELS[task.priority] || task.priority;
  const priorityBadgeClass =
    PRIORITY_BADGE_CLASSES[task.priority] ||
    "bg-gray-100 text-gray-700 border border-gray-200";
  const priorityBorderClass =
    PRIORITY_BORDER_CLASSES[task.priority] || "border-l-gray-300";

  return (
    <article
      data-testid={`board-task-${task.id}`}
      className={`rounded-lg bg-white p-3.5 shadow-sm border border-l-4 transition hover:shadow-md ${priorityBorderClass} ${
        overdue ? "border-red-300 bg-red-50/30" : "border-gray-200"
      }`}
    >
      {/* Tiêu đề & Priority */}
      <div className="flex items-start justify-between gap-2">
        <h4 className="text-sm font-medium text-gray-900 leading-snug break-words">
          {task.title}
        </h4>
      </div>

      <div className="mt-2.5 flex flex-wrap items-center gap-2">
        <span
          className={`inline-flex items-center px-2 py-0.5 rounded text-[11px] font-medium ${priorityBadgeClass}`}
        >
          {priorityLabel}
        </span>

        {task.dueDate && (
          <span
            className={`inline-flex items-center gap-1 px-2 py-0.5 rounded text-[11px] font-medium border ${
              overdue
                ? "bg-red-100 text-red-700 border-red-300"
                : "bg-gray-50 text-gray-600 border-gray-200"
            }`}
          >
            <svg
              className="w-3 h-3 flex-shrink-0"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z"
              />
            </svg>
            <span>{formatDueDate(task.dueDate)}</span>
            {overdue && <span className="font-semibold">(Quá hạn)</span>}
          </span>
        )}
      </div>

      {/* Người được giao */}
      <div className="mt-3 pt-2.5 border-t border-gray-100 flex items-center justify-between gap-2">
        {task.assigneeIds && task.assigneeIds.length > 0 ? (
          <div className="flex flex-wrap items-center gap-1.5">
            {task.assigneeIds.map((assigneeId) => {
              const displayName = getName(assigneeId);
              return (
                <div
                  key={assigneeId}
                  className="inline-flex items-center gap-1.5 text-xs text-gray-700"
                >
                  <span className="h-5 w-5 rounded-full bg-indigo-100 text-indigo-700 flex items-center justify-center font-semibold text-[10px] flex-shrink-0">
                    {displayName.charAt(0).toUpperCase()}
                  </span>
                  <span className="truncate max-w-[140px]">{displayName}</span>
                </div>
              );
            })}
          </div>
        ) : (
          <span className="text-xs text-gray-400 italic">Chưa giao</span>
        )}
      </div>
    </article>
  );
};

export const ProjectBoardTab: React.FC<ProjectBoardTabProps> = ({
  projectId,
}) => {
  const {
    data: board,
    isLoading,
    isError,
    error,
    refetch,
  } = useQuery({
    queryKey: ["projectBoard", projectId],
    queryFn: () => taskApi.getBoard(projectId),
    enabled: Boolean(projectId),
  });

  const columns: BoardColumn[] = useMemo(() => {
    if (!board?.columns) return [];
    return [...board.columns].sort((a, b) => a.position - b.position);
  }, [board]);

  // Gom toàn bộ assigneeIds trên tất cả các cột để tra cứu qua /users/lookup một lần duy nhất
  const allAssigneeIds = useMemo(() => {
    const ids: string[] = [];
    for (const col of columns) {
      for (const task of col.tasks || []) {
        if (task.assigneeIds) {
          ids.push(...task.assigneeIds);
        }
      }
    }
    return ids;
  }, [columns]);

  const { getName } = useUserNames(allAssigneeIds);

  if (isLoading) {
    return (
      <div
        aria-label="Đang tải bảng công việc"
        className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4"
      >
        {[0, 1, 2, 3].map((idx) => (
          <div
            key={idx}
            className="rounded-lg border border-gray-200 bg-gray-50 p-4 space-y-3 animate-pulse"
          >
            <div className="h-5 w-28 bg-gray-200 rounded" />
            <div className="h-24 bg-white rounded-lg border border-gray-200" />
            <div className="h-24 bg-white rounded-lg border border-gray-200" />
          </div>
        ))}
      </div>
    );
  }

  if (isError) {
    const norm = normalizeError(error);
    return (
      <div className="bg-white p-8 rounded-lg border border-red-200 text-center space-y-3">
        <p className="text-sm font-medium text-red-700">
          {norm.status === 403
            ? "Bạn không có quyền xem bảng công việc của dự án này."
            : norm.message || "Không thể tải dữ liệu bảng công việc."}
        </p>
        <button
          type="button"
          onClick={() => refetch()}
          className="inline-flex items-center px-4 py-2 text-sm font-medium text-indigo-600 border border-indigo-200 rounded-md hover:bg-indigo-50"
        >
          Thử lại
        </button>
      </div>
    );
  }

  if (columns.length === 0) {
    return (
      <div className="bg-white p-8 rounded-lg border border-gray-200 text-center text-sm text-gray-500">
        Bảng công việc chưa có cột nào.
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4 items-start">
      {columns.map((column) => {
        const columnTitle =
          column.name || COLUMN_FALLBACK_NAMES[column.code] || column.code;
        const headerAccent =
          COLUMN_HEADER_ACCENTS[column.code] || "border-t-indigo-500";
        const tasks = column.tasks || [];
        const isDoneCol = Boolean(column.isDone || column.code === "DONE");

        return (
          <section
            key={column.code}
            aria-label={`Cột ${columnTitle}`}
            className={`rounded-lg border border-gray-200 border-t-4 ${headerAccent} bg-gray-50/80 flex flex-col min-h-[240px]`}
          >
            {/* Header cột */}
            <div className="px-4 py-3 border-b border-gray-200 bg-white/80 rounded-t-md flex items-center justify-between gap-2">
              <h3 className="text-sm font-semibold text-gray-800 truncate">
                {columnTitle}
              </h3>
              <span className="inline-flex items-center justify-center px-2 py-0.5 text-xs font-medium rounded-full bg-gray-200 text-gray-700">
                {tasks.length}
              </span>
            </div>

            {/* Cảnh báo khi cột bị truncated */}
            {column.truncated && (
              <div
                role="status"
                className="mx-3 mt-3 rounded-md border border-amber-300 bg-amber-50 px-3 py-2 text-xs text-amber-800 flex items-start gap-2"
              >
                <svg
                  className="w-4 h-4 text-amber-600 flex-shrink-0 mt-0.5"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                >
                  <path
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    strokeWidth={2}
                    d="M12 9v2m0 4h.01M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z"
                  />
                </svg>
                <span>
                  Cột này đang hiển thị số lượng giới hạn (danh sách đã bị rút gọn).
                </span>
              </div>
            )}

            {/* Danh sách thẻ task */}
            <div className="p-3 space-y-3 flex-1">
              {tasks.length === 0 ? (
                <div className="rounded-md border border-dashed border-gray-300 bg-white/50 p-6 text-center text-xs text-gray-400">
                  Chưa có công việc nào
                </div>
              ) : (
                tasks.map((task) => (
                  <TaskCard
                    key={task.id}
                    task={task}
                    isDoneColumn={isDoneCol}
                    getName={getName}
                  />
                ))
              )}
            </div>
          </section>
        );
      })}
    </div>
  );
};
