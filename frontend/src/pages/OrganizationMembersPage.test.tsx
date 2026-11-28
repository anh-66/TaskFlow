import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { OrganizationMembersPage } from "./OrganizationMembersPage";
import { organizationApi } from "../api/organization";
import { userApi } from "../api/user";

vi.mock("../store/auth", () => ({
  useAuthStore: (selector?: (state: any) => any) => {
    const state = {
      user: { id: "user-owner", displayName: "Owner User" },
    };
    return selector ? selector(state) : state;
  },
}));

vi.mock("../api/organization", () => ({
  organizationApi: {
    getById: vi.fn(),
    listMembers: vi.fn(),
    updateMemberRole: vi.fn(),
    removeMember: vi.fn(),
    listInvitations: vi.fn(),
    revokeInvitation: vi.fn(),
  },
}));

vi.mock("../api/user", () => ({
  userApi: {
    lookupUsers: vi.fn(),
  },
}));

const createWrapper = (initialEntry = "/orgs/org-123/members") => {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  return ({ children }: { children: React.ReactNode }) => (
    <MemoryRouter initialEntries={[initialEntry]}>
      <QueryClientProvider client={queryClient}>
        <Routes>
          <Route path="/orgs/:orgId/members" element={children} />
        </Routes>
      </QueryClientProvider>
    </MemoryRouter>
  );
};

describe("OrganizationMembersPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();

    vi.mocked(organizationApi.getById).mockResolvedValue({
      id: "org-123",
      name: "Tổ chức Demo",
      myRole: "ORGANIZATION_OWNER",
    });

    vi.mocked(userApi.lookupUsers).mockResolvedValue([
      { id: "user-owner", displayName: "Nguyễn Chủ Sở Hữu" },
      { id: "user-member", displayName: "Trần Nhân Viên" },
    ]);

    vi.mocked(organizationApi.listMembers).mockResolvedValue({
      content: [
        {
          userId: "user-owner",
          role: "ORGANIZATION_OWNER",
          status: "ACTIVE",
        },
        {
          userId: "user-member",
          role: "MEMBER",
          status: "ACTIVE",
        },
      ],
      page: 0,
      size: 50,
      totalElements: 2,
      totalPages: 1,
    });

    vi.mocked(organizationApi.listInvitations).mockResolvedValue({
      content: [
        {
          id: "inv-99",
          email: "pending@example.com",
          role: "MEMBER",
          status: "PENDING",
          expiresAt: "2026-12-31T00:00:00",
        },
      ],
      totalElements: 1,
      totalPages: 1,
      size: 50,
      number: 0,
    });
  });

  it("hiển thị danh sách thành viên và tra cứu tên thành công", async () => {
    render(<OrganizationMembersPage />, { wrapper: createWrapper() });

    expect(await screen.findByText("Nguyễn Chủ Sở Hữu")).toBeInTheDocument();
    expect(screen.getByText("Trần Nhân Viên")).toBeInTheDocument();
    expect(screen.getByText("pending@example.com")).toBeInTheDocument();
  });

  it("cho phép Owner đổi vai trò thành viên", async () => {
    vi.mocked(organizationApi.updateMemberRole).mockResolvedValueOnce();

    render(<OrganizationMembersPage />, { wrapper: createWrapper() });

    // Tìm select box của thành viên Trần Nhân Viên (không phải owner hiện tại)
    const selects = await screen.findAllByRole("combobox");
    expect(selects.length).toBeGreaterThan(0);

    fireEvent.change(selects[0], { target: { value: "OWNER" } });

    await waitFor(() => {
      expect(organizationApi.updateMemberRole).toHaveBeenCalledWith(
        "org-123",
        "user-member",
        { role: "OWNER" }
      );
    });
  });

  it("cho phép Owner mở dialog xác nhận xóa thành viên và gọi removeMember", async () => {
    vi.mocked(organizationApi.removeMember).mockResolvedValueOnce();

    render(<OrganizationMembersPage />, { wrapper: createWrapper() });

    const removeBtn = await screen.findByText("Xóa khỏi tổ chức");
    fireEvent.click(removeBtn);

    // Mở ConfirmDialog
    expect(screen.getByText(/Bạn có chắc chắn muốn xóa thành viên/i)).toBeInTheDocument();

    const confirmBtn = screen.getByRole("button", { name: "Xóa thành viên" });
    fireEvent.click(confirmBtn);

    await waitFor(() => {
      expect(organizationApi.removeMember).toHaveBeenCalledWith(
        "org-123",
        "user-member"
      );
    });
  });

  it("cho phép Owner thu hồi lời mời đang chờ", async () => {
    vi.mocked(organizationApi.revokeInvitation).mockResolvedValueOnce();

    render(<OrganizationMembersPage />, { wrapper: createWrapper() });

    const revokeBtn = await screen.findByRole("button", { name: "Thu hồi" });
    fireEvent.click(revokeBtn);

    await waitFor(() => {
      expect(organizationApi.revokeInvitation).toHaveBeenCalledWith(
        "org-123",
        "inv-99"
      );
    });
  });
});
