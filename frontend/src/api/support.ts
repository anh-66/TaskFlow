import { apiClient } from "./client";
import type { PageResponse } from "../types";
import type { SupportReportStatus, SupportReportType } from "./admin";

export interface CreateSupportReport {
  type: SupportReportType;
  title: string;
  description: string;
  pageUrl?: string;
  organizationId?: string;
  projectId?: string;
}

export interface SupportReportSummary {
  id: string;
  status: SupportReportStatus;
  createdAt: string;
}

export interface SupportReportComment {
  id: string;
  authorUserId: string;
  authorType: "USER" | "ADMIN";
  content: string;
  internal: boolean;
  createdAt: string;
}

export interface SupportReportDetails extends SupportReportSummary {
  reporterUserId: string;
  type: SupportReportType;
  title: string;
  description: string;
  pageUrl: string | null;
  organizationId: string | null;
  projectId: string | null;
  assignedAdminId: string | null;
  resolutionNote: string | null;
  updatedAt: string;
  resolvedAt: string | null;
  comments: SupportReportComment[];
}

export const supportReportApi = {
  create: async (request: CreateSupportReport): Promise<SupportReportSummary> => {
    const response = await apiClient.post<SupportReportSummary>("/reports", request);
    return response.data;
  },
  listMine: async (params: { status?: SupportReportStatus; page: number; size: number }): Promise<PageResponse<SupportReportSummary>> => {
    const response = await apiClient.get<PageResponse<SupportReportSummary>>("/reports", { params });
    return response.data;
  },
  getMine: async (reportId: string): Promise<SupportReportDetails> => {
    const response = await apiClient.get<SupportReportDetails>(`/reports/${encodeURIComponent(reportId)}`);
    return response.data;
  },
  addComment: async (reportId: string, content: string): Promise<SupportReportComment> => {
    const response = await apiClient.post<SupportReportComment>(
      `/reports/${encodeURIComponent(reportId)}/comments`,
      { content }
    );
    return response.data;
  },
};
