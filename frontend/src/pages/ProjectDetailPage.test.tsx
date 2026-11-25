import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { ProjectDetailPage } from "./ProjectDetailPage";
import { projectApi } from "../api/project";
import { organizationApi } from "../api/organization";
import { userApi } from "../api/user";

const mockAuthState = {
  user: { id: "user-pm", displayName: "PM User" },
};

vi.mock("../store/auth", () => ({
  useAuthStore: (selector?: (state: typeof mockAuthState) => unknown) => {
    return selector ? selector(mockAuthState) : mockAuthState;
  },
}));

vi.mock("../api/project", () => ({
  projectApi: {
    getById: vi.fn(),
    listMembers: vi.fn(),
    addMember: vi.fn(),
    updateMemberRole: vi.fn(),
    removeMember: vi.fn(),
  },
}));

vi.mock("../api/organization", () => ({
  organizationApi: {
    getById: vi.fn(),
    listMembers: vi.fn(),
  },
}));

vi.mock("../api/user", () => ({
  userApi: {
    lookupUsers: vi.fn(),
  },
}));

const renderProjectDetail = (initialEntry = "/projects/proj-1") => {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <QueryClientProvider client={queryClient}>
        <Routes>
          <Route path="/projects/:projectId" element={<ProjectDetailPage />} />
          <Route
            path="/orgs/:orgId/projects/:projectId"
            element={<ProjectDetailPage />}
          />
        </Routes>
      </QueryClientProvider>
    </MemoryRouter>
  );
};

