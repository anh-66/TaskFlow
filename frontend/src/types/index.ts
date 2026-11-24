export interface User {
  id: string;
  email?: string;
  displayName: string;
  active?: boolean;
  createdAt?: string;
}

export interface Organization {
  id: string;
  name: string;
  slug?: string;
  description?: string;
  status?: string;
  myRole?: "OWNER" | "ADMIN" | "MEMBER" | string;
  role?: "OWNER" | "ADMIN" | "MEMBER" | string;
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface OrganizationPageResponse {
  content: Organization[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CreateOrganizationDto {
  name: string;
  description?: string;
}

export interface Project {
  id: string;
  orgId: string;
  name: string;
  description?: string;
  priority?: "LOW" | "MEDIUM" | "HIGH" | "URGENT";
  status?: "ACTIVE" | "ARCHIVED" | "CANCELLED";
  myProjectRole?: "OWNER" | "ADMIN" | "MEMBER";
  startDate?: string;
  endDate?: string;
  createdAt?: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string>;
}
