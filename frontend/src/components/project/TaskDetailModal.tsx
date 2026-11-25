import React, { useEffect, useRef, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { projectApi } from "../../api/project";
import { taskApi } from "../../api/task";
import { normalizeError } from "../../api/client";
import toast from "react-hot-toast";
import { useAuthStore } from "../../store/auth";
import { useUserNames } from "../../hooks/useUserNames";
import { ConfirmDialog } from "../common/ConfirmDialog";
import type {
  ProjectMember,
  TaskPriority,
  TaskResponse,
  TaskStatus,
} from "../../types";

const editTaskSchema = z
  .object({
    title: z
      .string()
      .trim()
      .min(1, "Tiêu đề không được để trống")
      .max(255, "Tiêu đề tối đa 255 ký tự"),
    description: z
      .string()
      .max(4000, "Mô tả tối đa 4000 ký tự")
      .optional(),
    priority: z.enum(["LOW", "MEDIUM", "HIGH", "URGENT"]),
    startDate: z.string().optional(),
    dueDate: z.string().optional(),
  })
  .refine(
    (data) => {
      if (!data.startDate || !data.dueDate) return true;
      return data.dueDate >= data.startDate;
    },
    {
      message: "Hạn chót phải lớn hơn hoặc bằng ngày bắt đầu",
      path: ["dueDate"],
    }
  );

type EditTaskFormValues = z.infer<typeof editTaskSchema>;

interface TaskDetailModalProps {
  taskId: string | null;
  projectId: string;
  canManageAllTasks: boolean;
  onClose: () => void;
  onSuccess?: (message: string) => void;
}

const PRIORITY_OPTIONS: { value: TaskPriority; label: string }[] = [
  { value: "LOW", label: "Thấp" },
  { value: "MEDIUM", label: "Trung bình" },
  { value: "HIGH", label: "Cao" },
  { value: "URGENT", label: "Khẩn cấp" },
];

const STATUS_OPTIONS: { value: TaskStatus; label: string }[] = [
  { value: "TODO", label: "Cần làm" },
  { value: "IN_PROGRESS", label: "Đang thực hiện" },
  { value: "REVIEW", label: "Đang duyệt" },
  { value: "DONE", label: "Hoàn thành" },
];

const toFormValues = (task: TaskResponse): EditTaskFormValues => ({
  title: task.title,
  description: task.description ?? "",
  priority: task.priority,
  startDate: task.startDate ? task.startDate.slice(0, 10) : "",
  dueDate: task.dueDate ? task.dueDate.slice(0, 10) : "",
});

export const TaskDetailModal: React.FC<TaskDetailModalProps> = ({
  taskId,
  projectId,
  canManageAllTasks,
  onClose,
  onSuccess,
}) => {
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);
  const [currentVersion, setCurrentVersion] = useState<number>(1);
  const [selectedStatus, setSelectedStatus] = useState<TaskStatus>("TODO");
  const [selectedAssigneeId, setSelectedAssigneeId] = useState<string>("");
  const [feedback, setFeedback] = useState<{
    type: "success" | "error" | "warning";
    message: string;
  } | null>(null);
  const [isDeleteConfirmOpen, setIsDeleteConfirmOpen] = useState(false);

  const initializedTaskIdRef = useRef<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    getValues,
    formState: { errors, dirtyFields },
  } = useForm<EditTaskFormValues>({
    resolver: zodResolver(editTaskSchema),
    defaultValues: {
      title: "",
      description: "",
      priority: "MEDIUM",
      startDate: "",
      dueDate: "",
    },
  });

  const {
    data: task,
    isLoading,
    isError,
    error,
    refetch,
  } = useQuery({
    queryKey: ["task", taskId],
    queryFn: () => taskApi.getTask(taskId!),
    enabled: Boolean(taskId),
  });

  const { data: membersData } = useQuery({
    queryKey: ["projectMembers", projectId],
    queryFn: () => projectApi.listMembers(projectId),
    enabled: Boolean(taskId) && Boolean(projectId),
  });

  const activeMembers: ProjectMember[] = (membersData || []).filter(
    (m) => m.status !== "REMOVED"
  );

  const userIdsToLookup = [
    ...activeMembers.map((m) => m.userId),
    ...(task?.assigneeIds || []),
    ...(task?.createdBy ? [task.createdBy] : []),
  ];
  const { getName } = useUserNames(userIdsToLookup);

  // Reset form chỉ khi mở task mới (không ghi đè khi đang giữ dirtyFields sau 409)
  useEffect(() => {
    if (!taskId) {
      initializedTaskIdRef.current = null;
      setFeedback(null);
      setIsDeleteConfirmOpen(false);
      return;
    }
    if (task && initializedTaskIdRef.current !== task.id) {
      initializedTaskIdRef.current = task.id;
      setCurrentVersion(task.version);
      setSelectedStatus(task.status);
      setSelectedAssigneeId(task.assigneeIds?.[0] || "");
      setFeedback(null);
      reset(toFormValues(task));
    }
  }, [taskId, task, reset]);

  const reloadLatestOnConflict = async () => {
    if (!taskId) return;
    try {
      const latest = await taskApi.getTask(taskId);
      const currentValues = getValues();
      const latestValues = toFormValues(latest);

      // Giữ nguyên các trường người dùng đang gõ (dirtyFields), cập nhật các trường còn lại và version mới nhất
      const mergedValues: EditTaskFormValues = {
        title: dirtyFields.title ? currentValues.title : latestValues.title,
        description: dirtyFields.description
          ? currentValues.description
          : latestValues.description,
        priority: dirtyFields.priority
          ? currentValues.priority
          : latestValues.priority,
        startDate: dirtyFields.startDate
          ? currentValues.startDate
          : latestValues.startDate,
        dueDate: dirtyFields.dueDate
          ? currentValues.dueDate
          : latestValues.dueDate,
      };

      reset(mergedValues, { keepDirty: true });
      setCurrentVersion(latest.version);
      setSelectedStatus(latest.status);
      setSelectedAssigneeId(latest.assigneeIds?.[0] || "");
      queryClient.setQueryData(["task", taskId], latest);
      queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });

      setFeedback({
        type: "warning",
        message:
          "Dữ liệu công việc đã thay đổi bởi người khác (409). Đã nạp lại phiên bản mới nhất và giữ nguyên nội dung bạn đang chỉnh sửa.",
      });
    } catch {
      setFeedback({
        type: "error",
        message:
          "Dữ liệu đã thay đổi (409) nhưng không thể tải lại phiên bản mới nhất.",
      });
    }
  };

  const updateTaskMutation = useMutation({
    mutationFn: (values: EditTaskFormValues) =>
      taskApi.updateTask(taskId!, {
        title: values.title.trim(),
        description: values.description?.trim() || "",
        priority: values.priority,
        startDate: values.startDate || null,
        dueDate: values.dueDate || null,
        version: currentVersion,
      }),
    onSuccess: (updated) => {
        setCurrentVersion(updated.version);
        reset(toFormValues(updated));
        queryClient.setQueryData(["task", taskId], updated);
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
        setFeedback({ type: "success", message: "Đã cập nhật thông tin công việc." });
        toast.success('Cập nhật công việc thành công.');
      }
        setCurrentVersion(updated.version);
        reset(toFormValues(updated));
        queryClient.setQueryData(["task", taskId], updated);
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
        setFeedback({ type: "success", message: "Đã cập nhật thông tin công việc." });
        toast.success('Cập nhật công việc thành công.');
      }
      setCurrentVersion(updated.version);
      reset(toFormValues(updated));
      queryClient.setQueryData(["task", taskId], updated);
      queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
      setFeedback({
        type: "success",
        message: "Đã cập nhật thông tin công việc.",
      });
    },
    onError: async (err: unknown) => {
        const norm = normalizeError(err);
        if (norm.status === 409) {
          await reloadLatestOnConflict();
          toast.error('Dữ liệu đã thay đổi, đã tải lại.');
        } else if (norm.status === 403) {
          setFeedback({
            type: "error",
            message: "Bạn không có quyền chỉnh sửa công việc này.",
          });
          toast.error('Không có quyền chỉnh sửa công việc.');
        } else {
          setFeedback({
            type: "error",
            message: norm.message || "Không thể cập nhật công việc.",
          });
          toast.error(norm.message || 'Không thể cập nhật công việc.');
        }
      }
      const norm = normalizeError(err);
      if (norm.status === 409) {
        await reloadLatestOnConflict();
      } else if (norm.status === 403) {
        setFeedback({
          type: "error",
          message: "Bạn không có quyền chỉnh sửa công việc này.",
        });
      } else {
        setFeedback({
          type: "error",
          message: norm.message || "Không thể cập nhật công việc.",
        });
      }
    },
  });

  const updateStatusMutation = useMutation({
      mutationFn: (nextStatus: TaskStatus) =>
        taskApi.updateTaskStatus(taskId!, { status: nextStatus, version: currentVersion }),
      onSuccess: (updated) => {
        setCurrentVersion(updated.version);
        setSelectedStatus(updated.status);
        queryClient.setQueryData(["task", taskId], updated);
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
        setFeedback({ type: "success", message: "Đã cập nhật trạng thái công việc." });
        toast.success('Cập nhật trạng thái thành công.');
      },
      onError: async (err: unknown) => {
        const norm = normalizeError(err);
        if (norm.status === 409) {
          await reloadLatestOnConflict();
          toast.error('Dữ liệu đã thay đổi, đã tải lại.');
        } else if (norm.status === 403) {
          if (task) setSelectedStatus(task.status);
          setFeedback({ type: "error", message: "Bạn không có quyền chuyển công việc sang trạng thái này." });
          toast.error('Không có quyền chuyển trạng thái.');
        } else {
          if (task) setSelectedStatus(task.status);
          setFeedback({ type: "error", message: norm.message || "Không thể đổi trạng thái công việc." });
          toast.error(norm.message || 'Không thể đổi trạng thái công việc.');
        }
      },
    });
    mutationFn: (nextStatus: TaskStatus) =>
      taskApi.updateTaskStatus(taskId!, {
        status: nextStatus,
        version: currentVersion,
      }),
    onSuccess: (updated) => {
        setCurrentVersion(updated.version);
        reset(toFormValues(updated));
        queryClient.setQueryData(["task", taskId], updated);
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
        setFeedback({ type: "success", message: "Đã cập nhật thông tin công việc." });
        toast.success('Cập nhật công việc thành công.');
      }
        setCurrentVersion(updated.version);
        reset(toFormValues(updated));
        queryClient.setQueryData(["task", taskId], updated);
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
        setFeedback({ type: "success", message: "Đã cập nhật thông tin công việc." });
        toast.success('Cập nhật công việc thành công.');
      }
      setCurrentVersion(updated.version);
      setSelectedStatus(updated.status);
      queryClient.setQueryData(["task", taskId], updated);
      queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
      setFeedback({
        type: "success",
        message: "Đã cập nhật trạng thái công việc.",
      });
    },
    onError: async (err: unknown) => {
        const norm = normalizeError(err);
        if (norm.status === 409) {
          await reloadLatestOnConflict();
          toast.error('Dữ liệu đã thay đổi, đã tải lại.');
        } else if (norm.status === 403) {
          setFeedback({
            type: "error",
            message: "Bạn không có quyền chỉnh sửa công việc này.",
          });
          toast.error('Không có quyền chỉnh sửa công việc.');
        } else {
          setFeedback({
            type: "error",
            message: norm.message || "Không thể cập nhật công việc.",
          });
          toast.error(norm.message || 'Không thể cập nhật công việc.');
        }
      }
      const norm = normalizeError(err);
      if (norm.status === 409) {
        await reloadLatestOnConflict();
      } else if (norm.status === 403) {
        if (task) setSelectedStatus(task.status);
        setFeedback({
          type: "error",
          message:
            "Bạn không có quyền chuyển công việc sang trạng thái này.",
        });
      } else {
        if (task) setSelectedStatus(task.status);
        setFeedback({
          type: "error",
          message: norm.message || "Không thể đổi trạng thái công việc.",
        });
      }
    },
  });

  const replaceAssigneesMutation = useMutation({
    mutationFn: (assigneeId: string) =>
      taskApi.replaceAssignees(taskId!, {
        assigneeIds: assigneeId ? [assigneeId] : [],
      }),
    onSuccess: (updated) => {
        setCurrentVersion(updated.version);
        reset(toFormValues(updated));
        queryClient.setQueryData(["task", taskId], updated);
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
        setFeedback({ type: "success", message: "Đã cập nhật thông tin công việc." });
        toast.success('Cập nhật công việc thành công.');
      }
        setCurrentVersion(updated.version);
        reset(toFormValues(updated));
        queryClient.setQueryData(["task", taskId], updated);
        queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
        setFeedback({ type: "success", message: "Đã cập nhật thông tin công việc." });
        toast.success('Cập nhật công việc thành công.');
      }
      setCurrentVersion(updated.version);
      setSelectedAssigneeId(updated.assigneeIds?.[0] || "");
      queryClient.setQueryData(["task", taskId], updated);
      queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
      setFeedback({
        type: "success",
        message: "Đã cập nhật người được giao.",
      });
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (task) setSelectedAssigneeId(task.assigneeIds?.[0] || "");
      if (norm.status === 403) {
        setFeedback({
          type: "error",
          message: "Bạn không có quyền thay đổi người được giao.",
        });
      } else {
        setFeedback({
          type: "error",
          message: norm.message || "Không thể cập nhật người được giao.",
        });
      }
    },
  });

  const deleteTaskMutation = useMutation({
    mutationFn: () => taskApi.deleteTask(taskId!),
    onSuccess: () => {
      setIsDeleteConfirmOpen(false);
      queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
      onSuccess?.("Đã xóa công việc thành công.");
      onClose();
    },
    onError: (err: unknown) => {
      setIsDeleteConfirmOpen(false);
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setFeedback({
          type: "error",
          message: "Bạn không có quyền xóa công việc này.",
        });
      } else {
        setFeedback({
          type: "error",
          message: norm.message || "Không thể xóa công việc.",
        });
      }
    },
  });

  if (!taskId) return null;

  const isAssignee = Boolean(
    currentUser?.id && task?.assigneeIds?.includes(currentUser.id)
  );
  const canChangeStatus = canManageAllTasks || isAssignee;
  const isBusy =
    updateTaskMutation.isPending ||
    updateStatusMutation.isPending ||
    replaceAssigneesMutation.isPending ||
    deleteTaskMutation.isPending;

  return (
    <>
      <div className="fixed inset-0 z-50 overflow-y-auto">
        <div
          className="fixed inset-0 bg-black/50 transition-opacity"
          onClick={() => !isBusy && onClose()}
          aria-hidden="true"
        />

        <div className="flex min-h-full items-center justify-center p-4">
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="task-detail-title"
            className="relative z-10 w-full max-w-2xl rounded-lg bg-white p-6 shadow-xl"
          >
            <div className="flex items-center justify-between border-b border-gray-200 pb-3">
              <div>
                <h3
                  id="task-detail-title"
                  className="text-lg font-semibold text-gray-900"
                >
                  Chi tiết công việc
                </h3>
                {task && (
                  <p className="text-xs text-gray-500 mt-0.5">
                    Phiên bản: v{currentVersion} &middot; Người tạo:{" "}
                    {getName(task.createdBy)}
                  </p>
                )}
              </div>
              <button
                type="button"
                onClick={onClose}
                disabled={isBusy}
                aria-label="Đóng"
                className="text-gray-400 hover:text-gray-600 text-xl leading-none disabled:opacity-50"
              >
                &times;
              </button>
            </div>

            {isLoading ? (
              <div className="py-10 text-center text-sm text-gray-500 animate-pulse">
                Đang tải chi tiết công việc...
              </div>
            ) : isError || !task ? (
              <div className="py-8 text-center space-y-3">
                <p className="text-sm text-red-600">
                  {normalizeError(error).message ||
                    "Không thể tải chi tiết công việc."}
                </p>
                <button
                  type="button"
                  onClick={() => refetch()}
                  className="px-3 py-1.5 text-xs font-medium text-indigo-600 border border-indigo-200 rounded-md hover:bg-indigo-50"
                >
                  Thử lại
                </button>
              </div>
            ) : (
              <div className="mt-4 space-y-5">
                {feedback && (
                  <div
                    role="alert"
                    className={`rounded-md border p-3 text-sm ${
                      feedback.type === "success"
                        ? "border-green-200 bg-green-50 text-green-700"
                        : feedback.type === "warning"
                        ? "border-amber-300 bg-amber-50 text-amber-800"
                        : "border-red-200 bg-red-50 text-red-700"
                    }`}
                  >
                    {feedback.message}
                  </div>
                )}

                {/* Trạng thái & Người được giao */}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 rounded-md bg-gray-50 p-4 border border-gray-200">
                  <div>
                    <label
                      htmlFor="detail-task-status"
                      className="block text-xs font-semibold text-gray-600 uppercase tracking-wider mb-1"
                    >
                      Trạng thái
                    </label>
                    <select
                      id="detail-task-status"
                      value={selectedStatus}
                      disabled={!canChangeStatus || updateStatusMutation.isPending}
                      onChange={(e) => {
                        const next = e.target.value as TaskStatus;
                        setSelectedStatus(next);
                        updateStatusMutation.mutate(next);
                      }}
                      className="w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 disabled:bg-gray-100 disabled:text-gray-500"
                    >
                      {STATUS_OPTIONS.map((opt) => {
                        const disableDone =
                          opt.value === "DONE" &&
                          task.status === "REVIEW" &&
                          !canManageAllTasks;
                        return (
                          <option
                            key={opt.value}
                            value={opt.value}
                            disabled={disableDone}
                          >
                            {opt.label}
                          </option>
                        );
                      })}
                    </select>
                  </div>

                  <div>
                    <label
                      htmlFor="detail-task-assignee"
                      className="block text-xs font-semibold text-gray-600 uppercase tracking-wider mb-1"
                    >
                      Người được giao
                    </label>
                    {canManageAllTasks ? (
                      <select
                        id="detail-task-assignee"
                        value={selectedAssigneeId}
                        disabled={replaceAssigneesMutation.isPending}
                        onChange={(e) => {
                          const nextId = e.target.value;
                          setSelectedAssigneeId(nextId);
                          replaceAssigneesMutation.mutate(nextId);
                        }}
                        className="w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 disabled:bg-gray-100"
                      >
                        <option value="">-- Chưa giao --</option>
                        {activeMembers.map((m) => (
                          <option key={m.userId} value={m.userId}>
                            {getName(m.userId)}
                          </option>
                        ))}
                      </select>
                    ) : (
                      <div className="rounded-md border border-gray-200 bg-white px-3 py-2 text-sm text-gray-700">
                        {selectedAssigneeId
                          ? getName(selectedAssigneeId)
                          : "Chưa giao"}
                      </div>
                    )}
                  </div>
                </div>

                {/* Form nội dung chi tiết */}
                <form
                  onSubmit={handleSubmit((values) =>
                    updateTaskMutation.mutate(values)
                  )}
                  className="space-y-4"
                >
                  <div>
                    <label
                      htmlFor="detail-task-title-input"
                      className="block text-sm font-medium text-gray-700 mb-1"
                    >
                      Tiêu đề <span className="text-red-500">*</span>
                    </label>
                    <input
                      id="detail-task-title-input"
                      type="text"
                      readOnly={!canManageAllTasks}
                      {...register("title")}
                      className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 read-only:bg-gray-100"
                    />
                    {errors.title && (
                      <p className="mt-1 text-xs text-red-600">
                        {errors.title.message}
                      </p>
                    )}
                  </div>

                  <div>
                    <label
                      htmlFor="detail-task-description"
                      className="block text-sm font-medium text-gray-700 mb-1"
                    >
                      Mô tả
                    </label>
                    <textarea
                      id="detail-task-description"
                      rows={3}
                      readOnly={!canManageAllTasks}
                      {...register("description")}
                      className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 read-only:bg-gray-100"
                    />
                    {errors.description && (
                      <p className="mt-1 text-xs text-red-600">
                        {errors.description.message}
                      </p>
                    )}
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                    <div>
                      <label
                        htmlFor="detail-task-priority"
                        className="block text-sm font-medium text-gray-700 mb-1"
                      >
                        Độ ưu tiên
                      </label>
                      <select
                        id="detail-task-priority"
                        disabled={!canManageAllTasks}
                        {...register("priority")}
                        className="w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 disabled:bg-gray-100"
                      >
                        {PRIORITY_OPTIONS.map((opt) => (
                          <option key={opt.value} value={opt.value}>
                            {opt.label}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div>
                      <label
                        htmlFor="detail-task-start-date"
                        className="block text-sm font-medium text-gray-700 mb-1"
                      >
                        Ngày bắt đầu
                      </label>
                      <input
                        id="detail-task-start-date"
                        type="date"
                        readOnly={!canManageAllTasks}
                        {...register("startDate")}
                        className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 read-only:bg-gray-100"
                      />
                    </div>

                    <div>
                      <label
                        htmlFor="detail-task-due-date"
                        className="block text-sm font-medium text-gray-700 mb-1"
                      >
                        Hạn chót
                      </label>
                      <input
                        id="detail-task-due-date"
                        type="date"
                        readOnly={!canManageAllTasks}
                        {...register("dueDate")}
                        className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 read-only:bg-gray-100"
                      />
                      {errors.dueDate && (
                        <p className="mt-1 text-xs text-red-600">
                          {errors.dueDate.message}
                        </p>
                      )}
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-gray-200">
                    <div>
                      {canManageAllTasks && (
                        <button
                          type="button"
                          onClick={() => setIsDeleteConfirmOpen(true)}
                          disabled={isBusy}
                          className="rounded-md border border-red-300 bg-white px-3.5 py-2 text-sm font-medium text-red-600 hover:bg-red-50 disabled:opacity-50"
                        >
                          Xóa task
                        </button>
                      )}
                    </div>

                    <div className="flex items-center gap-3">
                      <button
                        type="button"
                        onClick={onClose}
                        disabled={isBusy}
                        className="rounded-md border border-gray-300 bg-white px-4 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50"
                      >
                        Đóng
                      </button>
                      {canManageAllTasks && (
                        <button
                          type="submit"
                          disabled={isBusy}
                          className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
                        >
                          {updateTaskMutation.isPending && (
                            <svg
                              className="h-4 w-4 animate-spin text-white"
                              fill="none"
                              viewBox="0 0 24 24"
                            >
                              <circle
                                className="opacity-25"
                                cx="12"
                                cy="12"
                                r="10"
                                stroke="currentColor"
                                strokeWidth="4"
                              />
                              <path
                                className="opacity-75"
                                fill="currentColor"
                                d="M4 12a8 8 0 018-8v8H4z"
                              />
                            </svg>
                          )}
                          Lưu thay đổi
                        </button>
                      )}
                    </div>
                  </div>
                </form>
              </div>
            )}
          </div>
        </div>
      </div>

      <ConfirmDialog
        isOpen={isDeleteConfirmOpen}
        title="Xóa công việc"
        message={
          task
            ? `Bạn có chắc chắn muốn xóa công việc "${task.title}"? Hành động này không thể hoàn tác.`
            : ""
        }
        confirmText="Xóa task"
        isDestructive
        isLoading={deleteTaskMutation.isPending}
        onConfirm={() => deleteTaskMutation.mutate()}
        onCancel={() => setIsDeleteConfirmOpen(false)}
      />
    </>
  );
};