describe("ProjectDetailPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockAuthState.user = { id: "user-pm", displayName: "PM User" };

    vi.mocked(projectApi.getById).mockResolvedValue({
      id: "proj-1",
      organizationId: "org-1",
      name: "Dự án Alpha",
      description: "Mô tả dự án Alpha",
      priority: "HIGH",
      status: "ACTIVE",
      myProjectRole: "PROJECT_MANAGER",
      startDate: "2026-01-01",
      endDate: "2026-12-31",
      createdBy: "user-pm",
    });

    vi.mocked(organizationApi.getById).mockResolvedValue({
      id: "org-1",
      name: "Tổ chức Demo",
      myRole: "MEMBER",
    });

    vi.mocked(projectApi.listMembers).mockResolvedValue([
      {
        userId: "user-pm",
        role: "PROJECT_MANAGER",
        status: "ACTIVE",
        joinedAt: "2026-01-02T00:00:00",
      },
      {
        userId: "user-member",
        role: "MEMBER",
        status: "ACTIVE",
        joinedAt: "2026-01-05T00:00:00",
      },
    ]);

    vi.mocked(organizationApi.listMembers).mockResolvedValue({
      content: [
        { userId: "user-pm", role: "ADMIN", status: "ACTIVE" },
        { userId: "user-member", role: "MEMBER", status: "ACTIVE" },
        { userId: "user-candidate", role: "MEMBER", status: "ACTIVE" },
      ],
      page: 0,
      size: 100,
      totalElements: 3,
      totalPages: 1,
    });

    vi.mocked(userApi.lookupUsers).mockResolvedValue([
      { id: "user-pm", displayName: "Nguyễn Quản Lý" },
      { id: "user-member", displayName: "Trần Thành Viên" },
      { id: "user-candidate", displayName: "Lê Ứng Viên" },
    ]);
  });

  it("mặc định hiển thị tab Board và chuyển được sang tab Thành viên, Thông tin", async () => {
    renderProjectDetail();

    expect(
      await screen.findByRole("heading", { name: "Dự án Alpha" })
    ).toBeInTheDocument();

    const boardTab = screen.getByRole("tab", { name: "Board" });
    const membersTab = screen.getByRole("tab", { name: "Thành viên" });
    const infoTab = screen.getByRole("tab", { name: "Thông tin" });

    expect(boardTab).toHaveAttribute("aria-selected", "true");
    expect(
      screen.getByText(/Bảng công việc \(Kanban Board\)/i)
    ).toBeInTheDocument();

    fireEvent.click(infoTab);
    expect(infoTab).toHaveAttribute("aria-selected", "true");
    expect(screen.getByText("Thông tin chi tiết dự án")).toBeInTheDocument();

    fireEvent.click(membersTab);
    expect(membersTab).toHaveAttribute("aria-selected", "true");
    expect(await screen.findByText("Nguyễn Quản Lý")).toBeInTheDocument();
    expect(screen.getByText("Trần Thành Viên")).toBeInTheDocument();
  });

  it("ẩn nút quản lý thành viên khi user chỉ là MEMBER thường", async () => {
    mockAuthState.user = { id: "user-member", displayName: "Member User" };
    vi.mocked(projectApi.getById).mockResolvedValue({
      id: "proj-1",
      organizationId: "org-1",
      name: "Dự án Alpha",
      myProjectRole: "MEMBER",
    });

    renderProjectDetail("/projects/proj-1?tab=members");

    expect(await screen.findByText("Trần Thành Viên")).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: /Thêm thành viên/i })
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Xóa" })
    ).not.toBeInTheDocument();
    expect(screen.getByText(/Chế độ xem/i)).toBeInTheDocument();
  });

  it("cho phép PM thêm thành viên từ danh sách Organization và xử lý lỗi 409", async () => {
    vi.mocked(projectApi.addMember).mockRejectedValueOnce({
      status: 409,
      message: "Người dùng đã là thành viên của dự án",
    });

    renderProjectDetail("/projects/proj-1?tab=members");

    const addButton = await screen.findByRole("button", {
      name: /Thêm thành viên/i,
    });
    fireEvent.click(addButton);

    const userSelect = await screen.findByLabelText(/Thành viên tổ chức/i);
    await waitFor(() => {
      expect(screen.getByText(/Lê Ứng Viên/)).toBeInTheDocument();
    });

    fireEvent.change(userSelect, { target: { value: "user-candidate" } });
    fireEvent.click(
      screen.getAllByRole("button", { name: /Thêm thành viên/i }).at(-1)!
    );

    expect(
      await screen.findByText("Người dùng đã là thành viên của dự án")
    ).toBeInTheDocument();

    // Thử lại thành công
    vi.mocked(projectApi.addMember).mockResolvedValueOnce({
      userId: "user-candidate",
      role: "MEMBER",
      status: "ACTIVE",
    });

    fireEvent.click(
      screen.getAllByRole("button", { name: /Thêm thành viên/i }).at(-1)!
    );

    await waitFor(() => {
      expect(projectApi.addMember).toHaveBeenLastCalledWith("proj-1", {
        userId: "user-candidate",
        role: "MEMBER",
      });
    });
    expect(
      await screen.findByText("Đã thêm thành viên vào dự án thành công.")
    ).toBeInTheDocument();
  });

  it("xử lý lỗi 422 khi xóa hoặc hạ quyền PM cuối cùng", async () => {
    vi.mocked(projectApi.updateMemberRole).mockRejectedValueOnce({
      status: 422,
      message: "Không thể hạ quyền PM cuối cùng của dự án",
    });
    vi.mocked(projectApi.removeMember).mockRejectedValueOnce({
      status: 422,
      message: "Không thể xóa PM cuối cùng khỏi dự án",
    });

    renderProjectDetail("/projects/proj-1?tab=members");

    const pmRoleSelect = await screen.findByLabelText(
      "Vai trò của Nguyễn Quản Lý"
    );
    fireEvent.change(pmRoleSelect, { target: { value: "MEMBER" } });

    expect(
      await screen.findByText("Không thể hạ quyền PM cuối cùng của dự án")
    ).toBeInTheDocument();

    const deleteButtons = screen.getAllByRole("button", { name: "Xóa" });
    fireEvent.click(deleteButtons[0]);

    const confirmBtn = await screen.findByRole("button", {
      name: "Xóa thành viên",
    });
    fireEvent.click(confirmBtn);

    expect(
      await screen.findByText("Không thể xóa PM cuối cùng khỏi dự án")
    ).toBeInTheDocument();
  });

  it("xử lý lỗi 409 khi xóa thành viên bị xung đột dữ liệu", async () => {
    vi.mocked(projectApi.removeMember).mockRejectedValueOnce({
      status: 409,
      message: "Xung đột phiên bản thành viên",
    });

    renderProjectDetail("/projects/proj-1?tab=members");

    const deleteButtons = await screen.findAllByRole("button", { name: "Xóa" });
    fireEvent.click(deleteButtons[1]);

    const confirmBtn = await screen.findByRole("button", {
      name: "Xóa thành viên",
    });
    fireEvent.click(confirmBtn);

    expect(
      await screen.findByText("Xung đột phiên bản thành viên")
    ).toBeInTheDocument();
  });
});
