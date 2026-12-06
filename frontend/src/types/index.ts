export interface User {
  id: string;
  email?: string;
  displayName: string;
  platformRole?: "USER" | "SYSTEM_ADMIN";
  active?: boolean;
  createdAt?: string;
  avatarUrl?: string;
}

export interface Organization {
  id: string;
  name: string;
  slug?: string;
  description?: string;
  status?: string;
  myRole?: "OWNER" | "ORGANIZATION_OWNER" | "ADMIN" | "MEMBER" | string;
  role?: "OWNER" | "ORGANIZATION_OWNER" | "ADMIN" | "MEMBER" | string;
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

export interface LookupUser {
  id: string;
  displayName: string;
}

export interface LookupUsersResponse {
  users?: LookupUser[];
}

export interface OrganizationMember {
  userId: string;
  role: "OWNER" | "ADMIN" | "MEMBER" | string;
  status: string;
  joinedAt?: string;
}

export interface MemberPageResponse {
  content: OrganizationMember[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Invitation {
  id: string;
  email: string;
  role: "OWNER" | "ADMIN" | "MEMBER" | string;
  status: "PENDING" | "ACCEPTED" | "REJECTED" | "REVOKED" | "EXPIRED" | string;
  expiresAt: string;
  invitedBy?: string;
}

export interface ReceivedInvitation {
  id: string;
  organizationId: string;
  organizationName: string;
  email: string;
  role: string;
  expiresAt: string;
  createdAt: string;
  invitedBy?: string;
}

export interface InvitationPageResponse {
  content: Invitation[];
  pageable?: unknown;
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export interface InviteMemberDto {
  email: string;
  role: "OWNER" | "ADMIN" | "MEMBER" | string;
}

export interface InvitationResponse {
  invitationId: string;
  email: string;
  role: string;
  expiresAt: string;
  token: string;
}

export interface UpdateMemberRoleDto {
  role: "OWNER" | "ADMIN" | "MEMBER" | string;
}

export interface MemberResponse {
  id: string;
  organizationId: string;
  userId: string;
  role: string;
  status: string;
  joinedAt?: string;
}

export type ProjectRole = "PROJECT_MANAGER" | "MEMBER" | "VIEWER";

export interface Project {
  id: string;
  orgId?: string;
  organizationId?: string;
  name: string;
  description?: string;
  priority?: "LOW" | "MEDIUM" | "HIGH" | "URGENT";
  status?: "ACTIVE" | "ARCHIVED" | "CANCELLED";
  myProjectRole?: ProjectRole | "OWNER" | "ADMIN" | string;
  startDate?: string;
  endDate?: string;
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface ProjectMember {
  userId: string;
  role: ProjectRole | string;
  status: "ACTIVE" | "REMOVED" | string;
  joinedAt?: string;
}

export interface AddProjectMemberDto {
  userId: string;
  role: ProjectRole;
}

export interface UpdateProjectMemberRoleDto {
  role: ProjectRole;
}

export type ProjectStatus = "ACTIVE" | "ARCHIVED" | "CANCELLED";

export type ProjectStatusFilter = "ALL" | "ACTIVE" | "ARCHIVED";

export interface CreateProjectDto {
  name: string;
  description?: string;
  priority: "LOW" | "MEDIUM" | "HIGH" | "URGENT";
  startDate: string;
  endDate: string;
}

export interface UpdateProjectDto {
  name?: string;
  description?: string;
  priority?: "LOW" | "MEDIUM" | "HIGH" | "URGENT";
  startDate?: string;
  endDate?: string;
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

export type TaskStatus = "TODO" | "IN_PROGRESS" | "REVIEW" | "DONE";

export type TaskPriority = "LOW" | "MEDIUM" | "HIGH" | "URGENT";

export interface BoardTask {
  id: string;
  title: string;
  priority: TaskPriority;
  dueDate?: string | null;
  assigneeIds: string[];
  version: number;
}

export interface BoardColumn {
  code: TaskStatus | string;
  name: string;
  position: number;
  isDone: boolean;
  truncated: boolean;
  tasks: BoardTask[];
}

export interface BoardResponse {
  columns: BoardColumn[];
}

export interface MoveTaskDto {
  status: TaskStatus | string;
  beforeTaskId?: string | null;
  afterTaskId?: string | null;
  version: number;
}

export interface TaskResponse {
  id: string;
  projectId: string;
  title: string;
  description?: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  startDate?: string | null;
  dueDate?: string | null;
  position: number;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  completedAt?: string | null;
  version: number;
  assigneeIds: string[];
}

export interface MemberWorkload {
  userId: string;
  taskCount: number;
  activeTaskCount: number;
}

export interface ProjectDashboard {
  projectId: string;
  projectName: string;
  organizationId: string;
  projectStatus: string;
  startDate?: string | null;
  endDate?: string | null;
  totalTasks: number;
  completedTasks: number;
  completionPercent: number;
  overdueTasks: number;
  dueSoonTasks: number;
  unassignedTasks: number;
  tasksByStatus: Record<TaskStatus, number>;
  tasksByPriority: Record<TaskPriority, number>;
  memberWorkloads: MemberWorkload[];
  plannedCompletionPercent: number;
  scheduleStatus: "COMPLETED" | "ON_TRACK" | "BEHIND" | "LATE" | "NO_SCHEDULE" | string;
  burndown: { date: string; remainingTasks: number }[];
  throughput: { weekStart: string; completedTasks: number }[];
  averageCycleTimeDays: number;
  cycleTimeSampleCount: number;
}

export interface PersonalDashboard {
  userId: string;
  tasksByStatus: Record<TaskStatus, TaskResponse[]>;
  overdueTasks: TaskResponse[];
  dueSoonTasks: TaskResponse[];
  completedThisWeek: number;
  completedThisMonth: number;
}

export interface OrganizationProjectProgress {
  projectId: string;
  projectName: string;
  status: string;
  startDate?: string | null;
  endDate?: string | null;
  totalTasks: number;
  completedTasks: number;
  completionPercent: number;
  overdueTasks: number;
  dueSoonTasks: number;
  plannedCompletionPercent: number;
  scheduleStatus: string;
}

export interface OrganizationDashboard {
  organizationId: string;
  totalProjects: number;
  activeProjects: number;
  archivedProjects: number;
  cancelledProjects: number;
  memberCount: number;
  projects: OrganizationProjectProgress[];
  memberWorkloads: MemberWorkload[];
  mostOverdueProjects: OrganizationProjectProgress[];
}

export interface CreateTaskDto {
  projectId: string;
  title: string;
  description?: string;
  status?: TaskStatus;
  priority?: TaskPriority;
  startDate?: string;
  dueDate?: string;
  assigneeIds?: string[];
}

export interface UpdateTaskDto {
  title?: string;
  description?: string;
  priority?: TaskPriority;
  startDate?: string | null;
  dueDate?: string | null;
  version: number;
}

export interface UpdateTaskStatusDto {
  status: TaskStatus;
  version: number;
}

export interface UpdateTaskAssigneesDto {
  assigneeIds: string[];
}

export interface TaskStatusHistoryItem {
  id: string;
  projectId: string;
  taskId: string;
  taskTitle: string;
  changedBy: string;
  fromStatus: TaskStatus | null;
  toStatus: TaskStatus | null;
  changedAt: string;
}

export interface TaskComment {
  id: string;
  taskId: string;
  parentCommentId?: string | null;
  authorUserId: string;
  content: string;
  edited: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface TaskAttachment {
  id: string;
  taskId: string;
  uploadedBy: string;
  fileName: string;
  contentType: string;
  fileSize: number;
  createdAt: string;
}

export interface TaskActivity {
  id: string;
  taskId: string;
  actorUserId: string;
  actionType: string;
  targetId?: string | null;
  summary: string;
  createdAt: string;
}
