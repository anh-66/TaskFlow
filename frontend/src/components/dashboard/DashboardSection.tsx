import React, { useEffect, useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { dashboardApi } from '../../api/dashboard';
import { normalizeError } from '../../api/client';
import { organizationApi } from '../../api/organization';
import { projectApi } from '../../api/project';
import { useUserNames } from '../../hooks/useUserNames';
import { useAuthStore } from '../../store/auth';
import { useLanguage } from '../../i18n/LanguageContext';
import type {
  Organization,
  OrganizationDashboard,
  PersonalDashboard,
  Project,
  ProjectDashboard,
  TaskPriority,
  TaskResponse,
  TaskStatus,
} from '../../types';

export type DashboardMode = 'project' | 'mine' | 'organization';
type DashboardResources = { organizations: Organization[]; projects: Project[] };

interface DashboardSectionProps {
  mode: DashboardMode;
  onModeChange: (mode: DashboardMode) => void;
  onContextChange?: (context: {
    organizationId: string;
    projectId: string;
    selectedProject?: Project;
    isOwner: boolean;
  }) => void;
}

const getStatusLabels = (text: (vietnamese: string, english: string) => string): Record<TaskStatus, string> => ({
  TODO: text('Cần làm', 'To do'),
  IN_PROGRESS: text('Đang làm', 'In progress'),
  REVIEW: text('Đang duyệt', 'In review'),
  DONE: text('Hoàn thành', 'Done'),
});
const getPriorityLabels = (text: (vietnamese: string, english: string) => string): Record<TaskPriority, string> => ({
  LOW: text('Thấp', 'Low'),
  MEDIUM: text('Trung bình', 'Medium'),
  HIGH: text('Cao', 'High'),
  URGENT: text('Khẩn cấp', 'Urgent'),
});
const STATUS_COLORS: Record<TaskStatus, string> = {
  TODO: 'bg-slate-500',
  IN_PROGRESS: 'bg-sky-500',
  REVIEW: 'bg-amber-500',
  DONE: 'bg-emerald-500',
};
const PRIORITY_COLORS: Record<TaskPriority, string> = {
  LOW: 'bg-slate-400',
  MEDIUM: 'bg-sky-500',
  HIGH: 'bg-orange-500',
  URGENT: 'bg-rose-600',
};
const STATUSES: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'REVIEW', 'DONE'];

const loadDashboardResources = async (): Promise<DashboardResources> => {
  const orgPage = await organizationApi.list(0, 100);
  const organizations = [...orgPage.content];
  for (let page = 1; page < orgPage.totalPages; page += 1) {
    organizations.push(...(await organizationApi.list(page, 100)).content);
  }
  const projectPages = await Promise.all(
    organizations.map(async (organization) => {
      const first = await projectApi.listByOrg(organization.id, 0, 100);
      const projects = [...first.content];
      for (let page = 1; page < first.totalPages; page += 1) {
        projects.push(...(await projectApi.listByOrg(organization.id, page, 100)).content);
      }
      return projects;
    })
  );
  return { organizations, projects: projectPages.flat() };
};

const formatDate = (value: string | null | undefined, language: 'vi' | 'en'): string => {
  if (!value) return language === 'vi' ? 'Chưa thiết lập' : 'Not set';
  const date = new Date(value.slice(0, 10) + 'T00:00:00');
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleDateString(language === 'vi' ? 'vi-VN' : 'en-US');
};

const StatCard: React.FC<{
  label: string;
  value: string | number;
  detail?: string;
  accent?: string;
}> = ({ label, value, detail, accent = 'text-gray-900' }) => (
  <div className="rounded-xl border border-gray-200 bg-white p-3.5 shadow-sm flex flex-col justify-between">
    <p className="text-[11px] font-semibold uppercase tracking-wide text-gray-500 leading-tight">
      {label}
    </p>
    <p className={`mt-2 text-2xl font-bold leading-none ${accent}`}>{value}</p>
    <p className="mt-1.5 text-[11px] text-gray-500 min-h-[16px]">{detail ?? ''}</p>
  </div>
);

