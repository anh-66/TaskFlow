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
  role?: "OWNER" | "ADMIN" | "MEMBER";
  createdAt?: string;
}

export interface OrganizationPageResponse {
  items: Organization[];
  total: number;
  page: number;
  size: number;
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
