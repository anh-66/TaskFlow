import { apiClient } from "./client";
import type { PageResponse } from "../types";

export type AdminUserStatus = "ACTIVE" | "LOCKED" | "INACTIVE";
export type PlatformRole = "USER" | "SYSTEM_ADMIN";
export type AdminUserSort = "createdAt" | "lastLoginAt" | "email";

export interface AdminUser {
  id: string;
  email: string;
  displayName: string;
  status: AdminUserStatus;
  platformRole: PlatformRole;
  createdAt: string;
  lastLoginAt: string | null;
}

export interface AdminUserDetails extends AdminUser {
  lockedAt: string | null;
  lockedReason: string | null;
  activeRefreshTokenCount: number;
}

export interface AdminUserFilters {
  q?: string;
  status?: AdminUserStatus;
  platformRole?: PlatformRole;
  createdFrom?: string;
  createdTo?: string;
  page: number;
  size: number;
  sort: AdminUserSort;
}

export interface AdminUserAction {
  id: string;
  status: AdminUserStatus;
}

export interface AdminUserStats {
  total: number;
  active: number;
  locked: number;
  admins: number;
  newToday: number;
  new7d: number;
  new30d: number;
  activeLast7d: number;
  signupsPerDay: Array<{ date: string; count: number }>;
}

export interface AdminAuditLog {
  id: string;
  adminUserId: string;
  action: string;
  targetType: string;
  targetId: string | null;
  details: string | null;
  createdAt: string;
}

export interface AdminAuditFilters {
  adminUserId?: string;
  action?: string;
  targetType?: string;
  createdFrom?: string;
  createdTo?: string;
  page: number;
  size: number;
}

export interface AdminReportStats {
  total: number;
  byStatus: Record<"OPEN" | "IN_PROGRESS" | "RESOLVED" | "REJECTED", number>;
  byType: Record<string, number>;
  openOlderThan7Days: number;
  avgResolutionHours: number;
  newLast7Days: number;
}

export type SupportReportStatus = "OPEN" | "IN_PROGRESS" | "RESOLVED" | "REJECTED";
export type SupportReportType = "BUG" | "FEEDBACK" | "ABUSE" | "OTHER";

export interface AdminReportSummary {
  id: string;
  reporterUserId: string;
  type: SupportReportType;
  title: string;
  status: SupportReportStatus;
  assignedAdminId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AdminReportComment {
  id: string;
  authorUserId: string;
  authorType: "USER" | "ADMIN";
  content: string;
  internal: boolean;
  createdAt: string;
}

export interface AdminReportEvent {
  id: string;
  actorUserId: string;
  eventType: string;
  oldValue: string | null;
  newValue: string | null;
  createdAt: string;
}

export interface AdminReportDetails extends AdminReportSummary {
  description: string;
  pageUrl: string | null;
  organizationId: string | null;
  projectId: string | null;
  resolutionNote: string | null;
  resolvedAt: string | null;
  comments: AdminReportComment[];
  events: AdminReportEvent[];
}

export interface AdminReportFilters {
  status?: SupportReportStatus;
  type?: SupportReportType;
  createdFrom?: string;
  createdTo?: string;
  q?: string;
  assignedAdminId?: string;
  page: number;
  size: number;
  sort: "createdAt" | "updatedAt";
}

export interface AdminReportPatch {
  status?: SupportReportStatus;
  assignedAdminId?: string | null;
  resolutionNote?: string | null;
}

export interface AdminCommentRequest {
  content: string;
  internal: boolean;
}

export const adminUserApi = {
  listUsers: async (filters: AdminUserFilters): Promise<PageResponse<AdminUser>> => {
    const response = await apiClient.get<PageResponse<AdminUser>>("/admin/users", {
      params: filters,
    });
    return response.data;
  },
  getUser: async (userId: string): Promise<AdminUserDetails> => {
    const response = await apiClient.get<AdminUserDetails>(
      `/admin/users/${encodeURIComponent(userId)}`
    );
    return response.data;
  },
  lockUser: async (userId: string, reason: string): Promise<AdminUserAction> => {
    const response = await apiClient.post<AdminUserAction>(
      `/admin/users/${encodeURIComponent(userId)}/lock`,
      { reason }
    );
    return response.data;
  },
  unlockUser: async (userId: string): Promise<AdminUserAction> => {
    const response = await apiClient.post<AdminUserAction>(
      `/admin/users/${encodeURIComponent(userId)}/unlock`
    );
    return response.data;
  },
  getUserStats: async (days: number): Promise<AdminUserStats> => {
    const response = await apiClient.get<AdminUserStats>("/admin/stats/users", {
      params: { days },
    });
    return response.data;
  },
  listAuditLogs: async (filters: AdminAuditFilters): Promise<PageResponse<AdminAuditLog>> => {
    const response = await apiClient.get<PageResponse<AdminAuditLog>>("/admin/audit-logs", {
      params: filters,
    });
    return response.data;
  },
};

export const adminReportApi = {
  getStats: async (): Promise<AdminReportStats> => {
    const response = await apiClient.get<AdminReportStats>("/admin/stats/reports");
    return response.data;
  },
  listReports: async (filters: AdminReportFilters): Promise<PageResponse<AdminReportSummary>> => {
    const response = await apiClient.get<PageResponse<AdminReportSummary>>("/admin/reports", {
      params: filters,
    });
    return response.data;
  },
  getReport: async (reportId: string): Promise<AdminReportDetails> => {
    const response = await apiClient.get<AdminReportDetails>(
      `/admin/reports/${encodeURIComponent(reportId)}`
    );
    return response.data;
  },
  updateReport: async (reportId: string, patch: AdminReportPatch): Promise<AdminReportSummary> => {
    const response = await apiClient.patch<AdminReportSummary>(
      `/admin/reports/${encodeURIComponent(reportId)}`,
      patch
    );
    return response.data;
  },
  addComment: async (reportId: string, comment: AdminCommentRequest): Promise<AdminReportComment> => {
    const response = await apiClient.post<AdminReportComment>(
      `/admin/reports/${encodeURIComponent(reportId)}/comments`,
      comment
    );
    return response.data;
  },
};
