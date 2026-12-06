import React, { useCallback, useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { normalizeError } from "../api/client";
import { organizationApi } from "../api/organization";
import { projectApi } from "../api/project";
import { taskApi } from "../api/task";
import DashboardSection, {
  type DashboardMode,
} from "../components/dashboard/DashboardSection";
import { useAuthStore } from "../store/auth";
import type { Organization, Project, TaskResponse } from "../types";

interface ProjectTask extends TaskResponse {
  projectName: string;
  organizationId?: string;
}

type CalendarMarker = {
  task: ProjectTask;
  kind: "start" | "end";
};

type MonthMilestone = {
  id: string;
  dateKey: string;
  label: string;
  link?: string;
  kind: "start" | "end";
};

const PAGE_SIZE = 100;

interface PageResult<T> {
  content: T[];
  totalPages: number;
}

const getAllPages = async <T,>(
  getPage: (page: number) => Promise<PageResult<T>>
): Promise<T[]> => {
  const firstPage = await getPage(0);
  const results = [...firstPage.content];
  for (let page = 1; page < firstPage.totalPages; page += 1) {
    const nextPage = await getPage(page);
    results.push(...nextPage.content);
  }
  return results;
};

const mapWithConcurrency = async <T, R>(
  items: T[],
  concurrency: number,
  mapItem: (item: T) => Promise<R>
): Promise<R[]> => {
  const results = new Array<R>(items.length);
  let nextIndex = 0;
  await Promise.all(
    Array.from({ length: Math.min(concurrency, items.length) }, async () => {
      while (nextIndex < items.length) {
        const index = nextIndex;
        nextIndex += 1;
        results[index] = await mapItem(items[index]);
      }
    })
  );
  return results;
};

const loadCalendarTasks = async (): Promise<ProjectTask[]> => {
  const organizations = await getAllPages<Organization>((page) =>
    organizationApi.list(page, PAGE_SIZE)
  );
  const projectsByOrganization = await mapWithConcurrency(
    organizations,
    5,
    (organization) =>
      getAllPages<Project>((page) =>
        projectApi.listByOrg(organization.id, page, PAGE_SIZE)
      )
  );
  const projects = projectsByOrganization.flat();
  const tasksByProject = await mapWithConcurrency(projects, 5, async (project) => {
    try {
      const tasks = await getAllPages<TaskResponse>((page) =>
        taskApi.listByProject(project.id, page, PAGE_SIZE)
      );
      return tasks.map((task) => ({
        ...task,
        projectName: project.name,
        organizationId: project.organizationId || project.orgId,
      }));
    } catch (error) {
      const status = normalizeError(error).status;
      if (status === 403 || status === 404) return [];
      throw error;
    }
  });
  return tasksByProject.flat();
};

const getLocalDateKey = (date: Date): string => {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
};

const formatDayMonth = (dateKey: string): string => {
  const parts = dateKey.split("-");
  if (parts.length !== 3) return dateKey;
  return `${parts[2]}/${parts[1]}`;
};

const formatMonthTitle = (date: Date): string =>
  `Tháng ${date.getMonth() + 1}, ${date.getFullYear()}`;

export const HomePage: React.FC = () => {
  const userId = useAuthStore((state) => state.user?.id);
  const [mode, setMode] = useState<DashboardMode>("project");
  const [dashboardContext, setDashboardContext] = useState<{
    organizationId: string;
    projectId: string;
    selectedProject?: Project;
    isOwner: boolean;
  }>({
    organizationId: "",
    projectId: "",
    isOwner: false,
  });

  const [visibleMonth, setVisibleMonth] = useState(() => {
    const today = new Date();
    return new Date(today.getFullYear(), today.getMonth(), 1);
  });
  const [selectedDate, setSelectedDate] = useState<string | null>(null);

  const handleContextChange = useCallback(
    (next: {
      organizationId: string;
      projectId: string;
      selectedProject?: Project;
      isOwner: boolean;
    }) => {
      setDashboardContext(next);
    },
    []
  );

  const {
    data: allTasks = [],
    isLoading,
    isError,
    error,
    refetch,
  } = useQuery({
    queryKey: ["homeCalendarTasks", userId],
    queryFn: loadCalendarTasks,
    enabled: Boolean(userId),
    staleTime: 60_000,
  });

  const scopedTasks = useMemo(() => {
    if (mode === "project" && dashboardContext.projectId) {
      return allTasks.filter((t) => t.projectId === dashboardContext.projectId);
    }
    if (mode === "mine" && userId) {
      return allTasks.filter((t) => t.assigneeIds?.includes(userId));
    }
    if (mode === "organization" && dashboardContext.organizationId) {
      return allTasks.filter(
        (t) => t.organizationId === dashboardContext.organizationId
      );
    }
    return allTasks;
  }, [allTasks, mode, dashboardContext.projectId, dashboardContext.organizationId, userId]);

  const markersByDate = useMemo(() => {
    const markers = new Map<string, CalendarMarker[]>();
    const addMarker = (
      date: string | null | undefined,
      marker: CalendarMarker
    ) => {
      if (!date) return;
      const key = date.slice(0, 10);
      const dayMarkers = markers.get(key) || [];
      dayMarkers.push(marker);
      markers.set(key, dayMarkers);
    };
    scopedTasks.forEach((task) => {
      addMarker(task.startDate, { task, kind: "start" });
      addMarker(task.dueDate, { task, kind: "end" });
    });
    return markers;
  }, [scopedTasks]);

  const monthCells = useMemo(() => {
    const year = visibleMonth.getFullYear();
    const month = visibleMonth.getMonth();
    const offset = new Date(year, month, 1).getDay();
    const dayCount = new Date(year, month + 1, 0).getDate();
    const cellCount = Math.ceil((offset + dayCount) / 7) * 7;
    return Array.from({ length: cellCount }, (_, index) => {
      const day = index - offset + 1;
      return day < 1 || day > dayCount ? null : new Date(year, month, day);
    });
  }, [visibleMonth]);

  const visibleMonthPrefix = `${visibleMonth.getFullYear()}-${String(
    visibleMonth.getMonth() + 1
  ).padStart(2, "0")}`;

  const monthMilestones = useMemo(() => {
    const items: MonthMilestone[] = [];
    const proj = dashboardContext.selectedProject;
    if (mode === "project" && proj) {
      if (proj.startDate && proj.startDate.slice(0, 7) === visibleMonthPrefix) {
        items.push({
          id: `proj-start-${proj.id}`,
          dateKey: proj.startDate.slice(0, 10),
          label: "Bắt đầu dự án",
          kind: "start",
        });
      }
      if (proj.endDate && proj.endDate.slice(0, 7) === visibleMonthPrefix) {
        items.push({
          id: `proj-end-${proj.id}`,
          dateKey: proj.endDate.slice(0, 10),
          label: "Hạn chót dự án",
          kind: "end",
        });
      }
    }

    scopedTasks.forEach((task) => {
      const link = task.organizationId
        ? `/orgs/${task.organizationId}/projects/${task.projectId}?taskId=${task.id}`
        : `/projects/${task.projectId}?taskId=${task.id}`;
      if (task.dueDate && task.dueDate.slice(0, 7) === visibleMonthPrefix) {
        items.push({
          id: `task-due-${task.id}`,
          dateKey: task.dueDate.slice(0, 10),
          label: `Hạn chót: ${task.title}`,
          link,
          kind: "end",
        });
      } else if (
        task.startDate &&
        task.startDate.slice(0, 7) === visibleMonthPrefix
      ) {
        items.push({
          id: `task-start-${task.id}`,
          dateKey: task.startDate.slice(0, 10),
          label: `Bắt đầu: ${task.title}`,
          link,
          kind: "start",
        });
      }
    });

    items.sort((a, b) => a.dateKey.localeCompare(b.dateKey));
    return selectedDate
      ? items.filter((item) => item.dateKey === selectedDate)
      : items;
  }, [
    mode,
    dashboardContext.selectedProject,
    scopedTasks,
    visibleMonthPrefix,
    selectedDate,
  ]);

  const changeMonth = (offset: number) => {
    setVisibleMonth(
      (current) => new Date(current.getFullYear(), current.getMonth() + offset, 1)
    );
    setSelectedDate(null);
  };

  return (
    <div className="mx-auto max-w-[1400px] grid grid-cols-1 xl:grid-cols-[minmax(0,1fr)_320px] gap-6 items-start">
      {/* Left Main Dashboard */}
      <DashboardSection
        mode={mode}
        onModeChange={setMode}
        onContextChange={handleContextChange}
      />

      {/* Right Calendar & Milestones Panel */}
      <aside className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm space-y-5">
        {/* Month Calendar */}
        <section aria-labelledby="home-calendar-title" className="space-y-3">
          <h2
            id="home-calendar-title"
            className="text-base font-semibold text-gray-900"
          >
            Lịch theo tháng
          </h2>

          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => changeMonth(-1)}
                aria-label="Tháng trước"
                className="rounded-md p-1 text-gray-500 hover:bg-gray-100"
              >
                ‹
              </button>
              <span className="text-sm font-medium text-gray-800">
                {formatMonthTitle(visibleMonth)}
              </span>
              <button
                type="button"
                onClick={() => changeMonth(1)}
                aria-label="Tháng sau"
                className="rounded-md p-1 text-gray-500 hover:bg-gray-100"
              >
                ›
              </button>
            </div>
            <button
              type="button"
              onClick={() => {
                const today = new Date();
                setVisibleMonth(new Date(today.getFullYear(), today.getMonth(), 1));
                setSelectedDate(null);
              }}
              className="rounded-md border border-gray-200 px-2.5 py-1 text-xs font-medium text-gray-700 hover:bg-gray-50"
            >
              Hôm nay
            </button>
          </div>

          {isLoading ? (
            <div className="grid grid-cols-7 gap-1 pt-2" aria-label="Đang tải lịch">
              {Array.from({ length: 28 }, (_, i) => (
                <div key={i} className="h-8 animate-pulse rounded bg-gray-100" />
              ))}
            </div>
          ) : isError ? (
            <div className="py-4 text-center">
              <p className="text-xs text-red-600">
                {normalizeError(error).message || "Không thể tải lịch."}
              </p>
              <button
                type="button"
                onClick={() => void refetch()}
                className="mt-2 text-xs font-medium text-teal-700 hover:underline"
              >
                Thử tải lại
              </button>
            </div>
          ) : (
            <div className="grid grid-cols-7 gap-1 text-center">
              {monthCells.map((date, index) => {
                if (!date) {
                  return <div key={`empty-${index}`} aria-hidden="true" />;
                }
                const dateKey = getLocalDateKey(date);
                const dayMarkers = markersByDate.get(dateKey) || [];
                const proj = dashboardContext.selectedProject;
                const hasProjStart =
                  mode === "project" && proj?.startDate?.slice(0, 10) === dateKey;
                const hasProjEnd =
                  mode === "project" && proj?.endDate?.slice(0, 10) === dateKey;
                const hasStart =
                  hasProjStart || dayMarkers.some((m) => m.kind === "start");
                const hasEnd =
                  hasProjEnd || dayMarkers.some((m) => m.kind === "end");
                const isToday = dateKey === getLocalDateKey(new Date());
                const isSelected = selectedDate === dateKey;

                return (
                  <button
                    key={dateKey}
                    type="button"
                    onClick={() =>
                      setSelectedDate((cur) => (cur === dateKey ? null : dateKey))
                    }
                    className={`flex flex-col items-center justify-center rounded-lg py-1.5 text-xs transition ${
                      isSelected
                        ? "bg-teal-700 font-semibold text-white"
                        : isToday || hasStart || hasEnd
                        ? "bg-emerald-50 font-semibold text-emerald-800 hover:bg-emerald-100"
                        : "text-gray-700 hover:bg-gray-100"
                    }`}
                  >
                    <span>{date.getDate()}</span>
                    <span className="mt-0.5 flex h-1.5 items-center gap-0.5">
                      {hasStart && (
                        <span
                          className={`h-1.5 w-1.5 rounded-full ${
                            isSelected ? "bg-white" : "bg-emerald-500"
                          }`}
                        />
                      )}
                      {hasEnd && (
                        <span
                          className={`h-1.5 w-1.5 rounded-full ${
                            isSelected ? "bg-rose-200" : "bg-rose-500"
                          }`}
                        />
                      )}
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </section>

        {/* Monthly Milestones */}
        <section className="rounded-xl border border-gray-200 bg-gray-50/70 p-3.5 space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <h3 className="text-sm font-semibold text-gray-900">
              {selectedDate
                ? `Mốc ngày ${formatDayMonth(selectedDate)}`
                : `Mốc thời gian tháng ${visibleMonth.getMonth() + 1}`}
            </h3>
            {selectedDate && (
              <button
                type="button"
                onClick={() => setSelectedDate(null)}
                className="text-xs font-medium text-teal-700 hover:underline"
              >
                Xem cả tháng
              </button>
            )}
          </div>

          {monthMilestones.length === 0 ? (
            <p className="text-xs text-gray-500">
              Không có mốc thời gian nào trong khoảng này.
            </p>
          ) : (
            <ul className="space-y-1.5 text-xs text-gray-700">
              {monthMilestones.slice(0, 8).map((milestone) => (
                <li key={milestone.id} className="flex items-start gap-1.5">
                  <span
                    className={`mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full ${
                      milestone.kind === "end" ? "bg-rose-500" : "bg-emerald-500"
                    }`}
                  />
                  {milestone.link ? (
                    <Link
                      to={milestone.link}
                      className="truncate hover:text-teal-700 hover:underline"
                      title={`${formatDayMonth(milestone.dateKey)}: ${milestone.label}`}
                    >
                      <span className="font-medium">
                        {formatDayMonth(milestone.dateKey)}:
                      </span>{" "}
                      {milestone.label}
                    </Link>
                  ) : (
                    <span className="truncate">
                      <span className="font-medium">
                        {formatDayMonth(milestone.dateKey)}:
                      </span>{" "}
                      {milestone.label}
                    </span>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>
      </aside>
    </div>
  );
};

export default HomePage;
