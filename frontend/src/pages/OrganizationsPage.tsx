import React, { useState } from "react";
import { useNavigate } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { organizationApi } from "../api/organization";
import { CreateOrganizationModal } from "../components/organization/CreateOrganizationModal";
import type { Organization } from "../types";
import { useLanguage } from "../i18n/LanguageContext";

export const OrganizationsPage: React.FC = () => {
  const { language, text } = useLanguage();
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const pageSize = 6;
  const [isModalOpen, setIsModalOpen] = useState(false);

  const {
    data: orgPageData,
    isLoading,
    isError,
    error,
  } = useQuery({
    queryKey: ["organizations", page, pageSize],
    queryFn: () => organizationApi.list(page, pageSize),
  });

  const organizations = orgPageData?.content || [];
  const totalPages = orgPageData?.totalPages || 0;
  const totalElements = orgPageData?.totalElements || 0;

  const handleSelectOrg = (orgId: string) => {
    localStorage.setItem("taskflow_selected_org_id", orgId);
    navigate(`/orgs/${orgId}`);
  };

  const renderRoleBadge = (role?: string) => {
    switch (role) {
      case "OWNER":
        return (
          <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold bg-blue-100 text-blue-900 border border-blue-200">
            {text("Chủ sở hữu", "Owner")}
          </span>
        );
      case "ADMIN":
        return (
          <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold bg-blue-100 text-blue-800 border border-blue-200">
            {text("Quản trị viên", "Administrator")}
          </span>
        );
      case "MEMBER":
      default:
        return (
          <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-gray-100 text-gray-800 border border-gray-200">
            {text("Thành viên", "Member")}
          </span>
        );
    }
  };

  return (
    <div className="max-w-6xl mx-auto space-y-6">
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-white p-6 rounded-lg shadow-sm border border-gray-200">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">{text("Tổ chức của tôi", "My organizations")}</h1>
          <p className="text-sm text-gray-500 mt-1">
            {text("Quản lý các tổ chức và không gian làm việc mà bạn tham gia", "Manage the organizations and workspaces you belong to")}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setIsModalOpen(true)}
          className="inline-flex items-center justify-center gap-2 px-4 py-2.5 bg-blue-700 text-white font-medium text-sm rounded-md hover:bg-blue-800 transition focus:outline-none focus:ring-2 focus:ring-blue-600 shadow-sm"
        >
          <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4v16m8-8H4" />
          </svg>
          {text("Tạo tổ chức mới", "Create organization")}
        </button>
      </div>

      {/* Loading state */}
      {isLoading && (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {[1, 2, 3].map((i) => (
            <div
              key={i}
              className="bg-white p-6 rounded-lg shadow-sm border border-gray-200 animate-pulse space-y-4"
            >
              <div className="h-6 bg-gray-200 rounded w-2/3" />
              <div className="h-4 bg-gray-200 rounded w-full" />
              <div className="h-4 bg-gray-200 rounded w-1/3" />
            </div>
          ))}
        </div>
      )}

      {/* Error state */}
      {isError && (
        <div className="bg-red-50 border border-red-200 text-red-700 p-6 rounded-lg">
          <h3 className="font-semibold text-lg mb-1">{text("Không thể tải danh sách tổ chức", "Could not load organizations")}</h3>
          <p className="text-sm">
            {language === "vi" && error instanceof Error
              ? error.message
              : text("Đã có lỗi xảy ra", "Something went wrong")}
          </p>
        </div>
      )}

      {/* Empty state */}
      {!isLoading && !isError && organizations.length === 0 && (
        <div className="bg-white rounded-lg border-2 border-dashed border-gray-300 p-12 text-center">
          <div className="mx-auto flex items-center justify-center h-16 w-16 rounded-full bg-blue-50 text-blue-700 mb-4">
            <svg className="w-8 h-8" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={1.5}
                d="M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4"
              />
            </svg>
          </div>
          <h3 className="text-lg font-bold text-gray-900 mb-2">
            {text("Bạn chưa tham gia tổ chức nào", "You have not joined any organizations yet")}
          </h3>
          <p className="text-sm text-gray-500 max-w-md mx-auto mb-6">
            {text("Tạo tổ chức đầu tiên để bắt đầu tạo dự án, phân công công việc và cộng tác cùng đồng nghiệp!", "Create your first organization to start building projects, assigning work, and collaborating with your teammates!")}
          </p>
          <button
            type="button"
            onClick={() => setIsModalOpen(true)}
            className="inline-flex items-center gap-2 px-5 py-2.5 bg-blue-700 text-white text-sm font-medium rounded-md hover:bg-blue-800 transition"
          >
            <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4v16m8-8H4" />
            </svg>
            {text("Tạo tổ chức đầu tiên", "Create your first organization")}
          </button>
        </div>
      )}

      {/* List / Grid of Organizations */}
      {!isLoading && !isError && organizations.length > 0 && (
        <>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {organizations.map((org: Organization) => (
              <div
                key={org.id}
                onClick={() => handleSelectOrg(org.id)}
                className="bg-white rounded-lg border border-gray-200 p-6 shadow-sm hover:shadow-md hover:border-blue-400 cursor-pointer transition flex flex-col justify-between group"
              >
                <div>
                  <div className="flex items-start justify-between gap-3 mb-3">
                    <h3 className="text-lg font-bold text-gray-900 group-hover:text-blue-700 transition truncate">
                      {org.name}
                    </h3>
                    {renderRoleBadge(org.myRole || org.role)}
                  </div>
                  <p className="text-sm text-gray-600 line-clamp-3 mb-4">
                    {(() => {
                      const memberCount = org.description?.match(/^(\d+)\s+thành viên$/i);
                      if (memberCount) {
                        const count = Number(memberCount[1]);
                        return `${count} ${count === 1 ? text("thành viên", "member") : text("thành viên", "members")}`;
                      }
                      return org.description || text("Không có mô tả.", "No description.");
                    })()}
                  </p>
                </div>

                <div className="pt-4 border-t border-gray-100 flex items-center justify-between text-xs text-gray-500">
                  <span className="truncate max-w-[150px]">
                    {org.slug ? `@${org.slug}` : text("Đang hoạt động", "Active")}
                  </span>
                  <span className="font-medium text-blue-700 group-hover:underline flex items-center gap-1">
                    {text("Vào làm việc", "Open workspace")} &rarr;
                  </span>
                </div>
              </div>
            ))}
          </div>

          {/* Pagination */}
          {totalPages > 1 && (
            <div className="flex items-center justify-between bg-white px-4 py-3 rounded-lg border border-gray-200">
              <div className="text-sm text-gray-600">
                {text("Hiển thị trang", "Showing page")} <span className="font-semibold">{page + 1}</span> /{" "}
                <span className="font-semibold">{totalPages}</span> ({text("Tổng số", "Total")}{" "}{totalElements} {text("tổ chức", "organizations")})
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
                  onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                  disabled={page >= totalPages - 1}
                  className="px-3 py-1.5 border border-gray-300 rounded text-sm text-gray-700 hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  {text("Trang sau", "Next")}
                </button>
              </div>
            </div>
          )}
        </>
      )}

      {/* Modal tạo tổ chức */}
      <CreateOrganizationModal
        isOpen={isModalOpen}
        onClose={() => setIsModalOpen(false)}
        onSuccess={(newOrg) => {
          handleSelectOrg(newOrg.id);
        }}
      />
    </div>
  );
};

export default OrganizationsPage;
