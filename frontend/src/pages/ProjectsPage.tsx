import React, { useState } from "react";
import { useParams } from "react-router-dom";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { projectApi } from "../api/project";
import { organizationApi } from "../api/organization";
import { normalizeError } from "../api/client";
import { useAuthStore } from "../store/auth";
import { ConfirmDialog } from "../components/common/ConfirmDialog";
import type { Project, ProjectStatusFilter } from "../types";
import { useLanguage } from "../i18n/LanguageContext";

const PAGE_SIZE = 10;

const createProjectBaseSchema = z.object({
  name: z.string().min(1, "Tên dự án không được để trống").max(200, "Tên dự án tối đa 200 ký tự"),
  description: z.string().max(1000, "Mô tả tối đa 1000 ký tự").optional(),
  priority: z.enum(["LOW", "MEDIUM", "HIGH", "URGENT"] as const).optional(),
  startDate: z.string().optional(),
  endDate: z.string().optional(),
});

const dateRangeRefine = (data: { startDate?: string; endDate?: string }) => {
  if (!data.startDate || !data.endDate) return true;
  return data.endDate >= data.startDate;
};

const createProjectSchema = createProjectBaseSchema.refine(dateRangeRefine, {
  message: "Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu",
  path: ["endDate"],
});

type CreateProjectFormValues = z.infer<typeof createProjectSchema>;

const updateProjectSchema = createProjectBaseSchema.partial().refine(dateRangeRefine, {
  message: "Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu",
  path: ["endDate"],
});

type UpdateProjectFormValues = z.infer<typeof updateProjectSchema>;

const PRIORITY_COLORS: Record<string, string> = {
  LOW: "bg-green-100 text-green-800 border border-green-200",
  MEDIUM: "bg-blue-100 text-blue-800 border border-blue-200",
  HIGH: "bg-orange-100 text-orange-800 border border-orange-200",
  URGENT: "bg-red-100 text-red-800 border border-red-200",
};

const isPmOrOwner = (role?: string): boolean =>
  role === "OWNER" || role === "ADMIN";

const toLocalDateTime = (date: string): string => `${date}T00:00:00`;

const getCreateProjectDates = (startDate?: string, endDate?: string) => {
  const tomorrow = new Date();
  tomorrow.setHours(9, 0, 0, 0);
  tomorrow.setDate(tomorrow.getDate() + 1);

  let resolvedStart = startDate
    ? new Date(`${startDate}T09:00:00`)
    : tomorrow;

  if (resolvedStart <= new Date()) {
    resolvedStart = new Date();
    resolvedStart.setSeconds(0, 0);
    resolvedStart.setDate(resolvedStart.getDate() + 1);
    resolvedStart.setHours(9, 0, 0, 0);
  }

  const resolvedEnd = endDate
    ? new Date(`${endDate}T09:00:00`)
    : new Date(resolvedStart);

  if (!endDate) {
    resolvedEnd.setDate(resolvedEnd.getDate() + 7);
  }

  const formatDate = (date: Date) => {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return `${year}-${month}-${day}`;
  };

  return {
    startDate: toLocalDateTime(formatDate(resolvedStart)),
    endDate: toLocalDateTime(formatDate(resolvedEnd)),
  };
};

