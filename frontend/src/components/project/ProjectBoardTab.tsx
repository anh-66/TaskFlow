import React, { useEffect, useMemo, useState } from "react";
import {
  DndContext,
  DragOverlay,
  KeyboardSensor,
  PointerSensor,
  closestCorners,
  useDroppable,
  useSensor,
  useSensors,
  type DragEndEvent,
  type DragStartEvent,
} from "@dnd-kit/core";
import {
  SortableContext,
  sortableKeyboardCoordinates,
  useSortable,
  verticalListSortingStrategy,
} from "@dnd-kit/sortable";
import { CSS } from "@dnd-kit/utilities";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { taskApi } from "../../api/task";
import { organizationApi } from "../../api/organization";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { useUserNames } from "../../hooks/useUserNames";
import { CreateTaskModal } from "./CreateTaskModal";
import { TaskDetailModal } from "./TaskDetailModal";
import {
  applyOptimisticMove,
  calculateMoveTarget,
  canUserDragTask,
  getColumnDroppableId,
  type MoveTarget,
} from "../../utils/boardDnd";
import type {
  BoardColumn,
  BoardResponse,
  BoardTask,
  Organization,
  TaskPriority,
} from "../../types";
import { useLanguage } from "../../i18n/LanguageContext";

interface ProjectBoardTabProps {
  projectId: string;
  myProjectRole?: string;
  organizationId?: string;
  initialTaskId?: string | null;
  onTaskClose?: () => void;
}

const COLUMN_FALLBACK_NAMES: Record<string, string> = {
  TODO: "Cần làm",
  IN_PROGRESS: "Đang thực hiện",
  REVIEW: "Đang duyệt",
  DONE: "Hoàn thành",
};

const COLUMN_HEADER_ACCENTS: Record<string, string> = {
  TODO: "border-t-gray-500",
  IN_PROGRESS: "border-t-blue-500",
  REVIEW: "border-t-amber-500",
  DONE: "border-t-emerald-500",
};

const COLUMN_CARD_ACCENTS: Record<string, string> = {
  TODO: "border-l-gray-500",
  IN_PROGRESS: "border-l-blue-500",
  REVIEW: "border-l-amber-500",
  DONE: "border-l-emerald-500",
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
  const parsed = new Date(dueDate);
  return Number.isNaN(parsed.getTime())
    ? dueDate
    : parsed.toLocaleDateString("en-US");
};

interface TaskCardContentProps {
  task: BoardTask;
  status: string;
  isDoneColumn: boolean;
  getName: (userId?: string | null) => string;
  canDrag: boolean;
  isDragging?: boolean;
}

const TaskCardContent: React.FC<TaskCardContentProps> = ({
  task,
  status,
  isDoneColumn,
  getName,
  canDrag,
  isDragging = false,
}) => {
  const { language, text } = useLanguage();
  const overdue = isTaskOverdue(task.dueDate, isDoneColumn);
  const priorityLabel = text(PRIORITY_LABELS[task.priority] || task.priority, ({ LOW: "Low", MEDIUM: "Medium", HIGH: "High", URGENT: "Urgent" } as Record<string, string>)[task.priority] || task.priority);
  const priorityBadgeClass =
    PRIORITY_BADGE_CLASSES[task.priority] ||
    "bg-gray-100 text-gray-700 border border-gray-200";
  const statusBorderClass = COLUMN_CARD_ACCENTS[status] || "border-l-gray-500";

  return (
    <div
      className={`rounded-lg bg-white p-3.5 shadow-sm border border-l-4 transition ${statusBorderClass} ${
        overdue ? "border-red-300 bg-red-50/30" : "border-gray-200"
      } ${canDrag ? "hover:shadow-md cursor-grab active:cursor-grabbing" : "opacity-95"} ${
        isDragging ? "shadow-lg ring-2 ring-blue-400" : ""
      }`}
    >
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
            <span>{language === "vi" ? new Date(task.dueDate).toLocaleDateString("vi-VN") : formatDueDate(task.dueDate)}</span>
            {overdue && <span className="font-semibold">({text("Quá hạn", "Overdue")})</span>}
          </span>
        )}
      </div>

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
                  <span className="h-5 w-5 rounded-full bg-blue-100 text-blue-800 flex items-center justify-center font-semibold text-[10px] flex-shrink-0">
                    {displayName.charAt(0).toUpperCase()}
                  </span>
                  <span className="truncate max-w-[140px]">{displayName}</span>
                </div>
              );
            })}
          </div>
        ) : (
          <span className="text-xs text-gray-400 italic">{text("Chưa giao", "Unassigned")}</span>
        )}
      </div>
    </div>
  );
};

