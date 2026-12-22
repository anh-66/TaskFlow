import React from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../../api/organization";
import { normalizeError } from "../../api/client";
import type { Organization } from "../../types";
import { useLanguage } from "../../i18n/LanguageContext";

const createOrgSchema = z.object({
  name: z
    .string()
    .min(1, "Tên tổ chức không được để trống")
    .max(100, "Tên tổ chức tối đa 100 ký tự"),
  description: z.string().max(500, "Mô tả tối đa 500 ký tự").optional(),
});

type CreateOrgFormValues = z.infer<typeof createOrgSchema>;

interface CreateOrganizationModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess?: (createdOrg: Organization) => void;
}

export const CreateOrganizationModal: React.FC<CreateOrganizationModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
}) => {
  const { language, text } = useLanguage();
  const queryClient = useQueryClient();
  const [errorMessage, setErrorMessage] = React.useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CreateOrgFormValues>({
    resolver: zodResolver(createOrgSchema),
    defaultValues: {
      name: "",
      description: "",
    },
  });

  const createMutation = useMutation({
    mutationFn: (data: CreateOrgFormValues) =>
      organizationApi.create({
        name: data.name.trim(),
        description: data.description?.trim() || undefined,
      }),
    onSuccess: (newOrg) => {
      queryClient.invalidateQueries({ queryKey: ["organizations"] });
      reset();
      setErrorMessage(null);
      onClose();
      if (onSuccess) {
        onSuccess(newOrg);
      }
    },
    onError: (err: unknown) => {
      const norm = normalizeError(err);
      setErrorMessage(language === "vi" ? norm.message || "Tạo tổ chức thất bại" : "Could not create the organization.");
    },
  });

  if (!isOpen) return null;

  const handleClose = () => {
    if (!createMutation.isPending) {
      reset();
      setErrorMessage(null);
      onClose();
    }
  };

  const onSubmit = (values: CreateOrgFormValues) => {
    setErrorMessage(null);
    createMutation.mutate(values);
  };

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto">
      {/* Backdrop */}
      <div
        className="fixed inset-0 bg-black/50 transition-opacity"
        onClick={handleClose}
        aria-hidden="true"
      />

      <div className="flex min-h-full items-center justify-center p-4 text-center">
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="modal-headline"
          className="w-full max-w-md transform overflow-hidden rounded-lg bg-white p-6 text-left shadow-xl transition-all relative z-10"
        >
          {/* Header */}
          <div className="flex items-center justify-between pb-4 border-b border-gray-100">
            <h3
              id="modal-headline"
              className="text-lg font-semibold text-gray-900"
            >
              {text("Tạo tổ chức mới", "Create organization")}
            </h3>
            <button
              type="button"
              onClick={handleClose}
              disabled={createMutation.isPending}
              aria-label={text("Đóng", "Close")}
              className="rounded-md text-gray-400 hover:text-gray-500 focus:outline-none focus:ring-2 focus:ring-blue-600"
            >
              <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
          </div>

          {/* Error alert */}
          {errorMessage && (
            <div className="mt-4 p-3 bg-red-50 border border-red-200 text-red-600 rounded text-sm">
              {errorMessage}
            </div>
          )}

          {/* Form */}
          <form onSubmit={handleSubmit(onSubmit)} noValidate className="mt-4 space-y-4">
            <div>
              <label
                htmlFor="org-name"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Tên tổ chức", "Organization name")} <span className="text-red-500">*</span>
              </label>
              <input
                id="org-name"
                type="text"
                placeholder={text("VD: Công ty Công nghệ TaskFlow", "e.g. TaskFlow Technology")}
                {...register("name")}
                className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  errors.name ? "border-red-500" : "border-gray-300"
                }`}
                disabled={createMutation.isPending}
              />
              {errors.name && (
                <p className="mt-1 text-sm text-red-600">{errors.name.message}</p>
              )}
            </div>

            <div>
              <label
                htmlFor="org-description"
                className="block text-sm font-medium text-gray-700 mb-1"
              >
                {text("Mô tả", "Description")}
              </label>
              <textarea
                id="org-description"
                rows={3}
                placeholder={text("Mô tả ngắn gọn về tổ chức hoặc đội ngũ làm việc...", "A short description of the organization or team...")}
                {...register("description")}
                className={`w-full px-3 py-2 border rounded-md text-sm focus:outline-none focus:ring-2 focus:ring-blue-600 ${
                  errors.description ? "border-red-500" : "border-gray-300"
                }`}
                disabled={createMutation.isPending}
              />
              {errors.description && (
                <p className="mt-1 text-sm text-red-600">
                  {errors.description.message}
                </p>
              )}
            </div>

            {/* Actions */}
            <div className="mt-6 flex justify-end gap-3 pt-3 border-t border-gray-100">
              <button
                type="button"
                onClick={handleClose}
                disabled={createMutation.isPending}
                className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50 transition"
              >
                {text("Hủy bỏ", "Cancel")}
              </button>
              <button
                type="submit"
                disabled={createMutation.isPending}
                className="px-4 py-2 text-sm font-medium text-white bg-blue-700 rounded-md hover:bg-blue-800 disabled:opacity-50 transition flex items-center gap-2"
              >
                {createMutation.isPending && (
                  <svg className="animate-spin h-4 w-4 text-white" fill="none" viewBox="0 0 24 24">
                    <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
                    <path className="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z" />
                  </svg>
                )}
                {createMutation.isPending ? text("Đang tạo...", "Creating...") : text("Tạo tổ chức", "Create organization")}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
