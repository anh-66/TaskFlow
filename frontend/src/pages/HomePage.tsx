import React, { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { normalizeError } from "../api/client";
import { organizationApi } from "../api/organization";
import { projectApi } from "../api/project";
import { taskApi } from "../api/task";
import DashboardSection from "../components/dashboard/DashboardSection";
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

const PAGE_SIZE = 100;
const WEEKDAYS = ["CN", "T2", "T3", "T4", "T5", "T6", "T7"];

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
      // Ignore projects whose access changed while the calendar was loading.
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
  return year + "-" + month + "-" + day;
};

const formatDateKey = (value?: string | null): string => {
  if (!value) return "Chưa thiết lập";
  const dateKey = value.slice(0, 10);
  const [year, month, day] = dateKey.split("-").map(Number);
  if (!year || !month || !day) return value;
  return new Date(year, month - 1, day).toLocaleDateString("vi-VN");
};

const formatMonth = (date: Date): string =>
  date.toLocaleDateString("vi-VN", { month: "long", year: "numeric" });

export const HomePage: React.FC = () => {
  const userId = useAuthStore((state) => state.user?.id);
  const [visibleMonth, setVisibleMonth] = useState(() => {
    const today = new Date();
    return new Date(today.getFullYear(), today.getMonth(), 1);
  });
  const [selectedDate, setSelectedDate] = useState<string | null>(null);

  const {
    data: tasks = [],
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
    tasks.forEach((task) => {
      addMarker(task.startDate, { task, kind: "start" });
      addMarker(task.dueDate, { task, kind: "end" });
    });
    return markers;
  }, [tasks]);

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

  const selectedTasks = useMemo(() => {
    if (!selectedDate) return [];
    const dayMarkers = markersByDate.get(selectedDate) || [];
    return Array.from(
      new Map(dayMarkers.map(({ task }) => [task.id, task])).values()
    );
  }, [markersByDate, selectedDate]);

  const changeMonth = (offset: number) => {
    setVisibleMonth(
      (current) => new Date(current.getFullYear(), current.getMonth() + offset, 1)
    );
  };

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <header className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
        <h1 className="text-2xl font-bold text-gray-900">Trang chủ</h1>
        <p className="mt-1 text-sm text-gray-500">
          Theo dõi lịch bắt đầu và kết thúc task trong các dự án của bạn.
        </p>
      </header>

      <DashboardSection />

      <section
        aria-labelledby="home-calendar-title"
        className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm sm:p-6"
      >
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-gray-100 pb-4">
          <div>
            <h2
              id="home-calendar-title"
              className="text-lg font-semibold text-gray-900"
            >
              Lịch theo tháng
            </h2>
            <p className="mt-1 text-sm text-gray-500">
              Chấm xanh: bắt đầu · Chấm đỏ: kết thúc
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => changeMonth(-1)}
              aria-label="Tháng trước"
              className="rounded-md p-2 text-gray-600 hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-teal-600"
            >
              <span aria-hidden="true">‹</span>
            </button>
            <label className="sr-only" htmlFor="home-calendar-month">
              Chọn tháng
            </label>
            <input
              id="home-calendar-month"
              type="month"
              value={
                visibleMonth.getFullYear() +
                "-" +
                String(visibleMonth.getMonth() + 1).padStart(2, "0")
              }
              onChange={(event) => {
                const [year, month] = event.target.value.split("-").map(Number);
                if (year && month) setVisibleMonth(new Date(year, month - 1, 1));
              }}
              className="rounded-md border border-gray-300 px-3 py-2 text-sm text-gray-700 focus:border-teal-600 focus:outline-none focus:ring-1 focus:ring-teal-600"
            />
            <button
              type="button"
              onClick={() => changeMonth(1)}
              aria-label="Tháng sau"
              className="rounded-md p-2 text-gray-600 hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-teal-600"
            >
              <span aria-hidden="true">›</span>
            </button>
            <button
              type="button"
              onClick={() => {
                const today = new Date();
                setVisibleMonth(
                  new Date(today.getFullYear(), today.getMonth(), 1)
                );
                setSelectedDate(getLocalDateKey(today));
              }}
              className="ml-1 rounded-md border border-gray-200 px-3 py-2 text-sm font-medium text-teal-700 hover:bg-teal-50"
            >
              Hôm nay
            </button>
          </div>
        </div>

        {isLoading ? (
          <div className="grid grid-cols-7 gap-1.5 pt-4" aria-label="Đang tải lịch">
            {Array.from({ length: 35 }, (_, index) => (
              <div
                key={index}
                className="h-20 animate-pulse rounded-lg bg-gray-100 sm:h-24"
              />
            ))}
          </div>
        ) : isError ? (
          <div className="py-12 text-center">
            <p className="text-sm text-red-700">
              {normalizeError(error).message || "Không thể tải dữ liệu lịch."}
            </p>
            <button
              type="button"
              onClick={() => void refetch()}
              className="mt-3 rounded-md border border-red-200 px-3 py-1.5 text-sm font-medium text-red-700 hover:bg-red-50"
            >
              Thử tải lại
            </button>
          </div>
        ) : (
          <>
            <div className="grid grid-cols-7 gap-1.5 pt-4">
              {WEEKDAYS.map((weekday, index) => (
                <div
                  key={weekday}
                  className={
                    "pb-2 text-center text-xs font-semibold " +
                    (index === 0 ? "text-orange-600" : "text-gray-500")
                  }
                >
                  {weekday}
                </div>
              ))}
              {monthCells.map((date, index) => {
                if (!date) {
                  return <div key={"empty-" + index} aria-hidden="true" />;
                }
                const dateKey = getLocalDateKey(date);
                const dayMarkers = markersByDate.get(dateKey) || [];
                const isSelected = selectedDate === dateKey;
                const isToday = dateKey === getLocalDateKey(new Date());
                const visibleMarkers = dayMarkers.slice(0, 4);
                return (
                  <button
                    key={dateKey}
                    type="button"
                    onClick={() => setSelectedDate(dateKey)}
                    aria-label={
                      date.getDate() +
                      " " +
                      formatMonth(visibleMonth) +
                      (dayMarkers.length
                        ? ", " + dayMarkers.length + " mốc task"
                        : "")
                    }
                    aria-pressed={isSelected}
                    className={
                      "flex min-h-[4.5rem] flex-col items-center rounded-lg border px-1 py-2 transition sm:min-h-24 sm:py-2.5 " +
                      (dayMarkers.length
                        ? "border-transparent bg-teal-100 hover:bg-teal-200 "
                        : "border-transparent bg-gray-50 hover:bg-gray-100 ") +
                      (isSelected
                        ? "border-teal-600 ring-1 ring-teal-600"
                        : isToday
                        ? "border-teal-300"
                        : "")
                    }
                  >
                    <span
                      className={
                        "text-sm " +
                        (index % 7 === 0 ? "text-orange-600 " : "text-gray-800 ") +
                        (isToday ? "font-bold" : "font-medium")
                      }
                    >
                      {date.getDate()}
                    </span>
                    <span className="mt-2 flex min-h-2.5 flex-wrap items-center justify-center gap-1">
                      {visibleMarkers.map((marker, markerIndex) => (
                        <span
                          key={
                            marker.task.id + "-" + marker.kind + "-" + markerIndex
                          }
                          aria-hidden="true"
                          className={
                            "h-1.5 w-1.5 rounded-full " +
                            (marker.kind === "start"
                              ? "bg-emerald-500"
                              : "bg-rose-600")
                          }
                        />
                      ))}
                      {dayMarkers.length > visibleMarkers.length && (
                        <span className="text-[9px] font-semibold leading-none text-gray-600">
                          +{dayMarkers.length - visibleMarkers.length}
                        </span>
                      )}
                    </span>
                  </button>
                );
              })}
            </div>
            <p className="mt-4 text-right text-xs text-gray-500">
              {formatMonth(visibleMonth)} · {tasks.length} task trong các dự án
            </p>
          </>
        )}
      </section>

      {selectedDate && (
        <div
          className="fixed inset-0 z-[60] flex items-center justify-center bg-gray-950/50 p-4"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setSelectedDate(null);
          }}
        >
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="calendar-day-title"
            className="max-h-[85vh] w-full max-w-2xl overflow-hidden rounded-xl bg-white shadow-2xl"
          >
            <header className="flex items-center justify-between border-b border-gray-200 px-5 py-4 sm:px-6">
              <div>
                <h2
                  id="calendar-day-title"
                  className="text-lg font-semibold text-teal-700"
                >
                  Lịch task, ngày {formatDateKey(selectedDate)}
                </h2>
                <p className="mt-0.5 text-xs text-gray-500">
                  {selectedTasks.length} task có mốc bắt đầu hoặc kết thúc
                </p>
              </div>
              <button
                type="button"
                onClick={() => setSelectedDate(null)}
                aria-label="Đóng lịch ngày"
                className="rounded-md p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-800"
              >
                <span aria-hidden="true">×</span>
              </button>
            </header>

            <div className="max-h-[calc(85vh-5.5rem)] space-y-3 overflow-y-auto p-5 sm:p-6">
              {selectedTasks.length === 0 ? (
                <p className="rounded-lg bg-gray-50 px-4 py-8 text-center text-sm text-gray-500">
                  Không có task bắt đầu hoặc kết thúc trong ngày này.
                </p>
              ) : (
                selectedTasks.map((task) => (
                  <Link
                    key={task.id}
                    to={
                      (task.organizationId
                        ? "/orgs/" + task.organizationId + "/"
                        : "/") +
                      "projects/" +
                      task.projectId +
                      "?taskId=" +
                      task.id
                    }
                    onClick={() => setSelectedDate(null)}
                    className="block rounded-lg border-l-4 border-teal-500 bg-emerald-50 p-4 text-left transition hover:bg-emerald-100 focus:outline-none focus:ring-2 focus:ring-teal-600"
                  >
                    <h3 className="font-semibold text-gray-900">{task.title}</h3>
                    <p className="mt-1 text-sm text-gray-700">
                      Dự án: <span className="font-medium">{task.projectName}</span>
                    </p>
                    <div className="mt-3 grid grid-cols-1 gap-1 text-sm text-gray-700 sm:grid-cols-2">
                      <p>
                        <span className="font-semibold text-emerald-700">
                          Bắt đầu:
                        </span>{" "}
                        {formatDateKey(task.startDate)}
                      </p>
                      <p>
                        <span className="font-semibold text-rose-700">
                          Kết thúc:
                        </span>{" "}
                        {formatDateKey(task.dueDate)}
                      </p>
                    </div>
                    <p className="mt-3 text-xs font-medium text-teal-700">
                      Mở task →
                    </p>
                  </Link>
                ))
              )}
            </div>
          </section>
        </div>
      )}
    </div>
  );
};

export default HomePage;
