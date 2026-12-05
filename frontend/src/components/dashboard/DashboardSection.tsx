import React, { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { dashboardApi } from '../../api/dashboard';
import { normalizeError } from '../../api/client';
import { organizationApi } from '../../api/organization';
import { projectApi } from '../../api/project';
import { useUserNames } from '../../hooks/useUserNames';
import { useAuthStore } from '../../store/auth';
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

type DashboardMode = 'project' | 'mine' | 'organization';
type DashboardResources = { organizations: Organization[]; projects: Project[] };

const STATUS_LABELS: Record<TaskStatus, string> = {
  TODO: 'Cần làm',
  IN_PROGRESS: 'Đang làm',
  REVIEW: 'Đang duyệt',
  DONE: 'Hoàn thành',
};
const PRIORITY_LABELS: Record<TaskPriority, string> = {
  LOW: 'Thấp',
  MEDIUM: 'Trung bình',
  HIGH: 'Cao',
  URGENT: 'Khẩn cấp',
};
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

const formatDate = (value?: string | null): string => {
  if (!value) return 'Chưa thiết lập';
  const date = new Date(value.slice(0, 10) + 'T00:00:00');
  return Number.isNaN(date.getTime()) ? value : date.toLocaleDateString('vi-VN');
};

const scheduleLabel: Record<string, string> = {
  COMPLETED: 'Đã hoàn thành',
  ON_TRACK: 'Đúng tiến độ',
  BEHIND: 'Có nguy cơ trễ',
  LATE: 'Trễ tiến độ',
  NO_SCHEDULE: 'Chưa có lịch',
};

const StatCard: React.FC<{
  label: string;
  value: string | number;
  detail?: string;
  accent?: string;
}> = ({ label, value, detail, accent = 'text-gray-900' }) => (
  <div className="rounded-lg border border-gray-200 bg-white p-4">
    <p className="text-xs font-medium uppercase tracking-wide text-gray-500">{label}</p>
    <p className={`mt-2 text-2xl font-bold ${accent}`}>{value}</p>
    {detail && <p className="mt-1 text-xs text-gray-500">{detail}</p>}
  </div>
);

const BarList: React.FC<{
  values: Record<string, number>;
  labels: Record<string, string>;
  colors: Record<string, string>;
}> = ({ values, labels, colors }) => {
  const total = Object.values(values).reduce((sum, value) => sum + value, 0);
  return (
    <div className="space-y-3">
      {Object.entries(values).map(([key, value]) => (
        <div key={key}>
          <div className="mb-1 flex justify-between text-sm">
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
  <h3 className="mb-4 text-base font-semibold text-gray-900">{children}</h3>
);

const TaskRows: React.FC<{
  tasks: TaskResponse[];
  projectsById: Map<string, Project>;
  empty: string;
}> = ({ tasks, projectsById, empty }) => (
  <div className="space-y-2">
    {tasks.length === 0 ? (
      <p className="rounded-lg bg-gray-50 px-4 py-5 text-sm text-gray-500">{empty}</p>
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
            className="flex items-start justify-between gap-4 rounded-lg border border-gray-100 px-3 py-2.5 hover:border-teal-200 hover:bg-teal-50"
          >
            <span className="min-w-0">
              <span className="block truncate text-sm font-medium text-gray-900">{task.title}</span>
              <span className="mt-0.5 block truncate text-xs text-gray-500">
                {project?.name ?? 'Dự án'} · {STATUS_LABELS[task.status]}
              </span>
            </span>
            <span className="shrink-0 text-xs font-medium text-rose-700">
              {formatDate(task.dueDate)}
            </span>
          </Link>
        );
      })
    )}
  </div>
);

const DashboardSection: React.FC = () => {
  const userId = useAuthStore((state) => state.user?.id);
  const [mode, setMode] = useState<DashboardMode>('project');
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
  const isOwner = [currentOrganization?.myRole, currentOrganization?.role].some(
    (role) => role === 'OWNER' || role === 'ORGANIZATION_OWNER'
  );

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

  const selectMode = (next: DashboardMode) => {
    if (next === 'organization' && !isOwner) return;
    setMode(next);
  };

  return (
    <section className="overflow-hidden rounded-xl border border-gray-200 bg-gray-50 shadow-sm">
      <div className="border-b border-gray-200 bg-white p-5 sm:p-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h2 className="text-xl font-bold text-gray-900">Tổng quan công việc</h2>
            <p className="mt-1 text-sm text-gray-500">
              Theo dõi tiến độ, hạn chót và tải công việc ngay tại trang chủ.
            </p>
          </div>
          <div className="flex flex-wrap gap-2" role="tablist" aria-label="Phạm vi thống kê">
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'project'}
              onClick={() => selectMode('project')}
              className={`rounded-lg px-3 py-2 text-sm font-medium ${mode === 'project' ? 'bg-teal-700 text-white' : 'bg-gray-100 text-gray-700 hover:bg-gray-200'}`}
            >
              Dự án
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'mine'}
              onClick={() => selectMode('mine')}
              className={`rounded-lg px-3 py-2 text-sm font-medium ${mode === 'mine' ? 'bg-teal-700 text-white' : 'bg-gray-100 text-gray-700 hover:bg-gray-200'}`}
            >
              Việc của tôi
            </button>
            {isOwner && (
              <button
                type="button"
                role="tab"
                aria-selected={mode === 'organization'}
                onClick={() => selectMode('organization')}
                className={`rounded-lg px-3 py-2 text-sm font-medium ${mode === 'organization' ? 'bg-teal-700 text-white' : 'bg-gray-100 text-gray-700 hover:bg-gray-200'}`}
              >
                Tổ chức
              </button>
            )}
          </div>
        </div>

        {mode !== 'mine' && (
          <div className="mt-5 flex flex-wrap gap-3">
            <label className="text-xs font-medium text-gray-600">
              Tổ chức
              <select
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
                  if (mode === 'organization' && !nextIsOwner) setMode('project');
                }}
                className="mt-1 block min-w-52 rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-800"
              >
                {organizations.map((org) => (
                  <option key={org.id} value={org.id}>
                    {org.name}
                  </option>
                ))}
              </select>
            </label>
            {mode === 'project' && (
              <label className="text-xs font-medium text-gray-600">
                Dự án
                <select
                  value={currentProjectId}
                  onChange={(event) => setProjectId(event.target.value)}
                  className="mt-1 block min-w-60 rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-800"
                >
                  {organizationProjects.map((project) => (
                    <option key={project.id} value={project.id}>
                      {project.name}
                    </option>
                  ))}
                </select>
              </label>
            )}
          </div>
        )}
      </div>

      <div className="p-5 sm:p-6">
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
            <p className="text-sm text-gray-500">Chỉ Owner mới xem được thống kê cấp tổ chức.</p>
          ))}
      </div>
    </section>
  );
};