interface SortableTaskCardProps {
  task: BoardTask;
  status: string;
  isDoneColumn: boolean;
  getName: (userId?: string | null) => string;
  canDrag: boolean;
  onSelect: (taskId: string) => void;
}

const SortableTaskCard: React.FC<SortableTaskCardProps> = ({
  task,
  status,
  isDoneColumn,
  getName,
  canDrag,
  onSelect,
}) => {
  const {
    attributes,
    listeners,
    setNodeRef,
    transform,
    transition,
    isDragging,
  } = useSortable({
    id: task.id,
    disabled: !canDrag,
  });

  const style: React.CSSProperties = {
    transform: CSS.Transform.toString(transform),
    transition,
    opacity: isDragging ? 0.4 : 1,
  };

  return (
    <article
      ref={setNodeRef}
      style={style}
      data-testid={`board-task-${task.id}`}
      data-draggable={canDrag ? "true" : "false"}
      onClick={() => onSelect(task.id)}
      {...(canDrag ? attributes : {})}
      {...(canDrag ? listeners : {})}
    >
      <TaskCardContent
        task={task}
        status={status}
        isDoneColumn={isDoneColumn}
        getName={getName}
        canDrag={canDrag}
      />
    </article>
  );
};

interface DroppableColumnProps {
  column: BoardColumn;
  getName: (userId?: string | null) => string;
  currentUserId: string | undefined;
  canManageAllTasks: boolean;
  onSelectTask: (taskId: string) => void;
}

const DroppableColumn: React.FC<DroppableColumnProps> = ({
  column,
  getName,
  currentUserId,
  canManageAllTasks,
  onSelectTask,
}) => {
  const { text } = useLanguage();
  const columnTitle =
    ({
      TODO: text("Cần làm", "To do"),
      IN_PROGRESS: text("Đang thực hiện", "In progress"),
      REVIEW: text("Đang duyệt", "Review"),
      DONE: text("Hoàn thành", "Done"),
    } as Record<string, string>)[column.code] || column.name || COLUMN_FALLBACK_NAMES[column.code] || column.code;
  const headerAccent =
    COLUMN_HEADER_ACCENTS[column.code] || "border-t-blue-600";
  const tasks = column.tasks || [];
  const isDoneCol = Boolean(column.isDone || column.code === "DONE");

  const { setNodeRef, isOver } = useDroppable({
    id: getColumnDroppableId(column.code),
  });

  return (
    <section
      ref={setNodeRef}
      aria-label={`${text("Cột", "Column")} ${columnTitle}`}
      className={`rounded-lg border border-gray-200 border-t-4 ${headerAccent} bg-gray-50/80 flex flex-col min-h-[240px] transition ${
        isOver ? "ring-2 ring-blue-300 bg-blue-50/30" : ""
      }`}
    >
      <div className="px-4 py-3 border-b border-gray-200 bg-white/80 rounded-t-md flex items-center justify-between gap-2">
        <h3 className="text-sm font-semibold text-gray-800 truncate">
          {columnTitle}
        </h3>
        <span className="inline-flex items-center justify-center px-2 py-0.5 text-xs font-medium rounded-full bg-gray-200 text-gray-700">
          {tasks.length}
        </span>
      </div>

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
            {text("Cột này đang hiển thị số lượng giới hạn (danh sách đã bị rút gọn).", "This column is showing a limited number of tasks.")}
          </span>
        </div>
      )}

      <SortableContext
        items={tasks.map((t) => t.id)}
        strategy={verticalListSortingStrategy}
      >
        <div className="p-3 space-y-3 flex-1">
          {tasks.length === 0 ? (
            <div className="rounded-md border border-dashed border-gray-300 bg-white/50 p-6 text-center text-xs text-gray-400">
              {text("Chưa có công việc nào", "No tasks yet")}
            </div>
          ) : (
            tasks.map((task) => (
              <SortableTaskCard
                key={task.id}
                task={task}
                status={column.code}
                isDoneColumn={isDoneCol}
                getName={getName}
                canDrag={canUserDragTask(task, currentUserId, canManageAllTasks)}
                onSelect={onSelectTask}
              />
            ))
          )}
        </div>
      </SortableContext>
    </section>
  );
};

