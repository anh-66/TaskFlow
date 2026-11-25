import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { InvitationPage } from "./InvitationPage";
import { organizationApi } from "../api/organization";

const mockNavigate = vi.fn();
vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom");
  return {
    ...actual,
    useNavigate: () => mockNavigate,
  };
});

vi.mock("../store/auth", () => ({
  useAuthStore: (selector?: (state: any) => any) => {
    const state = {
      user: {
        id: "u-recipient",
        displayName: "Recipient User",
        email: "invited@taskflow.dev",
      },
    };
    return selector ? selector(state) : state;
  },
}));

vi.mock("../api/organization", () => ({
  organizationApi: {
    acceptInvitation: vi.fn(),
    rejectInvitation: vi.fn(),
  },
}));

const createWrapper = (token = "valid-token-123") => {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  return ({ children }: { children: React.ReactNode }) => (
    <MemoryRouter initialEntries={[`/invitations/${token}`]}>
      <QueryClientProvider client={queryClient}>
        <Routes>
          <Route path="/invitations/:token" element={children} />
        </Routes>
      </QueryClientProvider>
    </MemoryRouter>
  );
};

describe("InvitationPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it("hiển thị thông tin lời mời và hai nút Chấp nhận, Từ chối", () => {
    render(<InvitationPage />, { wrapper: createWrapper() });

    expect(screen.getByText("Lời mời tham gia Tổ chức")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Chấp nhận" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Từ chối" })).toBeInTheDocument();
    expect(screen.getByText(/invited@taskflow.dev/)).toBeInTheDocument();
  });

  it("chấp nhận lời mời thành công -> lưu orgId và chuyển trang", async () => {
    vi.mocked(organizationApi.acceptInvitation).mockResolvedValueOnce({
      id: "mem-1",
      organizationId: "org-success-999",
      userId: "u-recipient",
      role: "MEMBER",
      status: "ACTIVE",
    });

    render(<InvitationPage />, { wrapper: createWrapper("token-abc") });

    const acceptBtn = screen.getByRole("button", { name: "Chấp nhận" });
    fireEvent.click(acceptBtn);

    await waitFor(() => {
      expect(organizationApi.acceptInvitation).toHaveBeenCalledWith("token-abc");
      expect(
        screen.getByText(/Bạn đã tham gia tổ chức thành công/)
      ).toBeInTheDocument();
      expect(localStorage.getItem("taskflow_selected_org_id")).toBe(
        "org-success-999"
      );
    });
  });

  it("từ chối lời mời thành công -> hiển thị thông báo đã từ chối", async () => {
    vi.mocked(organizationApi.rejectInvitation).mockResolvedValueOnce();

    render(<InvitationPage />, { wrapper: createWrapper("token-xyz") });

    const rejectBtn = screen.getByRole("button", { name: "Từ chối" });
    fireEvent.click(rejectBtn);

    await waitFor(() => {
      expect(organizationApi.rejectInvitation).toHaveBeenCalledWith("token-xyz");
      expect(
        screen.getByText("Bạn đã từ chối lời mời tham gia tổ chức này.")
      ).toBeInTheDocument();
      expect(
        screen.getByRole("link", { name: /Về trang tổ chức của tôi/i })
      ).toBeInTheDocument();
    });
  });

  it("xử lý lỗi 403: sai người nhận -> yêu cầu đăng nhập đúng email", async () => {
    const error403 = {
      isAxiosError: true,
      response: {
        status: 403,
        data: {
          message: "This invitation was not sent to your email address",
        },
      },
    };
    vi.mocked(organizationApi.acceptInvitation).mockRejectedValueOnce(error403);

    render(<InvitationPage />, { wrapper: createWrapper("token-wrong") });

    const acceptBtn = screen.getByRole("button", { name: "Chấp nhận" });
    fireEvent.click(acceptBtn);

    await waitFor(() => {
      expect(
        screen.getByText(
          /Lời mời này được gửi đến một địa chỉ email khác. Vui lòng đăng nhập đúng tài khoản email được mời để tiếp tục./i
        )
      ).toBeInTheDocument();
      expect(
        screen.getByRole("link", {
          name: /Đăng xuất và đăng nhập đúng email/i,
        })
      ).toBeInTheDocument();
    });
  });

  it("xử lý lỗi 422: lời mời hết hạn hoặc đã dùng", async () => {
    const error422 = {
      isAxiosError: true,
      response: {
        status: 422,
        data: {
          message: "This invitation has expired",
        },
      },
    };
    vi.mocked(organizationApi.acceptInvitation).mockRejectedValueOnce(error422);

    render(<InvitationPage />, { wrapper: createWrapper("token-expired") });

    const acceptBtn = screen.getByRole("button", { name: "Chấp nhận" });
    fireEvent.click(acceptBtn);

    await waitFor(() => {
      expect(
        screen.getByText(
          /Lời mời không hợp lệ, đã hết hạn hoặc đã được sử dụng trước đó./i
        )
      ).toBeInTheDocument();
    });
  });

  it("xử lý lỗi 409: đã là thành viên của tổ chức", async () => {
    const error409 = {
      isAxiosError: true,
      response: {
        status: 409,
        data: {
          message: "You are already a member of this organization",
        },
      },
    };
    vi.mocked(organizationApi.acceptInvitation).mockRejectedValueOnce(error409);

    render(<InvitationPage />, { wrapper: createWrapper("token-conflict") });

    const acceptBtn = screen.getByRole("button", { name: "Chấp nhận" });
    fireEvent.click(acceptBtn);

    await waitFor(() => {
      expect(
        screen.getByText(/Bạn hiện đã là thành viên của tổ chức này rồi./i)
      ).toBeInTheDocument();
    });
  });
});