const BarList: React.FC<{
  values: Record<string, number>;
  labels: Record<string, string>;
  colors: Record<string, string>;
}> = ({ values, labels, colors }) => {
  const total = Object.values(values).reduce((sum, value) => sum + value, 0);
  return (
    <div className="space-y-2.5">
      {Object.entries(values).map(([key, value]) => (
        <div key={key}>
          <div className="mb-1 flex justify-between text-xs">
            <span className="text-gray-700">{labels[key] ?? key}</span>
            <span className="font-semibold text-gray-900">{value}</span>
          </div>
          <div className="h-2 overflow-hidden rounded-full bg-gray-100">
            <div
              className={`h-full rounded-full ${colors[key] ?? 'bg-teal-500'}`}
              style={{ width: `${total ? (value / total) * 100 : 0}%` }}
            />
          </div>
        </div>
      ))}
    </div>
  );
};

const SectionTitle: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <h3 className="mb-3 text-sm font-semibold text-gray-900">{children}</h3>
);

const TaskRows: React.FC<{
  tasks: TaskResponse[];
  projectsById: Map<string, Project>;
  statusLabels: Record<TaskStatus, string>;
  language: 'vi' | 'en';
  empty: string;
}> = ({ tasks, projectsById, statusLabels, language, empty }) => (
  <div className="space-y-2">
    {tasks.length === 0 ? (
      <p className="rounded-lg bg-gray-50 px-4 py-4 text-xs text-gray-500">{empty}</p>
    ) : (
      tasks.slice(0, 6).map((task) => {
        const project = projectsById.get(task.projectId);
        const link =
          project?.organizationId || project?.orgId
            ? `/orgs/${project.organizationId || project.orgId}/projects/${task.projectId}?taskId=${task.id}`
            : `/projects/${task.projectId}?taskId=${task.id}`;
        return (
          <Link
            key={task.id}
            to={link}
            className="flex items-start justify-between gap-4 rounded-lg border border-gray-100 px-3 py-2 hover:border-teal-200 hover:bg-teal-50"
          >
            <span className="min-w-0">
              <span className="block truncate text-sm font-medium text-gray-900">{task.title}</span>
              <span className="mt-0.5 block truncate text-xs text-gray-500">
                {project?.name ?? (language === 'vi' ? 'Dự án' : 'Project')} · {statusLabels[task.status]}
              </span>
            </span>
            <span className="shrink-0 text-xs font-medium text-rose-700">
              {formatDate(task.dueDate, language)}
            </span>
          </Link>
        );
      })
    )}
  </div>
);

