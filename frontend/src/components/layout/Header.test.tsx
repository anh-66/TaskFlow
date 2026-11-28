import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";
import { Header } from "./Header";
import { useAuthStore } from "../../store/auth";
import type { AuthState } from "../../store/auth";
import { organizationApi } from "../../api/organization";
import { notificationApi } from "../../api/notifications";
import { projectApi } from "../../api/project";

const mockLogout = vi.fn();
vi.mock("../../hooks/useAuth", () => ({
  useAuth: () => ({
    logout: mockLogout,
  }),
}));

vi.mock("../../store/auth", () => ({
  useAuthStore: vi.fn(),
}));

vi.mock("../../api/organization", () => ({
  organizationApi: {
    getById: vi.fn(),
    listReceivedInvitations: vi.fn(),
    acceptReceivedInvitation: vi.fn(),
    rejectReceivedInvitation: vi.fn(),
  },
}));

vi.mock("../../api/notifications", () => ({
  notificationApi: {
    list: vi.fn(),
    markAsRead: vi.fn(),
  },
}));

vi.mock("../../api/project", () => ({
  projectApi: {
    getById: vi.fn(),
  },
}));

const renderHeader = (onToggleSidebar = vi.fn()) => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <MemoryRouter>
      <QueryClientProvider client={queryClient}>
        <Header onToggleSidebar={onToggleSidebar} />
      </QueryClientProvider>
    </MemoryRouter>
  );
};

describe("Header", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(useAuthStore).mockReturnValue({
      user: {
        id: "u1",
        email: "user@taskflow.dev",
        displayName: "Trần Thị B",
      },
    } as AuthState);
    vi.mocked(organizationApi.listReceivedInvitations).mockResolvedValue([]);
    vi.mocked(notificationApi.list).mockResolvedValue([]);
  });

  it("hiển thị tên người dùng và avatar chữ cái đầu", () => {
    renderHeader();

    expect(screen.getByText("Trần Thị B")).toBeInTheDocument();
    expect(screen.getByText("T")).toBeInTheDocument();
  });

  it("mở menu khi click user và hiển thị nút Hồ sơ, Đăng xuất", () => {
    renderHeader();

    // Mở dropdown
    const userBtn = screen.getByRole("button", { name: /Trần Thị B/i });
    fireEvent.click(userBtn);

    expect(screen.getByText("Hồ sơ")).toBeInTheDocument();
    expect(screen.getByText("Đăng xuất")).toBeInTheDocument();
  });

  it("gọi logout khi bấm Đăng xuất", async () => {
    renderHeader();

    const userBtn = screen.getByRole("button", { name: /Trần Thị B/i });
    fireEvent.click(userBtn);

    const logoutBtn = screen.getByText("Đăng xuất");
    fireEvent.click(logoutBtn);

    expect(mockLogout).toHaveBeenCalledTimes(1);
  });

  it("gọi onToggleSidebar khi bấm menu mobile", () => {
    const toggleSpy = vi.fn();
    renderHeader(toggleSpy);

    const menuBtn = screen.getByLabelText("Mở danh mục");
    fireEvent.click(menuBtn);

    expect(toggleSpy).toHaveBeenCalledTimes(1);
  });

  it("hiển thị lời mời đến email tài khoản trong chuông thông báo", async () => {
    vi.mocked(organizationApi.listReceivedInvitations).mockResolvedValueOnce([
      {
        id: "inv-1",
        organizationId: "org-1",
        organizationName: "TaskFlow Team",
        email: "user@taskflow.dev",
        role: "MEMBER",
        expiresAt: "2026-12-01T00:00:00",
        createdAt: "2026-11-28T00:00:00",
      },
    ]);

    renderHeader();
    fireEvent.click(await screen.findByRole("button", { name: /Thông báo/ }));

    expect(await screen.findByText(/TaskFlow Team/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Chấp nhận" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Từ chối" })).toBeInTheDocument();
  });

  it("cho phép chấp nhận lời mời trong chuông thông báo", async () => {
    vi.mocked(organizationApi.listReceivedInvitations).mockResolvedValueOnce([
      {
        id: "inv-1",
        organizationId: "org-1",
        organizationName: "TaskFlow Team",
        email: "user@taskflow.dev",
        role: "MEMBER",
        expiresAt: "2026-12-01T00:00:00",
        createdAt: "2026-11-28T00:00:00",
      },
    ]);
    vi.mocked(organizationApi.acceptReceivedInvitation).mockResolvedValueOnce({
      id: "member-1",
      organizationId: "org-1",
      userId: "u1",
      role: "MEMBER",
      status: "ACTIVE",
    });

    renderHeader();
    fireEvent.click(await screen.findByRole("button", { name: /Thông báo/ }));
    fireEvent.click(await screen.findByRole("button", { name: "Chấp nhận" }));

    await waitFor(() => {
      expect(organizationApi.acceptReceivedInvitation).toHaveBeenCalledWith("inv-1");
    });
  });

  it("hiển thị thông báo giao task kèm tên dự án và tổ chức", async () => {
    vi.mocked(notificationApi.list).mockResolvedValueOnce([
      {
        id: "notification-1",
        type: "TASK_ASSIGNED",
        taskId: "task-1",
        taskName: "Hoàn thiện đăng nhập",
        projectId: "project-1",
        organizationId: "org-1",
        createdAt: "2026-11-28T00:00:00",
        readAt: null,
      },
    ]);
    vi.mocked(projectApi.getById).mockResolvedValue({
      id: "project-1",
      name: "Website",
    });
    vi.mocked(organizationApi.getById).mockResolvedValue({
      id: "org-1",
      name: "TaskFlow Team",
    });

    renderHeader();
    fireEvent.click(await screen.findByRole("button", { name: /Thông báo/ }));

    expect(await screen.findByText(/Hoàn thiện đăng nhập/)).toBeInTheDocument();
    expect(await screen.findByText(/Website/)).toBeInTheDocument();
    expect(await screen.findByText(/TaskFlow Team/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Đánh dấu đã đọc" })).toBeInTheDocument();
  });

  it("hiển thị lỗi API lời mời và cho phép tải lại", async () => {
    vi.mocked(organizationApi.listReceivedInvitations)
      .mockRejectedValueOnce(new Error("Service unavailable"))
      .mockResolvedValueOnce([]);

    renderHeader();
    fireEvent.click(await screen.findByRole("button", { name: /Thông báo/ }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Service unavailable");
    fireEvent.click(screen.getByRole("button", { name: "Thử tải lại" }));

    await waitFor(() => {
      expect(organizationApi.listReceivedInvitations).toHaveBeenCalledTimes(2);
    });
  });
});
