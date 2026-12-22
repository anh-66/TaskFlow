import React, { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import toast from "react-hot-toast";
import { projectApi } from "../../api/project";
import { taskApi } from "../../api/task";
import { normalizeError } from "../../api/client";
import { useUserNames } from "../../hooks/useUserNames";
import type { ProjectMember, TaskPriority } from "../../types";
import { useLanguage } from "../../i18n/LanguageContext";

const createTaskSchema = z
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
    assigneeId: z.string().optional(),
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

type CreateTaskFormValues = z.infer<typeof createTaskSchema>;

interface CreateTaskModalProps {
  isOpen: boolean;
  projectId: string;
  onClose: () => void;
  onSuccess?: (message: string) => void;
}

const PRIORITY_OPTIONS: { value: TaskPriority; label: string }[] = [
  { value: "LOW", label: "Thấp" },
  { value: "MEDIUM", label: "Trung bình" },
  { value: "HIGH", label: "Cao" },
  { value: "URGENT", label: "Khẩn cấp" },
];

export const CreateTaskModal: React.FC<CreateTaskModalProps> = ({
  isOpen,
  projectId,
  onClose,
  onSuccess,
}) => {
  const { language, text } = useLanguage();
  const queryClient = useQueryClient();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CreateTaskFormValues>({
    resolver: zodResolver(createTaskSchema),
    defaultValues: {
      title: "",
      description: "",
      priority: "MEDIUM",
      startDate: "",
      dueDate: "",
      assigneeId: "",
    },
  });

  useEffect(() => {
    if (isOpen) {
      setServerError(null);
      reset({
        title: "",
        description: "",
        priority: "MEDIUM",
        startDate: "",
        dueDate: "",
        assigneeId: "",
      });
    }
  }, [isOpen, reset]);

  const { data: membersData } = useQuery({
    queryKey: ["projectMembers", projectId],
    queryFn: () => projectApi.listMembers(projectId),
    enabled: isOpen && Boolean(projectId),
  });

  const activeMembers: ProjectMember[] = (membersData || []).filter(
    (m) => m.status !== "REMOVED"
  );
  const { getName } = useUserNames(activeMembers.map((m) => m.userId));

  const createMutation = useMutation({
    mutationFn: (values: CreateTaskFormValues) =>
      taskApi.createTask({
        projectId,
        title: values.title.trim(),
        description: values.description?.trim() || undefined,
        status: "TODO",
        priority: values.priority,
        startDate: values.startDate || undefined,
        dueDate: values.dueDate || undefined,
        assigneeIds: values.assigneeId ? [values.assigneeId] : [],
      }),
    onSuccess: () => {
      toast.success(text("Đã tạo công việc mới thành công.", "Task created successfully."));
      queryClient.invalidateQueries({ queryKey: ["projectBoard", projectId] });
      queryClient.invalidateQueries({ queryKey: ["projectHistory", projectId] });
      onSuccess?.(text("Đã tạo công việc mới thành công.", "Task created successfully."));
      onClose();
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setServerError(text("Bạn không có quyền tạo công việc trong dự án này.", "You cannot create tasks in this project."));
        toast.error(text("Không có quyền tạo công việc.", "You cannot create tasks."));
      } else if (norm.status === 422) {
        setServerError(
          language === "vi" ? norm.message || "Không thể tạo công việc (kiểm tra trạng thái dự án hoặc người được giao)." : "Could not create the task. Check the project status and assignee."
        );
        toast.error(language === "vi" ? norm.message || "Lỗi tạo công việc." : "Could not create the task.");
      } else {
        setServerError(language === "vi" ? norm.message || "Không thể tạo công việc mới." : "Could not create the task.");
        toast.error(language === "vi" ? norm.message || "Không thể tạo công việc." : "Could not create the task.");
      }
    },
  });

  if (!isOpen) return null;

  const onSubmit = (values: CreateTaskFormValues) => {
    setServerError(null);
    createMutation.mutate(values);
  };

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      <div
        className="fixed inset-0 bg-black/50 transition-opacity"
        onClick={() => !createMutation.isPending && onClose()}
        aria-hidden="true"
      />

      <div className="flex min-h-full items-center justify-center p-4">
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="create-task-title"
          className="relative z-10 w-full max-w-lg rounded-lg bg-white p-6 shadow-xl"
        >
          <div className="flex items-center justify-between border-b border-gray-200 pb-3">
            <h3
              id="create-task-title"
              className="text-lg font-semibold text-gray-900"
            >
              {text("Thêm công việc mới", "Create a task")}
            </h3>
            <button
              type="button"
              onClick={onClose}
              disabled={createMutation.isPending}
              aria-label={text("Đóng", "Close")}
              className="text-gray-400 hover:text-gray-600 text-xl leading-none disabled:opacity-50"
            >
              &times;
            </button>
          </div>

          <form onSubmit={handleSubmit(onSubmit)} className="mt-4 space-y-4">
            {serverError && (
              <div
                role="alert"
                className="rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-700"
              >
                {serverError}
              </div>
            )}

            <div>
              <label
                htmlFor="create-task-title-input"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Tiêu đề", "Title")} <span className="text-red-500">*</span>
              </label>
              <input
                id="create-task-title-input"
                type="text"
                {...register("title")}
                placeholder={text("Nhập tiêu đề công việc...", "Enter a task title...")}
                className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
              />
              {errors.title && (
                <p className="mt-1 text-xs text-red-600">
                  {language === "vi" ? errors.title.message : errors.title.message === "Tiêu đề không được để trống" ? "Title is required." : "Title must be 255 characters or fewer."}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="create-task-description"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Mô tả", "Description")}
              </label>
              <textarea
                id="create-task-description"
                rows={3}
                {...register("description")}
                placeholder={text("Mô tả chi tiết yêu cầu công việc...", "Describe the task...")}
                className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
              />
              {errors.description && (
                <p className="mt-1 text-xs text-red-600">
                  {language === "vi" ? errors.description.message : "Description must be 4,000 characters or fewer."}
                </p>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label
                  htmlFor="create-task-priority"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  {text("Độ ưu tiên", "Priority")}
                </label>
                <select
                  id="create-task-priority"
                  {...register("priority")}
                  className="w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
                >
                  {PRIORITY_OPTIONS.map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {text(opt.label, ({ LOW: "Low", MEDIUM: "Medium", HIGH: "High", URGENT: "Urgent" } as Record<string, string>)[opt.value])}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label
                  htmlFor="create-task-assignee"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  {text("Người được giao", "Assignee")}
                </label>
                <select
                  id="create-task-assignee"
                  {...register("assigneeId")}
                  className="w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
                >
                  <option value="">-- {text("Chưa giao", "Unassigned")} --</option>
                  {activeMembers.map((member) => (
                    <option key={member.userId} value={member.userId}>
                      {getName(member.userId)}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label
                  htmlFor="create-task-start-date"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  {text("Ngày bắt đầu", "Start date")}
                </label>
                <input
                  id="create-task-start-date"
                  type="date"
                  {...register("startDate")}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
                />
              </div>

              <div>
                <label
                  htmlFor="create-task-due-date"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  {text("Hạn chót", "Due date")}
                </label>
                <input
                  id="create-task-due-date"
                  type="date"
                  {...register("dueDate")}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
                />
                {errors.dueDate && (
                  <p className="mt-1 text-xs text-red-600">
                    {language === "vi" ? errors.dueDate.message : "The due date must be on or after the start date."}
                  </p>
                )}
              </div>
            </div>

            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={onClose}
                disabled={createMutation.isPending}
                className="rounded-md border border-gray-300 bg-white px-4 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50"
              >
                {text("Hủy", "Cancel")}
              </button>
              <button
                type="submit"
                disabled={createMutation.isPending}
                className="inline-flex items-center gap-2 rounded-md bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 disabled:opacity-50"
              >
                {createMutation.isPending && (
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
                {text("Tạo công việc", "Create task")}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