const DashboardSection: React.FC<DashboardSectionProps> = ({
  mode,
  onModeChange,
  onContextChange,
}) => {
  const { language, text } = useLanguage();
  const userId = useAuthStore((state) => state.user?.id);
  const [organizationId, setOrganizationId] = useState('');
  const [projectId, setProjectId] = useState('');

  const resourcesQuery = useQuery({
    queryKey: ['dashboardResources', userId],
    queryFn: loadDashboardResources,
    enabled: Boolean(userId),
    staleTime: 60_000,
  });

  const resources = resourcesQuery.data;
  const organizations = resources?.organizations ?? [];
  const projects = resources?.projects ?? [];
  const currentOrganizationId = organizations.some((org) => org.id === organizationId)
    ? organizationId
    : (organizations[0]?.id ?? '');
  const currentOrganization = organizations.find((org) => org.id === currentOrganizationId);
  const organizationProjects = projects.filter(
    (project) => (project.organizationId || project.orgId) === currentOrganizationId
  );
  const currentProjectId = organizationProjects.some((project) => project.id === projectId)
    ? projectId
    : (organizationProjects[0]?.id ?? '');
  const currentProject = organizationProjects.find((p) => p.id === currentProjectId);
  const isOwner = [currentOrganization?.myRole, currentOrganization?.role].some(
    (role) => role === 'OWNER' || role === 'ORGANIZATION_OWNER'
  );

  useEffect(() => {
    onContextChange?.({
      organizationId: currentOrganizationId,
      projectId: currentProjectId,
      selectedProject: currentProject,
      isOwner,
    });
  }, [currentOrganizationId, currentProjectId, currentProject, isOwner, onContextChange]);

  const projectQuery = useQuery<ProjectDashboard>({
    queryKey: ['projectDashboard', currentProjectId],
    queryFn: () => dashboardApi.getProject(currentProjectId),
    enabled: mode === 'project' && Boolean(currentProjectId),
    staleTime: 30_000,
  });
  const personalQuery = useQuery<PersonalDashboard>({
    queryKey: ['personalDashboard', userId],
    queryFn: dashboardApi.getMine,
    enabled: mode === 'mine' && Boolean(userId),
    staleTime: 30_000,
  });
  const organizationQuery = useQuery<OrganizationDashboard>({
    queryKey: ['organizationDashboard', currentOrganizationId],
    queryFn: () => dashboardApi.getOrganization(currentOrganizationId),
    enabled: mode === 'organization' && isOwner && Boolean(currentOrganizationId),
    staleTime: 30_000,
  });

  const projectMemberIds = projectQuery.data?.memberWorkloads.map((member) => member.userId) ?? [];
  const organizationMemberIds =
    organizationQuery.data?.memberWorkloads.map((member) => member.userId) ?? [];
  const names = useUserNames(mode === 'organization' ? organizationMemberIds : projectMemberIds);
  const projectById = useMemo(
    () => new Map(projects.map((project) => [project.id, project])),
    [projects]
  );

  return (
    <section className="space-y-4">
      {/* Header row matching reference design */}
      <div className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-gray-900">{text('Tổng quan công việc', 'Work overview')}</h1>
            <p className="mt-0.5 text-xs text-gray-500">
              {text('Theo dõi tiến độ, hạn chót và tải công việc ngay tại trang chủ', 'Track progress, deadlines, and workload from your dashboard')}
            </p>
          </div>

          {mode !== 'mine' && (
            <div className="flex flex-wrap items-center gap-2.5">
              <select
                aria-label={text('Chọn tổ chức', 'Select organization')}
                value={currentOrganizationId}
                onChange={(event) => {
                  const nextId = event.target.value;
                  const nextOrg = organizations.find((org) => org.id === nextId);
                  const nextIsOwner =
                    nextOrg?.myRole === 'OWNER' ||
                    nextOrg?.myRole === 'ORGANIZATION_OWNER' ||
                    nextOrg?.role === 'OWNER' ||
                    nextOrg?.role === 'ORGANIZATION_OWNER';
                  setOrganizationId(nextId);
                  setProjectId('');
                  if (mode === 'organization' && !nextIsOwner) onModeChange('project');
                }}
                className="rounded-lg border border-gray-200 bg-white px-3 py-1.5 text-sm font-medium text-gray-800 shadow-sm focus:border-teal-600 focus:outline-none focus:ring-1 focus:ring-teal-600"
              >
                {organizations.map((org) => (
                  <option key={org.id} value={org.id}>
                    {org.name}
                  </option>
                ))}
              </select>

              {mode === 'project' && (
                <select
                  aria-label={text('Chọn dự án', 'Select project')}
                  value={currentProjectId}
                  onChange={(event) => setProjectId(event.target.value)}
                  className="rounded-lg border border-gray-200 bg-white px-3 py-1.5 text-sm font-medium text-gray-800 shadow-sm focus:border-teal-600 focus:outline-none focus:ring-1 focus:ring-teal-600"
                >
                  {organizationProjects.map((project) => (
                    <option key={project.id} value={project.id}>
                      {project.name}
                    </option>
                  ))}
                </select>
              )}
            </div>
          )}
        </div>

        {/* Scope pill tabs placed below title & subtitle */}
        <div
          className="flex flex-wrap items-center gap-2"
          role="tablist"
          aria-label={text('Phạm vi thống kê', 'Dashboard scope')}
        >
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'project'}
            onClick={() => onModeChange('project')}
            className={`rounded-lg px-3.5 py-1.5 text-sm font-medium transition ${
              mode === 'project'
                ? 'bg-teal-700 text-white shadow-sm'
                : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
            }`}
          >
            {text('Dự án', 'Project')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'mine'}
            onClick={() => onModeChange('mine')}
            className={`rounded-lg px-3.5 py-1.5 text-sm font-medium transition ${
              mode === 'mine'
                ? 'bg-teal-700 text-white shadow-sm'
                : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
            }`}
          >
            {text('Việc của tôi', 'My tasks')}
          </button>
          {isOwner && (
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'organization'}
              onClick={() => onModeChange('organization')}
              className={`rounded-lg px-3.5 py-1.5 text-sm font-medium transition ${
                mode === 'organization'
                  ? 'bg-teal-700 text-white shadow-sm'
                  : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
              }`}
            >
              {text('Tổ chức', 'Organization')}
            </button>
          )}
        </div>
      </div>

      {resourcesQuery.isLoading ? (
        <DashboardLoading />
      ) : resourcesQuery.isError ? (
        <ErrorMessage error={resourcesQuery.error} />
      ) : null}

      {!resourcesQuery.isLoading && !resourcesQuery.isError && mode === 'project' && (
        <ProjectView query={projectQuery} names={names.getName} />
      )}
      {!resourcesQuery.isLoading && !resourcesQuery.isError && mode === 'mine' && (
        <PersonalView query={personalQuery} projectsById={projectById} />
      )}
      {!resourcesQuery.isLoading &&
        !resourcesQuery.isError &&
        mode === 'organization' &&
        (isOwner ? (
          <OrganizationView query={organizationQuery} getName={names.getName} />
        ) : (
          <p className="rounded-xl border border-gray-200 bg-white p-4 text-sm text-gray-500">
            {text('Chỉ Owner mới xem được thống kê cấp tổ chức.', 'Only organization owners can view organization statistics.')}
          </p>
        ))}
    </section>
  );
};