const DashboardLoading: React.FC = () => (
  <div className="grid grid-cols-2 gap-3 md:grid-cols-4" aria-label="Đang tải thống kê">
    {Array.from({ length: 4 }, (_, index) => (
      <div key={index} className="h-24 animate-pulse rounded-lg bg-gray-200" />
    ))}
  </div>
);

const ErrorMessage: React.FC<{ error: unknown }> = ({ error }) => (
  <p
    role="alert"
    className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
  >
    {normalizeError(error).message || 'Không thể tải thống kê.'}
  </p>
);

const ProjectView: React.FC<{
  query: ReturnType<typeof useQuery<ProjectDashboard>>;
  names: (id?: string | null) => string;
}> = ({ query, names }) => {
  if (query.isLoading) return <DashboardLoading />;
  if (query.isError) return <ErrorMessage error={query.error} />;
  const data = query.data;
  if (!data) return <p className="text-sm text-gray-500">Chọn một dự án để xem thống kê.</p>;
  return (
    <div className="space-y-5">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-3 xl:grid-cols-6">
        <StatCard
          label="Tổng số task"
          value={data.totalTasks}
          detail={`${data.completedTasks} đã hoàn thành`}
        />
        <StatCard
          label="Hoàn thành"
          value={`${data.completionPercent}%`}
          detail={`${data.completedTasks} / ${data.totalTasks} task`}
          accent="text-emerald-700"
        />
        <StatCard
          label="Quá hạn"
          value={data.overdueTasks}
          accent={data.overdueTasks ? 'text-rose-700' : 'text-gray-900'}
        />
        <StatCard label="Đến hạn 7 ngày" value={data.dueSoonTasks} accent="text-amber-700" />
        <StatCard label="Chưa giao" value={data.unassignedTasks} />
        <StatCard
          label="Cycle time trung bình"
          value={data.cycleTimeSampleCount ? `${data.averageCycleTimeDays} ngày` : '—'}
          detail={`${data.cycleTimeSampleCount} task đã đo`}
        />
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Task theo trạng thái</SectionTitle>
          <BarList values={data.tasksByStatus} labels={STATUS_LABELS} colors={STATUS_COLORS} />
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Task theo mức ưu tiên</SectionTitle>
          <BarList
            values={data.tasksByPriority}
            labels={PRIORITY_LABELS}
            colors={PRIORITY_COLORS}
          />
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Tiến độ so với thời gian</SectionTitle>
          <div className="flex justify-between gap-3 text-sm text-gray-600">
            <span>Bắt đầu: {formatDate(data.startDate)}</span>
            <span>Kết thúc: {formatDate(data.endDate)}</span>
          </div>
          <div className="mt-4">
            <div className="mb-1 flex justify-between text-xs text-gray-500">
              <span>Đã hoàn thành {data.completionPercent}%</span>
              <span>Kỳ vọng {data.plannedCompletionPercent}%</span>
            </div>
            <div className="relative h-3 rounded-full bg-gray-100">
              <div
                className="h-3 rounded-full bg-teal-600"
                style={{ width: `${Math.min(data.completionPercent, 100)}%` }}
              />
              <span
                title={`Kỳ vọng ${data.plannedCompletionPercent}%`}
                className="absolute -top-1 h-5 w-0.5 bg-orange-500"
                style={{ left: `${Math.min(data.plannedCompletionPercent, 100)}%` }}
              />
            </div>
          </div>
          <p
            className={`mt-3 text-sm font-semibold ${data.scheduleStatus === 'LATE' || data.scheduleStatus === 'BEHIND' ? 'text-rose-700' : 'text-emerald-700'}`}
          >
            {scheduleLabel[data.scheduleStatus] ?? data.scheduleStatus}
          </p>
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Tải công việc theo thành viên</SectionTitle>
          {data.memberWorkloads.length === 0 ? (
            <p className="text-sm text-gray-500">Chưa có thành viên trong dự án.</p>
          ) : (
            <div className="space-y-2">
              {data.memberWorkloads.map((member) => (
                <div
                  key={member.userId}
                  className="flex items-center justify-between rounded-md bg-gray-50 px-3 py-2 text-sm"
                >
                  <span className="truncate pr-3 text-gray-700">{names(member.userId)}</span>
                  <span className="shrink-0 font-medium text-gray-900">
                    {member.taskCount} task · {member.activeTaskCount} đang mở
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Burndown · task còn lại theo tuần</SectionTitle>
          <BurndownChart points={data.burndown} />
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Throughput · task hoàn thành mỗi tuần</SectionTitle>
          <ThroughputChart points={data.throughput} />
        </div>
      </div>
    </div>
  );
};

const BurndownChart: React.FC<{ points: ProjectDashboard['burndown'] }> = ({ points }) => {
  if (points.length === 0) return <p className="text-sm text-gray-500">Chưa có dữ liệu lịch sử.</p>;
  const width = 600;
  const height = 150;
  const left = 30;
  const right = 12;
  const top = 10;
  const bottom = 24;
  const max = Math.max(1, ...points.map((point) => point.remainingTasks));
  const plotWidth = width - left - right;
  const plotHeight = height - top - bottom;
  const coordinates = points.map((point, index) => ({
    x: left + (points.length === 1 ? 0 : (index / (points.length - 1)) * plotWidth),
    y: top + plotHeight - (point.remainingTasks / max) * plotHeight,
    ...point,
  }));
  return (
    <div>
      <svg
        role="img"
        aria-label="Biểu đồ burndown task còn lại trong 12 tuần"
        viewBox={`0 0 ${width} ${height}`}
        className="w-full overflow-visible"
      >
        <line
          x1={left}
          y1={top + plotHeight}
          x2={width - right}
          y2={top + plotHeight}
          className="stroke-gray-300"
        />
        <line x1={left} y1={top} x2={left} y2={top + plotHeight} className="stroke-gray-300" />
        <polyline
          fill="none"
          stroke="currentColor"
          strokeWidth="3"
          strokeLinecap="round"
          strokeLinejoin="round"
          points={coordinates.map(({ x, y }) => `${x},${y}`).join(' ')}
          className="text-teal-600"
        />
        {coordinates.map((point) => (
          <circle key={point.date} cx={point.x} cy={point.y} r="3.5" className="fill-teal-600">
            <title>
              {formatDate(point.date)}: {point.remainingTasks} task còn lại
            </title>
          </circle>
        ))}
        <text x={left} y={height - 3} className="fill-gray-500 text-[10px]">
          {formatDate(points[0].date)}
        </text>
        <text
          x={width - right}
          y={height - 3}
          textAnchor="end"
          className="fill-gray-500 text-[10px]"
        >
          {formatDate(points[points.length - 1].date)}
        </text>
        <text x="2" y={top + 4} className="fill-gray-500 text-[10px]">
          {max}
        </text>
        <text x="12" y={top + plotHeight} className="fill-gray-500 text-[10px]">
          0
        </text>
      </svg>
      <p className="mt-1 text-xs text-gray-500">Dữ liệu 12 tuần gần nhất</p>
    </div>
  );
};

const ThroughputChart: React.FC<{ points: ProjectDashboard['throughput'] }> = ({ points }) => {
  if (points.length === 0) return <p className="text-sm text-gray-500">Chưa có dữ liệu lịch sử.</p>;
  const max = Math.max(1, ...points.map((point) => point.completedTasks));
  return (
    <div>
      <div className="flex h-36 items-end gap-1 border-b border-l border-gray-300 px-2">
        {points.map((point) => (
          <div
            key={point.weekStart}
            className="group relative flex h-full flex-1 items-end justify-center"
          >
            <div
              title={`${formatDate(point.weekStart)}: ${point.completedTasks} task`}
              className="w-full max-w-7 rounded-t bg-indigo-500 transition-colors group-hover:bg-indigo-700"
              style={{
                height: `${Math.max(point.completedTasks ? 6 : 0, (point.completedTasks / max) * 100)}%`,
              }}
            />
          </div>
        ))}
      </div>
      <div className="mt-1 flex justify-between text-[10px] text-gray-500">
        <span>{formatDate(points[0].weekStart)}</span>
        <span>{formatDate(points[points.length - 1].weekStart)}</span>
      </div>
      <p className="mt-2 text-xs text-gray-500">
        Task chuyển sang DONE theo tuần · 12 tuần gần nhất
      </p>
    </div>
  );
};

const PersonalView: React.FC<{
  query: ReturnType<typeof useQuery<PersonalDashboard>>;
  projectsById: Map<string, Project>;
}> = ({ query, projectsById }) => {
  if (query.isLoading) return <DashboardLoading />;
  if (query.isError) return <ErrorMessage error={query.error} />;
  const data = query.data;
  if (!data) return null;
  const counts = Object.fromEntries(
    STATUSES.map((status) => [status, data.tasksByStatus[status]?.length ?? 0])
  ) as Record<TaskStatus, number>;
  return (
    <div className="space-y-5">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <StatCard
          label="Hoàn thành tuần này"
          value={data.completedThisWeek}
          accent="text-emerald-700"
        />
        <StatCard
          label="Hoàn thành tháng này"
          value={data.completedThisMonth}
          accent="text-emerald-700"
        />
        <StatCard
          label="Quá hạn"
          value={data.overdueTasks.length}
          accent={data.overdueTasks.length ? 'text-rose-700' : 'text-gray-900'}
        />
        <StatCard label="Đến hạn 7 ngày" value={data.dueSoonTasks.length} accent="text-amber-700" />
      </div>
      <div className="rounded-lg border border-gray-200 bg-white p-4">
        <SectionTitle>Việc được giao cho tôi theo trạng thái</SectionTitle>
        <BarList values={counts} labels={STATUS_LABELS} colors={STATUS_COLORS} />
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Task quá hạn</SectionTitle>
          <TaskRows
            tasks={data.overdueTasks}
            projectsById={projectsById}
            empty="Bạn không có task quá hạn."
          />
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Sắp đến hạn</SectionTitle>
          <TaskRows
            tasks={data.dueSoonTasks}
            projectsById={projectsById}
            empty="Không có task đến hạn trong 7 ngày tới."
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
  if (query.isLoading) return <DashboardLoading />;
  if (query.isError) return <ErrorMessage error={query.error} />;
  const data = query.data;
  if (!data) return null;
  const maxLoad = Math.max(1, ...data.memberWorkloads.map((member) => member.activeTaskCount));
  return (
    <div className="space-y-5">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <StatCard label="Tổng số project" value={data.totalProjects} />
        <StatCard label="Đang hoạt động" value={data.activeProjects} accent="text-teal-700" />
        <StatCard label="Đã lưu trữ" value={data.archivedProjects} />
        <StatCard label="Thành viên" value={data.memberCount} />
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Tiến độ project</SectionTitle>
          {data.projects.length === 0 ? (
            <p className="text-sm text-gray-500">Tổ chức chưa có project.</p>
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
                    <span>{project.overdueTasks} quá hạn</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
        <div className="rounded-lg border border-gray-200 bg-white p-4">
          <SectionTitle>Tải công việc toàn tổ chức</SectionTitle>
          {data.memberWorkloads.length === 0 ? (
            <p className="text-sm text-gray-500">Chưa có thành viên.</p>
          ) : (
            <div className="max-h-80 space-y-3 overflow-y-auto">
              {data.memberWorkloads
                .slice()
                .sort((a, b) => b.activeTaskCount - a.activeTaskCount)
                .map((member) => (
                  <div key={member.userId}>
                    <div className="mb-1 flex justify-between gap-3 text-sm">
                      <span className="truncate text-gray-700">{getName(member.userId)}</span>
                      <span className="shrink-0 text-gray-600">
                        {member.activeTaskCount} đang mở · {member.taskCount} tổng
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
      <div className="rounded-lg border border-gray-200 bg-white p-4">
        <SectionTitle>Project có nhiều task quá hạn nhất</SectionTitle>
        {data.mostOverdueProjects.length === 0 ? (
          <p className="text-sm text-gray-500">Không có task quá hạn trong các project.</p>
        ) : (
          <ol className="space-y-2">
            {data.mostOverdueProjects.map((project) => (
              <li
                key={project.projectId}
                className="flex justify-between gap-3 rounded-md bg-rose-50 px-3 py-2 text-sm"
              >
                <span className="truncate font-medium text-gray-800">{project.projectName}</span>
                <span className="shrink-0 font-semibold text-rose-700">
                  {project.overdueTasks} task
                </span>
              </li>
            ))}
          </ol>
        )}
      </div>
    </div>
  );
};

export default DashboardSection;
