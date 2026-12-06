import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, useLocation } from "react-router-dom";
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

vi.mock("../../hooks/useUserNames", () => ({
  useUserNames: () => ({
    getName: (userId?: string | null) =>
      userId === "sender-1" ? "Nguyễn Văn An" : userId ?? "Chưa xác định",
  }),
}));

vi.mock("../chat/DirectChatDialog", () => ({
  DirectChatDialog: ({
    otherUserId,
    otherUserName,
    onClose,
  }: {
    otherUserId: string;
    otherUserName: string;
    onClose: () => void;
  }) => (
    <div role="dialog" aria-label={`Chat with ${otherUserName}`}>
      <span>{otherUserId}</span>
      <button type="button" onClick={onClose}>Đóng chat</button>
    </div>
  ),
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
        <CurrentLocation />
      </QueryClientProvider>
    </MemoryRouter>
  );
};

const CurrentLocation = () => {
  const { pathname, search } = useLocation();
  return <span data-testid="current-location">{pathname}{search}</span>;
};

describe("Header", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.removeItem("taskflow_theme_preference");
    document.documentElement.classList.remove("dark");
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

  it("chuyển theme tối và ghi nhớ lựa chọn", () => {
    renderHeader();

    fireEvent.click(screen.getByRole("button", { name: "Chuyển sang chế độ tối" }));

    expect(document.documentElement).toHaveClass("dark");
    expect(localStorage.getItem("taskflow_theme_preference")).toBe("dark");
    expect(screen.getByRole("button", { name: "Chuyển sang chế độ sáng" })).toHaveAttribute(
      "aria-pressed",
      "true"
    );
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
    expect(screen.getByRole("button", { name: "Xem task" })).toBeInTheDocument();
  });

  it("opens a conversation from a direct-message notification", async () => {
    vi.mocked(notificationApi.list).mockResolvedValueOnce([
      {
        id: "message-notification-1",
        type: "DIRECT_MESSAGE",
        createdAt: "2026-11-28T00:00:00",
        senderUserId: "sender-1",
        conversationId: "conversation-1",
        readAt: null,
      },
    ]);

    renderHeader();
    fireEvent.click(await screen.findByRole("button", { name: /Thông báo/ }));
    fireEvent.click(await screen.findByRole("button", { name: "Xem tin nhắn" }));

    expect(await screen.findByRole("dialog", { name: "Chat with Nguyễn Văn An" }))
      .toBeInTheDocument();
    expect(screen.getByText("sender-1")).toBeInTheDocument();
    await waitFor(() => {
      expect(vi.mocked(notificationApi.markAsRead).mock.calls[0]?.[0]).toBe(
        "message-notification-1"
      );
    });
  });

  it("navigates to the notified task in its project", async () => {
    vi.mocked(notificationApi.list).mockResolvedValueOnce([
      {
        id: "task-notification-1",
        type: "TASK_ASSIGNED",
        taskId: "task-1",
        taskName: "Hoàn thiện đăng nhập",
        projectId: "project-1",
        organizationId: "org-1",
        createdAt: "2026-11-28T00:00:00",
        readAt: null,
      },
    ]);

    renderHeader();
    fireEvent.click(await screen.findByRole("button", { name: /Thông báo/ }));
    fireEvent.click(await screen.findByRole("button", { name: "Xem task" }));

    expect(screen.getByTestId("current-location")).toHaveTextContent(
      "/projects/project-1?taskId=task-1"
    );
    await waitFor(() => {
      expect(vi.mocked(notificationApi.markAsRead).mock.calls[0]?.[0]).toBe(
        "task-notification-1"
      );
    });
  });

  it("hiển thị thông báo tin nhắn với tên người gửi", async () => {
    vi.mocked(notificationApi.list).mockResolvedValueOnce([
      {
        id: "message-notification-1",
        type: "DIRECT_MESSAGE",
        createdAt: "2026-11-28T00:00:00",
        senderUserId: "sender-1",
        conversationId: "conversation-1",
        readAt: null,
      },
    ]);

    renderHeader();
    fireEvent.click(await screen.findByRole("button", { name: /Thông báo/ }));

    expect(await screen.findByText("Nguyễn Văn An")).toBeInTheDocument();
    expect(
      screen.getByText((_, element) =>
        element?.tagName === "P" &&
        element.textContent === "Có tin nhắn từ Nguyễn Văn An"
      )
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Xem tin nhắn" })).toBeInTheDocument();
    expect(projectApi.getById).not.toHaveBeenCalled();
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
