import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor, within } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ProjectBoardTab } from "./ProjectBoardTab";
import { taskApi } from "../../api/task";
import { organizationApi } from "../../api/organization";
import { userApi } from "../../api/user";

const mockAuthState = {
  user: { id: "user-member", displayName: "Member User" },
};

vi.mock("../../store/auth", () => ({
  useAuthStore: (selector?: (state: typeof mockAuthState) => unknown) => {
    return selector ? selector(mockAuthState) : mockAuthState;
  },
}));

vi.mock("../../api/task", () => ({
  taskApi: {
    getBoard: vi.fn(),
    moveTask: vi.fn(),
  },
}));

vi.mock("../../api/organization", () => ({
  organizationApi: {
    getById: vi.fn(),
  },
}));

vi.mock("../../api/user", () => ({
  userApi: {
    lookupUsers: vi.fn(),
  },
}));

vi.mock("./TaskDetailModal", () => ({
  TaskDetailModal: ({
    taskId,
    onClose,
  }: {
    taskId: string | null;
    onClose: () => void;
  }) =>
    taskId ? (
      <section role="dialog" aria-label={`Task detail ${taskId}`}>
        <button type="button" onClick={onClose}>Đóng task</button>
      </section>
    ) : null,
}));

// Mock @dnd-kit/core để có thể kích hoạt onDragEnd trực tiếp trong jsdom
vi.mock("@dnd-kit/core", async () => {
  const actual = await vi.importActual<typeof import("@dnd-kit/core")>(
    "@dnd-kit/core"
  );
  return {
    ...actual,
    DndContext: ({
      children,
      onDragEnd,
    }: {
      children: React.ReactNode;
      onDragEnd?: (event: unknown) => void;
    }) => (
      <div>
        <button
          type="button"
          data-testid="simulate-move-to-done"
          onClick={() =>
            onDragEnd?.({
              active: { id: "task-mine" },
              over: { id: "column:DONE" },
            })
          }
        >
          Simulate Move
        </button>
        {children}
      </div>
    ),
  };
});

const renderBoardTab = (
  myProjectRole = "MEMBER",
  initialTaskId?: string | null,
  onTaskClose?: () => void
) => {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <ProjectBoardTab
        projectId="proj-1"
        myProjectRole={myProjectRole}
        organizationId="org-1"
        initialTaskId={initialTaskId}
        onTaskClose={onTaskClose}
      />
    </QueryClientProvider>
  );
};