export const ProjectBoardTab: React.FC<ProjectBoardTabProps> = ({
  projectId,
  myProjectRole,
  organizationId,
  initialTaskId,
  onTaskClose,
}) => {
  const { language, text } = useLanguage();
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);
  const [activeTask, setActiveTask] = useState<{
    task: BoardTask;
    status: string;
    isDoneColumn: boolean;
  } | null>(null);
  const [boardError, setBoardError] = useState<string | null>(null);
  const [boardSuccess, setBoardSuccess] = useState<string | null>(null);
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(
    initialTaskId ?? null
  );

  useEffect(() => {
    setSelectedTaskId(initialTaskId ?? null);
  }, [initialTaskId, projectId]);

  const sensors = useSensors(
    useSensor(PointerSensor, {
      activationConstraint: { distance: 5 },
    }),
    useSensor(KeyboardSensor, {
      coordinateGetter: sortableKeyboardCoordinates,
    })
  );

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

  const { data: orgData } = useQuery<Organization>({
    queryKey: ["organization", organizationId],
    queryFn: () => organizationApi.getById(organizationId!),
    enabled: Boolean(organizationId),
  });

  const canManageAllTasks =
    myProjectRole === "PROJECT_MANAGER" ||
    myProjectRole === "OWNER" ||
    orgData?.myRole === "OWNER" ||
    orgData?.myRole === "ORGANIZATION_OWNER" ||
    orgData?.role === "OWNER" ||
    orgData?.role === "ORGANIZATION_OWNER";

  const columns: BoardColumn[] = useMemo(() => {
    if (!board?.columns) return [];
    return [...board.columns].sort((a, b) => a.position - b.position);
  }, [board]);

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

  const moveMutation = useMutation({
    mutationFn: (target: MoveTarget) =>
      taskApi.moveTask(target.task.id, {
        status: target.targetStatus,
        beforeTaskId: target.beforeTaskId,
        afterTaskId: target.afterTaskId,
        version: target.task.version,
      }),
    onMutate: async (target) => {
      setBoardError(null);
      await queryClient.cancelQueries({ queryKey: ["projectBoard", projectId] });
      const previousBoard = queryClient.getQueryData<BoardResponse>([
        "projectBoard",
        projectId,
      ]);
      if (previousBoard) {
        queryClient.setQueryData<BoardResponse>(
          ["projectBoard", projectId],
          applyOptimisticMove(
            previousBoard,
            target.task.id,
            target.targetStatus,
            target.targetIndex
          )
        );
      }
      return { previousBoard };
    },
    onError: (err: unknown, _target, context) => {
      if (context?.previousBoard) {
        queryClient.setQueryData(
          ["projectBoard", projectId],
          context.previousBoard
        );
      }
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setBoardError(
          text("Bạn không có quyền thực hiện thao tác này (không thể chuyển công việc sang Hoàn thành).", "You cannot perform this action (tasks cannot be moved to Done).")
        );
      } else if (norm.status === 409) {
        setBoardError(
          text("Dữ liệu đã thay đổi bởi người khác. Bảng công việc đã được tải lại.", "The data changed. The board has been refreshed.")
        );
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
      } else {
        setBoardError(language === "vi" ? norm.message || "Không thể di chuyển công việc." : "Could not move the task.");
      }
    },
    onSuccess: (updatedTask) => {
      queryClient.setQueryData<BoardResponse>(
        ["projectBoard", projectId],
        (current) => {
          if (!current) return current;
          return {
            ...current,
            columns: current.columns.map((col) => ({
              ...col,
              tasks: col.tasks.map((t) =>
                t.id === updatedTask.id
                  ? { ...t, version: updatedTask.version }
                  : t
              ),
            })),
          };
        }
      );
      queryClient.invalidateQueries({ queryKey: ["projectHistory", projectId] });
    },
  });

  const handleDragStart = (event: DragStartEvent) => {
    const activeId = String(event.active.id);
    for (const col of columns) {
      const found = col.tasks.find((t) => t.id === activeId);
      if (found) {
        setActiveTask({
          task: found,
          status: col.code,
          isDoneColumn: Boolean(col.isDone || col.code === "DONE"),
        });
        break;
      }
    }
  };

  const handleDragEnd = (event: DragEndEvent) => {
    setActiveTask(null);
    if (!event.over || !board) return;

    const activeId = String(event.active.id);
    const overId = String(event.over.id);

    const target = calculateMoveTarget(board, activeId, overId);
    if (!target) return;

    if (!canUserDragTask(target.task, currentUser?.id, canManageAllTasks)) {
      return;
    }

    moveMutation.mutate(target);
  };

  if (isLoading) {
    return (
      <div
        aria-label={text("Đang tải bảng công việc", "Loading task board")}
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
            ? text("Bạn không có quyền xem bảng công việc của dự án này.", "You cannot view this project's task board.")
            : language === "vi" ? norm.message || "Không thể tải dữ liệu bảng công việc." : "Could not load the task board."}
        </p>
        <button
          type="button"
          onClick={() => refetch()}
          className="inline-flex items-center px-4 py-2 text-sm font-medium text-blue-700 border border-blue-200 rounded-md hover:bg-blue-50"
        >
          {text("Thử lại", "Try again")}
        </button>
      </div>
    );
  }

  if (columns.length === 0) {
    return (
      <div className="bg-white p-8 rounded-lg border border-gray-200 text-center text-sm text-gray-500">
        {text("Bảng công việc chưa có cột nào.", "This task board has no columns yet.")}
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <p className="text-sm text-gray-500">
          {text("Nhấn vào thẻ công việc để xem chi tiết, hoặc kéo thả để cập nhật trạng thái.", "Select a task card to view details, or drag it to change its status.")}
        </p>
        {canManageAllTasks && (
          <button
            type="button"
            onClick={() => setIsCreateModalOpen(true)}
            className="inline-flex items-center justify-center gap-2 rounded-md bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 transition shadow-sm"
          >
            <svg
              className="w-4 h-4"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M12 4v16m8-8H4"
              />
            </svg>
            {text("Thêm task", "Add task")}
          </button>
        )}
      </div>

      {boardSuccess && (
        <div
          role="status"
          className="p-4 rounded-md border border-green-200 bg-green-50 text-green-700 text-sm flex items-center justify-between"
        >
          <span>{boardSuccess}</span>
          <button
            type="button"
            onClick={() => setBoardSuccess(null)}
            aria-label={text("Đóng thông báo", "Dismiss notification")}
            className="text-green-600 hover:text-green-800 font-bold ml-4"
          >
            &times;
          </button>
        </div>
      )}

      {boardError && (
        <div
          role="alert"
          className="p-4 rounded-md border border-red-200 bg-red-50 text-red-700 text-sm flex items-center justify-between"
        >
          <span>{boardError}</span>
          <button
            type="button"
            onClick={() => setBoardError(null)}
            aria-label={text("Đóng thông báo lỗi", "Dismiss error")}
            className="text-red-500 hover:text-red-700 font-bold ml-4"
          >
            &times;
          </button>
        </div>
      )}

      <DndContext
        sensors={sensors}
        collisionDetection={closestCorners}
        onDragStart={handleDragStart}
        onDragEnd={handleDragEnd}
      >
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4 items-start">
          {columns.map((column) => (
            <DroppableColumn
              key={column.code}
              column={column}
              getName={getName}
              currentUserId={currentUser?.id}
              canManageAllTasks={canManageAllTasks}
              onSelectTask={(id) => setSelectedTaskId(id)}
            />
          ))}
        </div>

        <DragOverlay>
          {activeTask ? (
            <TaskCardContent
              task={activeTask.task}
              status={activeTask.status}
              isDoneColumn={activeTask.isDoneColumn}
              getName={getName}
              canDrag
              isDragging
            />
          ) : null}
        </DragOverlay>
      </DndContext>

      <CreateTaskModal
        isOpen={isCreateModalOpen}
        projectId={projectId}
        onClose={() => setIsCreateModalOpen(false)}
        onSuccess={(msg) => setBoardSuccess(msg)}
      />

      <TaskDetailModal
        taskId={selectedTaskId}
        projectId={projectId}
        canManageAllTasks={canManageAllTasks}
        onClose={() => {
          setSelectedTaskId(null);
          onTaskClose?.();
        }}
        onSuccess={(msg) => setBoardSuccess(msg)}
      />
    </div>
  );
};