export const ProjectsPage: React.FC = () => {
  const { language, text } = useLanguage();
  const priorityLabels: Record<string, string> = {
    LOW: text("Thấp", "Low"),
    MEDIUM: text("Trung bình", "Medium"),
    HIGH: text("Cao", "High"),
    URGENT: text("Khẩn cấp", "Urgent"),
  };
  const statusLabels: Record<string, string> = {
    ACTIVE: text("Đang hoạt động", "Active"),
    ARCHIVED: text("Đã lưu trữ", "Archived"),
    CANCELLED: text("Đã hủy", "Cancelled"),
  };
  const roleLabels: Record<string, string> = {
    OWNER: text("Chủ sở hữu", "Owner"),
    ADMIN: text("Quản trị viên", "Administrator"),
    MEMBER: text("Thành viên", "Member"),
  };
  const { orgId } = useParams<{ orgId: string }>();
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);

  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<ProjectStatusFilter>("ALL");
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [isEditModalOpen, setIsEditModalOpen] = useState(false);
  const [editingProject, setEditingProject] = useState<Project | null>(null);
  const [projectToArchive, setProjectToArchive] = useState<Project | null>(null);
  const [projectToDelete, setProjectToDelete] = useState<Project | null>(null);
  const [notification, setNotification] = useState<{
    type: "success" | "error";
    message: string;
  } | null>(null);

  const {
    data: organization,
  } = useQuery({
    queryKey: ["organization", orgId],
    queryFn: () => organizationApi.getById(orgId!),
    enabled: Boolean(orgId),
  });

  const {
    data: orgMembersPage,
  } = useQuery({
    queryKey: ["orgMembers", orgId],
    queryFn: () => organizationApi.listMembers(orgId!, 0, 100),
    enabled: Boolean(orgId),
  });

  const myOrgMember = (orgMembersPage?.content || []).find(
    (m) => m.userId === currentUser?.id
  );

  const isOrgOwner =
    myOrgMember?.role === "OWNER" ||
    myOrgMember?.role === "ORGANIZATION_OWNER" ||
    organization?.myRole === "OWNER" ||
    organization?.role === "OWNER" ||
    (Boolean(currentUser?.id) && organization?.createdBy === currentUser?.id);

  const {
    data: projectPage,
    isLoading: isProjectsLoading,
    isError: isProjectsError,
    error: projectsError,
    refetch: refetchProjects,
  } = useQuery({
    queryKey: ["projects", orgId, page, PAGE_SIZE, statusFilter],
    queryFn: () => projectApi.listByOrg(orgId!, page, PAGE_SIZE, statusFilter),
    enabled: Boolean(orgId),
  });

  const projects: Project[] = projectPage?.content || [];
  const totalPages = projectPage?.totalPages || 0;
  const totalElements = projectPage?.totalElements || 0;    const createMutation = useMutation({
    mutationFn: (data: CreateProjectFormValues) => {
      const dates = getCreateProjectDates(data.startDate, data.endDate);
      return projectApi.create(orgId!, {
        name: data.name.trim(),
        description: data.description?.trim() || undefined,
        priority: data.priority ?? "MEDIUM",
        startDate: dates.startDate,
        endDate: dates.endDate,
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["projects", orgId] });
      setNotification({ type: "success", message: text("Tạo dự án thành công!", "Project created successfully!") });
      setIsCreateModalOpen(false);
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setNotification({ type: "error", message: text("Bạn không có quyền tạo dự án.", "You cannot create projects.") });
      } else {
        setNotification({ type: "error", message: language === "vi" ? norm.message || "Tạo dự án thất bại" : "Could not create the project." });
      }
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ projectId, data }: { projectId: string; data: UpdateProjectFormValues }) =>
      projectApi.update(projectId, {
        ...(data.name !== undefined && { name: data.name.trim() }),
        ...(data.description !== undefined && { description: data.description?.trim() || undefined }),
        ...(data.priority !== undefined && { priority: data.priority }),
        ...(data.startDate !== undefined && { startDate: data.startDate || undefined }),
        ...(data.endDate !== undefined && { endDate: data.endDate || undefined }),
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["projects", orgId] });
      setNotification({ type: "success", message: text("Cập nhật dự án thành công!", "Project updated successfully!") });
      setIsEditModalOpen(false);
      setEditingProject(null);
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 409) {
        setNotification({ type: "error", message: text("Dữ liệu đã thay đổi. Vui lòng tải lại trang.", "The data has changed. Please reload the page.") });
        refetchProjects();
      } else if (norm.status === 403) {
        setNotification({ type: "error", message: text("Bạn không có quyền sửa dự án này.", "You cannot edit this project.") });
      } else {
        setNotification({ type: "error", message: language === "vi" ? norm.message || "Cập nhật dự án thất bại" : "Could not update the project." });
      }
    },
  });

  const archiveMutation = useMutation({
    mutationFn: (projectId: string) => projectApi.archive(projectId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["projects", orgId] });
      setNotification({ type: "success", message: text("Đã lưu trữ dự án.", "Project archived.") });
      setProjectToArchive(null);
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setNotification({ type: "error", message: text("Bạn không có quyền lưu trữ dự án này.", "You cannot archive this project.") });
      } else if (norm.status === 409) {
        setNotification({ type: "error", message: text("Dữ liệu đã thay đổi. Vui lòng tải lại trang.", "The data has changed. Please reload the page.") });
        refetchProjects();
      } else {
        setNotification({ type: "error", message: language === "vi" ? norm.message || "Lưu trữ dự án thất bại" : "Could not archive the project." });
      }
      setProjectToArchive(null);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (projectId: string) => projectApi.delete(projectId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["projects", orgId] });
      setNotification({ type: "success", message: text("Đã xóa dự án thành công.", "Project deleted.") });
      setProjectToDelete(null);
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      if (norm.status === 403) {
        setNotification({ type: "error", message: text("Chỉ chủ tổ chức mới có quyền xóa dự án.", "Only organization owners can delete projects.") });
      } else {
        setNotification({ type: "error", message: language === "vi" ? norm.message || "Xóa dự án thất bại" : "Could not delete the project." });
      }
      setProjectToDelete(null);
    },
  });

  const handleCreateSubmit = (values: CreateProjectFormValues) => {
    createMutation.mutate(values);
  };

  const handleUpdateSubmit = (values: UpdateProjectFormValues) => {
    if (!editingProject) return;
    updateMutation.mutate({ projectId: editingProject.id, data: values });
  };

  if (!orgId) {
    return (
      <div className="p-6 bg-white rounded-lg shadow-sm border border-gray-200">
        <p className="text-gray-600">{text("Vui lòng chọn một tổ chức hợp lệ.", "Please select a valid organization.")}</p>
      </div>
    );
  }  return (
    <div className="max-w-6xl mx-auto space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-white p-6 rounded-lg shadow-sm border border-gray-200">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">{text("Dự án", "Projects")}</h1>
          <p className="text-sm text-gray-500 mt-1">
            {text("Quản lý các dự án trong tổ chức", "Manage projects in this organization")}
          </p>
        </div>
        {isOrgOwner && (
          <button
            type="button"
            onClick={() => setIsCreateModalOpen(true)}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 bg-blue-700 text-white font-medium text-sm rounded-md hover:bg-blue-800 transition focus:outline-none focus:ring-2 focus:ring-blue-600 shadow-sm"
          >
            <svg
              className="w-5 h-5"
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
            {text("Tạo dự án", "Create project")}
          </button>
        )}
      </div>

      {notification && (
        <div
          className={`p-4 rounded-md border flex items-center justify-between text-sm ${
            notification.type === "success"
              ? "bg-green-50 border-green-200 text-green-700"
              : "bg-red-50 border-red-200 text-red-700"
          }`}
        >
          <span>{notification.message}</span>
          <button
            type="button"
            onClick={() => setNotification(null)}
            className="text-gray-400 hover:text-gray-600 font-bold ml-4"
          >
            &times;
          </button>
        </div>
      )}

      <div className="bg-white p-4 rounded-lg shadow-sm border border-gray-200">
        <div className="flex flex-wrap items-center gap-4">
          <span className="text-sm font-medium text-gray-700">{text("Trạng thái:", "Status:")}</span>
          <div className="flex gap-2">
            {(["ALL", "ACTIVE", "ARCHIVED"] as const).map((filter) => (
              <button
                key={filter}
                type="button"
                onClick={() => {
                  setStatusFilter(filter);
                  setPage(0);
                }}
                className={`px-3 py-1.5 rounded-md text-sm font-medium border transition ${
                  statusFilter === filter
                    ? "bg-blue-700 border-blue-700 text-white"
                    : "bg-white border-gray-300 text-gray-700 hover:bg-gray-50"
                }`}
              >
                {filter === "ALL"
                  ? text("Tất cả", "All")
                  : filter === "ACTIVE"
                  ? text("Đang hoạt động", "Active")
                  : text("Đã lưu trữ", "Archived")}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="bg-white rounded-lg shadow-sm border border-gray-200 overflow-hidden">
        <div className="px-6 py-4 border-b border-gray-200 bg-gray-50/50 flex items-center justify-between">
          <h2 className="text-base font-semibold text-gray-900">
            {text("Danh sách dự án", "Project list")} ({projects.length})
          </h2>
        </div>

        {isProjectsLoading ? (
          <div className="p-8 text-center text-gray-500 text-sm animate-pulse">
            {text("Đang tải danh sách dự án...", "Loading projects...")}
          </div>
        ) : isProjectsError ? (
          <div className="p-6 text-center text-red-600 text-sm">
            {language === "vi" ? normalizeError(projectsError).message || "Không thể tải danh sách dự án" : "Could not load projects."}
          </div>
        ) : projects.length === 0 ? (
          <div className="p-8 text-center text-gray-500 text-sm">
            {statusFilter === "ACTIVE" || statusFilter === "ARCHIVED"
              ? text("Không có dự án nào với trạng thái đã chọn.", "No projects match the selected status.")
              : isOrgOwner
              ? text("Chưa có dự án nào. Hãy tạo dự án đầu tiên!", "No projects yet. Create the first one!")
              : text("Chưa có dự án nào trong tổ chức này.", "This organization has no projects yet.")}
          </div>
        ) : (          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-sm">
              <thead className="bg-gray-50 text-gray-600 font-medium text-xs uppercase tracking-wider">
                <tr>
                  <th scope="col" className="px-6 py-3 text-left">{text("Tên dự án", "Project name")}</th>
                  <th scope="col" className="px-6 py-3 text-left">{text("Mô tả", "Description")}</th>
                  <th scope="col" className="px-6 py-3 text-left">{text("Ưu tiên", "Priority")}</th>
                  <th scope="col" className="px-6 py-3 text-left">{text("Ngày bắt đầu", "Start date")}</th>
                  <th scope="col" className="px-6 py-3 text-left">{text("Ngày kết thúc", "End date")}</th>
                  <th scope="col" className="px-6 py-3 text-left">{text("Trạng thái", "Status")}</th>
                  <th scope="col" className="px-6 py-3 text-left">{text("Vai trò của tôi", "My role")}</th>
                  <th scope="col" className="px-6 py-3 text-right">{text("Thao tác", "Actions")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-200 bg-white">
                {projects.map((project) => {
                  const priorityKey = (
                    project.priority ?? "MEDIUM"
                  ) as keyof typeof PRIORITY_COLORS;
                  return (
                    <tr
                      key={project.id}
                      className="hover:bg-gray-50/70 transition"
                    >
                      <td className="px-6 py-4 whitespace-nowrap">
                        <div className="font-medium text-gray-900">
                          {project.name}
                        </div>
                      </td>
                      <td className="px-6 py-4">
                        <p className="text-gray-600 line-clamp-2">
                          {project.description || text("Không có mô tả", "No description")}
                        </p>
                      </td>
                      <td className="px-6 py-4">
                        <span className={`inline-flex px-2.5 py-0.5 rounded text-xs font-semibold border ${PRIORITY_COLORS[priorityKey]}`}>
                          {priorityLabels[project.priority ?? "MEDIUM"]}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span className="text-gray-500">
                          {project.startDate
                            ? new Date(project.startDate).toLocaleDateString(language === "vi" ? "vi-VN" : "en-US")
                            : "-"}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span className="text-gray-500">
                          {project.endDate
                            ? new Date(project.endDate).toLocaleDateString(language === "vi" ? "vi-VN" : "en-US")
                            : "-"}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span className={`inline-flex items-center gap-1.5 text-xs font-medium ${project.status === "ACTIVE" ? "text-green-700" : "text-gray-500"}`}>
                          <span
                            className={`w-1.5 h-1.5 rounded-full ${project.status === "ACTIVE" ? "bg-green-500" : "bg-gray-400"}`}
                          />
                          {statusLabels[project.status ?? "ACTIVE"] ?? project.status}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap">
                        <span className="inline-flex px-2 py-0.5 rounded text-xs font-medium bg-gray-100 text-gray-800">
                          {roleLabels[project.myProjectRole ?? "MEMBER"] ?? project.myProjectRole}
                        </span>
                      </td>
                      <td className="px-6 py-4 whitespace-nowrap text-right text-xs">
                        {isOrgOwner && (
                          <button
                            type="button"
                            onClick={() => {
                              setProjectToDelete(project);
                            }}
                            className="text-red-600 hover:text-red-800 font-medium transition mr-3"
                          >
                            {text("Xóa", "Delete")}
                          </button>
                        )}
                        <button
                          type="button"
                          onClick={() => {
                            setEditingProject(project);
                            setIsEditModalOpen(true);
                          }}
                          className="text-blue-700 hover:text-blue-900 font-medium transition mr-3"
                        >
                          {text("Sửa", "Edit")}
                        </button>
                        {isPmOrOwner(project.myProjectRole) && (
                          <button
                            type="button"
                            onClick={() => {
                              setProjectToArchive(project);
                            }}
                            className="text-amber-600 hover:text-amber-800 font-medium transition"
                          >
                            {text("Lưu trữ", "Archive")}
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}        {totalPages > 1 && (
          <div className="flex items-center justify-between bg-white px-4 py-3 rounded-lg border border-gray-200">
            <div className="text-sm text-gray-600">
              {text("Hiển thị trang", "Showing page")} <span className="font-semibold">{page + 1}</span> /{" "}
              <span className="font-semibold">{totalPages}</span> ({text("Tổng số", "Total")} {totalElements} {text("dự án", "projects")})
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                disabled={page === 0}
                className="px-3 py-1.5 border border-gray-300 rounded text-sm text-gray-700 hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed"
              >
                {text("Trang trước", "Previous")}
              </button>
              <button
                type="button"
                onClick={() =>
                  setPage((p) => Math.min(totalPages - 1, p + 1))
                }
                disabled={page >= totalPages - 1}
                className="px-3 py-1.5 border border-gray-300 rounded text-sm text-gray-700 hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed"
              >
                {text("Trang sau", "Next")}
              </button>
            </div>
          </div>
        )}
      </div>

      <ProjectModal
        isOpen={isCreateModalOpen}
        mode="create"
        onClose={() => setIsCreateModalOpen(false)}
        onSubmit={handleCreateSubmit}
        isSubmitting={createMutation.isPending}
      />
      <ProjectModal
        isOpen={isEditModalOpen}
        mode="edit"
        project={editingProject ?? undefined}
        onClose={() => {
          setIsEditModalOpen(false);
          setEditingProject(null);
        }}
        onSubmit={handleUpdateSubmit}
        isSubmitting={updateMutation.isPending}
      />

      <ConfirmDialog
        isOpen={Boolean(projectToArchive)}
        title={text("Lưu trữ dự án", "Archive project")}
        message={text(
          `Bạn có chắc chắn muốn lưu trữ dự án "${projectToArchive?.name ?? ""}"? Dữ liệu dự án sẽ không còn hiển thị trong danh sách active.`,
          `Are you sure you want to archive "${projectToArchive?.name ?? ""}"? It will no longer appear in the active project list.`
        )}
        confirmText={text("Lưu trữ", "Archive")}
        cancelText={text("Hủy bỏ", "Cancel")}
        isDestructive={true}
        isLoading={archiveMutation.isPending}
        onConfirm={() => {
          if (projectToArchive) {
            archiveMutation.mutate(projectToArchive.id);
          }
        }}
        onCancel={() => setProjectToArchive(null)}
      />

      <ConfirmDialog
        isOpen={Boolean(projectToDelete)}
        title={text("Xóa dự án", "Delete project")}
        message={text(
          `Bạn có chắc chắn muốn xóa vĩnh viễn dự án "${projectToDelete?.name ?? ""}"? Hành động này không thể hoàn tác.`,
          `Are you sure you want to permanently delete "${projectToDelete?.name ?? ""}"? This action cannot be undone.`
        )}
        confirmText={text("Xóa dự án", "Delete project")}
        cancelText={text("Hủy bỏ", "Cancel")}
        isDestructive={true}
        isLoading={deleteMutation.isPending}
        onConfirm={() => {
          if (projectToDelete) {
            deleteMutation.mutate(projectToDelete.id);
          }
        }}
        onCancel={() => setProjectToDelete(null)}
      />
    </div>
  );
};type ProjectModalProps = {
  isOpen: boolean;
  mode: "create" | "edit";
  project?: Project;
  onClose: () => void;
  onSubmit: (values: CreateProjectFormValues) => void;
  isSubmitting: boolean;
};

function ProjectModal({
  isOpen,
  mode,
  project,
  onClose,
  onSubmit,
  isSubmitting,
}: ProjectModalProps) {
  const { language, text } = useLanguage();
  const validationMessage = (message?: string) => {
    if (!message || language === "vi") return message;
    if (message === "Tên dự án không được để trống") return "Project name is required.";
    if (message === "Tên dự án tối đa 200 ký tự") return "Project name must be 200 characters or fewer.";
    if (message === "Mô tả tối đa 1000 ký tự") return "Description must be 1,000 characters or fewer.";
    if (message === "Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu") return "The end date must be on or after the start date.";
    return message;
  };
  const schema =
    mode === "create" ? createProjectSchema : updateProjectSchema;

  const defaultValues = React.useMemo<CreateProjectFormValues>(
    () =>
      mode === "create"
        ? {
            name: "",
            description: "",
            priority: "MEDIUM",
            startDate: "",
            endDate: "",
          }
        : {
            name: project?.name ?? "",
            description: project?.description ?? "",
            priority: project?.priority ?? "MEDIUM",
            startDate: project?.startDate ?? "",
            endDate: project?.endDate ?? "",
          },
    [mode, project]
  );

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CreateProjectFormValues>({
    resolver: zodResolver(schema as z.ZodType<CreateProjectFormValues>),
    defaultValues,
  });

  React.useEffect(() => {
    reset(defaultValues);
  }, [reset, defaultValues, mode, project?.id]);

  const handleClose = () => {
    if (!isSubmitting) {
      reset(defaultValues);
      onClose();
    }
  };

  const onFormSubmit = (values: CreateProjectFormValues) => {
    onSubmit(values);
  };

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      <div
        className="fixed inset-0 bg-black/50 transition-opacity"
        onClick={handleClose}
        aria-hidden="true"
      />
      <div className="flex min-h-full items-center justify-center p-4 text-center">
        <div
          role="dialog"
          aria-modal={true}
          aria-labelledby="modal-headline"
          className="w-full max-w-lg transform overflow-hidden rounded-lg bg-white p-6 text-left shadow-xl transition-all relative z-10"
        >
          <div className="flex items-center justify-between pb-4 border-b border-gray-100">
            <h3 id="modal-headline" className="text-lg font-semibold text-gray-900">
              {mode === "create" ? text("Tạo dự án mới", "Create project") : text("Sửa dự án", "Edit project")}
            </h3>
            <button
              type="button"
              onClick={handleClose}
              disabled={isSubmitting}
              aria-label={text("Đóng", "Close")}
              className="rounded-md text-gray-400 hover:text-gray-500 focus:outline-none focus:ring-2 focus:ring-blue-600"
            >
              <svg
                className="w-5 h-5"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth={2}
                  d="M6 18L18 6M6 6l12 12"
                />
              </svg>
            </button>
          </div>          <form
            onSubmit={handleSubmit(onFormSubmit)}
            noValidate
            className="mt-4 space-y-4"
          >
            <div>
              <label
                htmlFor="project-name"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Tên dự án", "Project name")} <span className="text-red-500">*</span>
              </label>
              <input
                id="project-name"
                type="text"
                placeholder={text("VD: Dự án phát triển TaskFlow", "e.g. TaskFlow development project")}
                {...register("name")}
                className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  errors.name ? "border-red-500" : "border-gray-300"
                }`}
                disabled={isSubmitting}
              />
              {errors.name && (
                <p className="mt-1 text-sm text-red-600">
                  {validationMessage(errors.name.message)}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="project-description"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Mô tả", "Description")}
              </label>
              <textarea
                id="project-description"
                rows={3}
                placeholder={text("Mô tả ngắn gọn về dự án...", "A short description of the project...")}
                {...register("description")}
                className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  errors.description ? "border-red-500" : "border-gray-300"
                }`}
                disabled={isSubmitting}
              />
              {errors.description && (
                <p className="mt-1 text-sm text-red-600">
                  {validationMessage(errors.description.message)}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="project-priority"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Độ ưu tiên", "Priority")}
              </label>
              <select
                id="project-priority"
                {...register("priority")}
                className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  errors.priority ? "border-red-500" : "border-gray-300"
                }`}
                disabled={isSubmitting}
              >
                <option value="LOW">{text("Thấp", "Low")}</option>
                <option value="MEDIUM">{text("Trung bình", "Medium")}</option>
                <option value="HIGH">{text("Cao", "High")}</option>
                <option value="URGENT">{text("Khẩn cấp", "Urgent")}</option>
              </select>
              {errors.priority && (
                <p className="mt-1 text-sm text-red-600">
                  {validationMessage(errors.priority.message)}
                </p>
              )}
            </div>            <div className="grid grid-cols-2 gap-4">
              <div>
                <label
                  htmlFor="project-startDate"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  {text("Ngày bắt đầu", "Start date")}
                </label>
                <input
                  id="project-startDate"
                  type="date"
                  {...register("startDate")}
                  className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                    errors.startDate ? "border-red-500" : "border-gray-300"
                  }`}
                  disabled={isSubmitting}
                />
              </div>
              <div>
                <label
                  htmlFor="project-endDate"
                  className="block text-sm font-medium text-gray-700 mb-1"
                >
                  {text("Ngày kết thúc", "End date")}
                </label>
                <input
                  id="project-endDate"
                  type="date"
                  {...register("endDate")}
                  className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                    errors.endDate ? "border-red-500" : "border-gray-300"
                  }`}
                  disabled={isSubmitting}
                />
                {errors.endDate && (
                  <p className="mt-1 text-sm text-red-600">
                    {validationMessage(errors.endDate.message)}
                  </p>
                )}
              </div>
            </div>

            <div className="mt-6 flex justify-end gap-3 pt-3 border-t border-gray-100">
              <button
                type="button"
                onClick={handleClose}
                disabled={isSubmitting}
                className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50 transition"
              >
                {text("Hủy bỏ", "Cancel")}
              </button>
              <button
                type="submit"
                disabled={isSubmitting}
                className="px-4 py-2 text-sm font-medium text-white bg-blue-700 rounded-md hover:bg-blue-800 disabled:opacity-50 transition flex items-center gap-2"
              >
                {isSubmitting && (
                  <svg
                    className="animate-spin h-4 w-4 text-white"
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
                {isSubmitting
                  ? text("Đang xử lý...", "Working...")
                  : mode === "create"
                  ? text("Tạo dự án", "Create project")
                  : text("Cập nhật", "Update")}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
}

export default ProjectsPage;