describe("ProjectBoardTab DnD & Rollback", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockAuthState.user = { id: "user-member", displayName: "Member User" };

    vi.mocked(organizationApi.getById).mockResolvedValue({
      id: "org-1",
      name: "Org 1",
      myRole: "MEMBER",
    });

    vi.mocked(userApi.lookupUsers).mockResolvedValue([
      { id: "user-member", displayName: "Member User" },
      { id: "user-other", displayName: "Other User" },
    ]);

    vi.mocked(taskApi.getBoard).mockResolvedValue({
      columns: [
        {
          code: "TODO",
          name: "Cần làm",
          position: 0,
          isDone: false,
          truncated: false,
          tasks: [],
        },
        {
          code: "IN_PROGRESS",
          name: "Đang thực hiện",
          position: 1,
          isDone: false,
          truncated: false,
          tasks: [],
        },
        {
          code: "REVIEW",
          name: "Đang duyệt",
          position: 2,
          isDone: false,
          truncated: false,
          tasks: [
            {
              id: "task-mine",
              title: "Task của tôi",
              priority: "HIGH",
              dueDate: null,
              assigneeIds: ["user-member"],
              version: 3,
            },
            {
              id: "task-other",
              title: "Task người khác",
              priority: "LOW",
              dueDate: null,
              assigneeIds: ["user-other"],
              version: 1,
            },
          ],
        },
        {
          code: "DONE",
          name: "Hoàn thành",
          position: 3,
          isDone: true,
          truncated: false,
          tasks: [],
        },
      ],
    });
  });

  it("opens a task detail selected from a notification and calls close handler", async () => {
    const onTaskClose = vi.fn();
    renderBoardTab("MEMBER", "task-from-notification", onTaskClose);

    expect(
      await screen.findByRole("dialog", { name: "Task detail task-from-notification" })
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Đóng task" }));
    expect(onTaskClose).toHaveBeenCalledOnce();
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("Member chỉ được bật kéo với task được giao cho mình; PM kéo được mọi task", async () => {
    const { unmount } = renderBoardTab("MEMBER");

    const myTaskEl = await screen.findByTestId("board-task-task-mine");
    const otherTaskEl = screen.getByTestId("board-task-task-other");

    expect(myTaskEl).toHaveAttribute("data-draggable", "true");
    expect(otherTaskEl).toHaveAttribute("data-draggable", "false");

    unmount();

    renderBoardTab("PROJECT_MANAGER");
    expect(await screen.findByTestId("board-task-task-mine")).toHaveAttribute(
      "data-draggable",
      "true"
    );
    expect(screen.getByTestId("board-task-task-other")).toHaveAttribute(
      "data-draggable",
      "true"
    );
  });

  it("cập nhật lạc quan và hoàn tác (rollback) khi API trả về 403 không có quyền chuyển sang DONE", async () => {
    let rejectMove!: (err: unknown) => void;
    vi.mocked(taskApi.moveTask).mockImplementationOnce(
      () =>
        new Promise((_resolve, reject) => {
          rejectMove = reject;
        })
    );

    renderBoardTab("MEMBER");
    await screen.findByTestId("board-task-task-mine");

    const reviewCol = screen.getByRole("region", { name: "Cột Đang duyệt" });
    const doneCol = screen.getByRole("region", { name: "Cột Hoàn thành" });
    expect(within(reviewCol).getByText("Task của tôi")).toBeInTheDocument();
    expect(
      screen.getByTestId("board-task-task-mine").firstElementChild?.className
    ).toContain("border-l-amber-500");

    // Kéo thả: optimistic update chuyển ngay sang cột Hoàn thành
    fireEvent.click(screen.getByTestId("simulate-move-to-done"));

    await waitFor(() => {
      expect(within(doneCol).getByText("Task của tôi")).toBeInTheDocument();
      expect(
        screen.getByTestId("board-task-task-mine").firstElementChild?.className
      ).toContain("border-l-emerald-500");
    });
    expect(taskApi.moveTask).toHaveBeenCalledWith("task-mine", {
      status: "DONE",
      beforeTaskId: null,
      afterTaskId: null,
      version: 3,
    });

    // API lỗi 403 -> rollback về cột Đang duyệt & hiện thông báo
    rejectMove({ status: 403, message: "Forbidden" });

    expect(
      await screen.findByText(/không có quyền thực hiện thao tác này/i)
    ).toBeInTheDocument();
    expect(within(reviewCol).getByText("Task của tôi")).toBeInTheDocument();
    expect(
      screen.getByTestId("board-task-task-mine").firstElementChild?.className
    ).toContain("border-l-amber-500");
    expect(within(doneCol).queryByText("Task của tôi")).not.toBeInTheDocument();
  });

  it("hoàn tác (rollback) và tải lại board khi API trả về 409 conflict", async () => {
    vi.mocked(taskApi.moveTask).mockRejectedValueOnce({
      status: 409,
      message: "Version conflict",
    });

    renderBoardTab("PROJECT_MANAGER");
    await screen.findByTestId("board-task-task-mine");
    expect(taskApi.getBoard).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByTestId("simulate-move-to-done"));

    expect(
      await screen.findByText(/Dữ liệu đã thay đổi bởi người khác/i)
    ).toBeInTheDocument();

    // Phải tải lại board sau 409
    await waitFor(() => {
      expect(taskApi.getBoard).toHaveBeenCalledTimes(2);
    });
    const reviewCol = screen.getByRole("region", { name: "Cột Đang duyệt" });
    expect(within(reviewCol).getByText("Task của tôi")).toBeInTheDocument();
  });
});