const DashboardLoading: React.FC = () => {
  const { text } = useLanguage();
  return (
    <div className="grid grid-cols-2 gap-3 md:grid-cols-6" aria-label={text('Đang tải thống kê', 'Loading statistics')}>
      {Array.from({ length: 6 }, (_, index) => (
        <div key={index} className="h-24 animate-pulse rounded-xl bg-gray-200" />
      ))}
    </div>
  );
};

const ErrorMessage: React.FC<{ error: unknown }> = ({ error }) => {
  const { language, text } = useLanguage();
  return (
    <p
      role="alert"
      className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
    >
      {language === 'vi'
        ? normalizeError(error).message || text('Không thể tải thống kê.', 'Could not load statistics.')
        : text('Không thể tải thống kê.', 'Could not load statistics.')}
    </p>
  );
};

const ProjectView: React.FC<{
  query: ReturnType<typeof useQuery<ProjectDashboard>>;
  names: (id?: string | null) => string;
}> = ({ query, names }) => {
  const { language, text } = useLanguage();
  const statusLabels = getStatusLabels(text);
  if (query.isLoading) return <DashboardLoading />;
  if (query.isError) return <ErrorMessage error={query.error} />;
  const data = query.data;
  if (!data) {
    return (
      <div className="rounded-xl border border-gray-200 bg-white p-6 text-sm text-gray-500">
        {text('Chọn một dự án để xem thống kê.', 'Select a project to view its statistics.')}
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {/* 6 KPI Cards */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
        <StatCard
          label={text('Tổng số task', 'Total tasks')}
          value={data.totalTasks}
          detail={`${data.completedTasks} ${text('đã hoàn thành', 'completed')}`}
        />
        <StatCard
          label={text('Hoàn thành', 'Completed')}
          value={`${data.completionPercent}%`}
          detail={`${data.completedTasks} / ${data.totalTasks} task`}
          accent="text-teal-700"
        />
        <StatCard
          label={text('Quá hạn', 'Overdue')}
          value={data.overdueTasks}
          accent={data.overdueTasks ? 'text-rose-700' : 'text-gray-900'}
        />
        <StatCard
          label={text('Đến hạn 7 ngày', 'Due in 7 days')}
          value={data.dueSoonTasks}
          accent="text-amber-600"
        />
        <StatCard label={text('Chưa giao', 'Unassigned')} value={data.unassignedTasks} />
        <StatCard
          label={text('Cycle time trung bình', 'Average cycle time')}
          value={data.cycleTimeSampleCount ? `${data.averageCycleTimeDays} ${text('ngày', 'days')}` : '--'}
          detail={`${data.cycleTimeSampleCount} ${text('task đã đo', 'tasks measured')}`}
        />
      </div>

      {/* Middle 2 Cards: Tiến độ so với thời gian & Tải công việc theo thành viên */}
      <div className="grid gap-4 md:grid-cols-2">
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Tiến độ so với thời gian', 'Progress over time')}</SectionTitle>
          <div className="space-y-0.5 text-xs text-gray-600">
            <p>{text('Bắt đầu:', 'Start:')} {formatDate(data.startDate, language)}</p>
            <p>{text('Kết thúc:', 'End:')} {formatDate(data.endDate, language)}</p>
          </div>
          <div className="mt-4 space-y-3">
            <div>
              <div className="mb-1 flex justify-between text-xs text-gray-700">
                <span>{text('Đã hoàn thành', 'Completed')} {data.completionPercent}%</span>
                <span className="font-medium text-gray-600">{data.completionPercent}%</span>
              </div>
              <div className="h-2 overflow-hidden rounded-full bg-gray-100">
                <div
                  className="h-full rounded-full bg-teal-600"
                  style={{ width: `${Math.min(data.completionPercent, 100)}%` }}
                />
              </div>
            </div>

            <div>
              <div className="mb-1 flex justify-between text-xs text-gray-700">
                <span>{text('Kỳ vọng:', 'Planned:')} {data.plannedCompletionPercent}%</span>
                <span className="font-medium text-gray-600">{data.plannedCompletionPercent}%</span>
              </div>
              <div className="h-2 overflow-hidden rounded-full bg-gray-100">
                <div
                  className="h-full rounded-full bg-teal-500"
                  style={{ width: `${Math.min(data.plannedCompletionPercent, 100)}%` }}
                />
              </div>
            </div>
          </div>
        </div>

        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm flex flex-col justify-between">
          <div>
            <SectionTitle>{text('Tải công việc theo thành viên', 'Workload by member')}</SectionTitle>
            {data.memberWorkloads.length === 0 ? (
              <p className="text-xs text-gray-500">{text('Chưa có thành viên trong dự án.', 'No members in this project yet.')}</p>
            ) : (
              <div className="space-y-2.5">
                {data.memberWorkloads.slice(0, 4).map((member) => (
                  <div key={member.userId}>
                    <p className="text-sm font-medium text-gray-900 truncate">
                      {names(member.userId)}
                    </p>
                    <p className="text-xs text-gray-500">
                      {member.taskCount} task · {member.activeTaskCount} {text('đang mở', 'active')}
                    </p>
                  </div>
                ))}
              </div>
            )}
          </div>
          {data.memberWorkloads.length > 0 && (
            <div className="mt-3 flex items-center -space-x-1.5 pt-2">
              {data.memberWorkloads.slice(0, 6).map((member) => {
                const displayName = names(member.userId);
                return (
                  <span
                    key={member.userId}
                    title={displayName}
                    className="inline-flex h-6 w-6 items-center justify-center rounded-full border-2 border-white bg-teal-700 text-[10px] font-semibold text-white"
                  >
                    {displayName.charAt(0).toUpperCase()}
                  </span>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* Bottom 2 Compact Chart Cards: Burndown & Throughput */}
      <div className="grid gap-4 md:grid-cols-2">
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Burndown • task còn lại theo tuần', 'Burndown • tasks remaining by week')}</SectionTitle>
          <BurndownCompact points={data.burndown} language={language} text={text} />
        </div>
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Throughput • task hoàn thành mỗi tuần', 'Throughput • tasks completed per week')}</SectionTitle>
          <ThroughputCompact points={data.throughput} language={language} text={text} />
        </div>
      </div>

      {/* Status & Priority breakdown */}
      <div className="grid gap-4 md:grid-cols-2">
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Task theo trạng thái', 'Tasks by status')}</SectionTitle>
          <BarList values={data.tasksByStatus} labels={statusLabels} colors={STATUS_COLORS} />
        </div>
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Task theo mức ưu tiên', 'Tasks by priority')}</SectionTitle>
          <BarList
            values={data.tasksByPriority}
            labels={getPriorityLabels(text)}
            colors={PRIORITY_COLORS}
          />
        </div>
      </div>
    </div>
  );
};

const BurndownCompact: React.FC<{
  points: ProjectDashboard['burndown'];
  language: 'vi' | 'en';
  text: (vietnamese: string, english: string) => string;
}> = ({ points, language, text }) => {
  if (points.length === 0) return <p className="text-xs text-gray-500">{text('Chưa có dữ liệu lịch sử.', 'No historical data yet.')}</p>;
  const first = points[0];
  const last = points[points.length - 1];
  const max = Math.max(1, ...points.map((p) => p.remainingTasks));
  const coords = points
    .map((p, idx) => {
      const x = points.length === 1 ? 0 : (idx / (points.length - 1)) * 120;
      const y = 26 - (p.remainingTasks / max) * 22;
      return `${x},${y}`;
    })
    .join(' ');

  return (
    <div className="space-y-2">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <svg viewBox="0 0 120 30" className="h-7 w-24 overflow-visible">
            <polyline
              fill="none"
              stroke="currentColor"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              points={coords}
              className="text-teal-600"
            />
          </svg>
          <span className="text-xs text-gray-500">{text('12 tuần gần nhất', 'Last 12 weeks')}</span>
        </div>
        <span className="text-lg font-bold text-gray-900">
          {first.remainingTasks}→{last.remainingTasks}
        </span>
      </div>
      <p className="text-xs text-gray-500">
        {formatDate(first.date, language)} → {formatDate(last.date, language)}
      </p>
    </div>
  );
};

const ThroughputCompact: React.FC<{
  points: ProjectDashboard['throughput'];
  language: 'vi' | 'en';
  text: (vietnamese: string, english: string) => string;
}> = ({ points, language, text }) => {
  if (points.length === 0) return <p className="text-xs text-gray-500">{text('Chưa có dữ liệu lịch sử.', 'No historical data yet.')}</p>;
  const first = points[0];
  const last = points[points.length - 1];
  const max = Math.max(1, ...points.map((p) => p.completedTasks));

  return (
    <div className="space-y-2">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-end gap-1 h-7">
          {points.map((p) => (
            <div
              key={p.weekStart}
              title={`${formatDate(p.weekStart, language)}: ${p.completedTasks} ${text('task', 'tasks')}`}
              className="w-1.5 rounded-t bg-indigo-500"
              style={{
                height: `${Math.max(p.completedTasks ? 20 : 8, (p.completedTasks / max) * 100)}%`,
              }}
            />
          ))}
        </div>
        <span className="text-lg font-bold text-gray-900">
          {first.completedTasks}→{last.completedTasks}
        </span>
      </div>
      <p className="text-xs text-gray-500">
        {formatDate(first.weekStart, language)} → {formatDate(last.weekStart, language)}
      </p>
    </div>
  );
};

const PersonalView: React.FC<{
  query: ReturnType<typeof useQuery<PersonalDashboard>>;
  projectsById: Map<string, Project>;
}> = ({ query, projectsById }) => {
  const { language, text } = useLanguage();
  if (query.isLoading) return <DashboardLoading />;
  if (query.isError) return <ErrorMessage error={query.error} />;
  const data = query.data;
  if (!data) return null;
  const counts = Object.fromEntries(
    STATUSES.map((status) => [status, data.tasksByStatus[status]?.length ?? 0])
  ) as Record<TaskStatus, number>;
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <StatCard
          label={text('Hoàn thành tuần này', 'Completed this week')}
          value={data.completedThisWeek}
          accent="text-emerald-700"
        />
        <StatCard
          label={text('Hoàn thành tháng này', 'Completed this month')}
          value={data.completedThisMonth}
          accent="text-emerald-700"
        />
        <StatCard
          label={text('Quá hạn', 'Overdue')}
          value={data.overdueTasks.length}
          accent={data.overdueTasks.length ? 'text-rose-700' : 'text-gray-900'}
        />
        <StatCard label={text('Đến hạn 7 ngày', 'Due in 7 days')} value={data.dueSoonTasks.length} accent="text-amber-700" />
      </div>
      <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
        <SectionTitle>{text('Việc được giao cho tôi theo trạng thái', 'My assigned tasks by status')}</SectionTitle>
        <BarList values={counts} labels={getStatusLabels(text)} colors={STATUS_COLORS} />
      </div>
      <div className="grid gap-4 md:grid-cols-2">
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Task quá hạn', 'Overdue tasks')}</SectionTitle>
          <TaskRows
            tasks={data.overdueTasks}
            projectsById={projectsById}
            statusLabels={getStatusLabels(text)}
            language={language}
            empty={text('Bạn không có task quá hạn.', 'You have no overdue tasks.')}
          />
        </div>
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Sắp đến hạn', 'Due soon')}</SectionTitle>
          <TaskRows
            tasks={data.dueSoonTasks}
            projectsById={projectsById}
            statusLabels={getStatusLabels(text)}
            language={language}
            empty={text('Không có task đến hạn trong 7 ngày tới.', 'No tasks are due in the next 7 days.')}
          />
        </div>
      </div>
    </div>
  );
};

const OrganizationView: React.FC<{
  query: ReturnType<typeof useQuery<OrganizationDashboard>>;
  getName: (id?: string | null) => string;
}> = ({ query, getName }) => {
  const { text } = useLanguage();
  if (query.isLoading) return <DashboardLoading />;
  if (query.isError) return <ErrorMessage error={query.error} />;
  const data = query.data;
  if (!data) return null;
  const maxLoad = Math.max(1, ...data.memberWorkloads.map((member) => member.activeTaskCount));
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <StatCard label={text('Tổng số project', 'Total projects')} value={data.totalProjects} />
        <StatCard label={text('Đang hoạt động', 'Active')} value={data.activeProjects} accent="text-teal-700" />
        <StatCard label={text('Đã lưu trữ', 'Archived')} value={data.archivedProjects} />
        <StatCard label={text('Thành viên', 'Members')} value={data.memberCount} />
      </div>
      <div className="grid gap-4 md:grid-cols-2">
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Tiến độ project', 'Project progress')}</SectionTitle>
          {data.projects.length === 0 ? (
            <p className="text-xs text-gray-500">{text('Tổ chức chưa có project.', 'This organization has no projects yet.')}</p>
          ) : (
            <div className="max-h-80 space-y-3 overflow-y-auto">
              {data.projects.map((project) => (
                <div key={project.projectId} className="rounded-lg border border-gray-100 p-3">
                  <div className="flex justify-between gap-3">
                    <span className="truncate text-sm font-semibold text-gray-900">
                      {project.projectName}
                    </span>
                    <span className="shrink-0 text-xs text-gray-500">{project.status}</span>
                  </div>
                  <div className="mt-2 h-2 rounded-full bg-gray-100">
                    <div
                      className="h-2 rounded-full bg-teal-600"
                      style={{ width: `${Math.min(project.completionPercent, 100)}%` }}
                    />
                  </div>
                  <div className="mt-1 flex justify-between text-xs text-gray-500">
                    <span>
                      {project.completionPercent}% · {project.completedTasks}/{project.totalTasks}{' '}
                      task
                    </span>
                    <span>{project.overdueTasks} {text('quá hạn', 'overdue')}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
        <div className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm">
          <SectionTitle>{text('Tải công việc toàn tổ chức', 'Organization workload')}</SectionTitle>
          {data.memberWorkloads.length === 0 ? (
            <p className="text-xs text-gray-500">{text('Chưa có thành viên.', 'No members yet.')}</p>
          ) : (
            <div className="max-h-80 space-y-3 overflow-y-auto">
              {data.memberWorkloads
                .slice()
                .sort((a, b) => b.activeTaskCount - a.activeTaskCount)
                .map((member) => (
                  <div key={member.userId}>
                    <div className="mb-1 flex justify-between gap-3 text-xs">
                      <span className="truncate text-gray-700">{getName(member.userId)}</span>
                      <span className="shrink-0 text-gray-600">
                        {member.activeTaskCount} {text('đang mở', 'active')} · {member.taskCount} {text('tổng', 'total')}
                      </span>
                    </div>
                    <div className="h-2 rounded-full bg-gray-100">
                      <div
                        className="h-2 rounded-full bg-indigo-500"
                        style={{ width: `${(member.activeTaskCount / maxLoad) * 100}%` }}
                      />
                    </div>
                  </div>
                ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default DashboardSection;
