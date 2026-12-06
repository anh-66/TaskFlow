import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import { adminUserApi, type AdminUser, type AdminUserDetails } from "../../api/admin";
import { useAuthStore } from "../../store/auth";
import AdminUsersPage from "./AdminUsersPage";

vi.mock("../../api/admin", () => ({
  adminUserApi: {
    listUsers: vi.fn(),
    getUser: vi.fn(),
    lockUser: vi.fn(),
    unlockUser: vi.fn(),
  },
}));

const activeUser: AdminUser = {
  id: "user-1",
  email: "member@example.com",
  displayName: "Member One",
  status: "ACTIVE",
  platformRole: "USER",
  createdAt: "2026-06-01T10:00:00",
  lastLoginAt: "2026-06-05T10:00:00",
};

const details: AdminUserDetails = {
  ...activeUser,
  lockedAt: null,
  lockedReason: null,
  activeRefreshTokenCount: 2,
};

function renderPage(initialEntry = "/admin/users") {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path="/admin/users" element={<AdminUsersPage />} />
        </Routes>
        <CurrentSearch />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

function CurrentSearch() {
  const location = useLocation();
  return <output data-testid="search">{location.search}</output>;
}

beforeEach(() => {
  vi.clearAllMocks();
  useAuthStore.setState({
    user: { id: "admin-1", displayName: "Admin", platformRole: "SYSTEM_ADMIN" },
  });
  vi.mocked(adminUserApi.listUsers).mockResolvedValue({
    content: [activeUser],
    number: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  });
  vi.mocked(adminUserApi.getUser).mockResolvedValue(details);
  vi.mocked(adminUserApi.lockUser).mockResolvedValue({ id: activeUser.id, status: "LOCKED" });
  vi.mocked(adminUserApi.unlockUser).mockResolvedValue({ id: activeUser.id, status: "ACTIVE" });
});

afterEach(() => {
  act(() => useAuthStore.setState({ user: null }));
});

describe("AdminUsersPage", () => {
  it("applies URL filters and pagination parameters to the API", async () => {
    vi.mocked(adminUserApi.listUsers).mockResolvedValue({
      content: [],
      number: 1,
      size: 50,
      totalElements: 70,
      totalPages: 2,
    });

    renderPage("/admin/users?q=member&status=LOCKED&platformRole=USER&page=1&size=50&sort=email");

    expect(await screen.findByText("Không tìm thấy người dùng phù hợp.")).toBeInTheDocument();
    expect(adminUserApi.listUsers).toHaveBeenCalledWith({
      q: "member",
      status: "LOCKED",
      platformRole: "USER",
      page: 1,
      size: 50,
      sort: "email",
      createdFrom: undefined,
      createdTo: undefined,
    });
    expect(screen.getByRole("combobox", { name: /Trạng thái/ })).toHaveValue("LOCKED");

    fireEvent.click(screen.getByRole("button", { name: "Trước" }));
    await waitFor(() => expect(screen.getByTestId("search")).toHaveTextContent("page=0"));
  });

  it("locks a user after a reason is entered and refreshes the account data", async () => {
    renderPage();
    fireEvent.click(await screen.findByRole("button", { name: /member@example.com/ }));
    expect(await screen.findByRole("dialog", { name: "Chi tiết người dùng" })).toBeInTheDocument();
    expect(await screen.findByText("Refresh token còn hiệu lực")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Khóa tài khoản" }));
    fireEvent.change(screen.getByLabelText(/Lý do/), { target: { value: "Policy violation" } });
    fireEvent.click(screen.getByRole("button", { name: "Xác nhận khóa" }));

    await waitFor(() => {
      expect(adminUserApi.lockUser).toHaveBeenCalledWith("user-1", "Policy violation");
    });
    await waitFor(() => {
      expect(screen.queryByRole("dialog", { name: "Khóa tài khoản" })).not.toBeInTheDocument();
    });
  });

  it("shows backend 422 feedback without losing the lock dialog", async () => {
    vi.mocked(adminUserApi.lockUser).mockRejectedValue({
      status: 422,
      message: "Không thể khóa tài khoản quản trị.",
    });
    renderPage();
    fireEvent.click(await screen.findByRole("button", { name: /member@example.com/ }));
    expect(await screen.findByText("Refresh token còn hiệu lực")).toBeInTheDocument();
    fireEvent.click(await screen.findByRole("button", { name: "Khóa tài khoản" }));
    fireEvent.change(screen.getByLabelText(/Lý do/), { target: { value: "Test reason" } });
    fireEvent.click(screen.getByRole("button", { name: "Xác nhận khóa" }));

    expect((await screen.findAllByRole("alert"))[0]).toHaveTextContent("Không thể khóa tài khoản quản trị.");
    expect(screen.getByRole("dialog", { name: "Khóa tài khoản" })).toBeInTheDocument();
  });

  it("requires confirmation before unlocking a locked user", async () => {
    const locked: AdminUserDetails = {
      ...details,
      status: "LOCKED",
      lockedAt: "2026-06-02T10:00:00",
      lockedReason: "Policy violation",
    };
    vi.mocked(adminUserApi.listUsers).mockResolvedValue({
      content: [{ ...activeUser, status: "LOCKED" }],
      number: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    vi.mocked(adminUserApi.getUser).mockResolvedValue(locked);

    renderPage();
    fireEvent.click(await screen.findByRole("button", { name: /member@example.com/ }));
    fireEvent.click(await screen.findByRole("button", { name: "Mở khóa" }));
    const dialogs = screen.getAllByRole("dialog");
    fireEvent.click(within(dialogs[dialogs.length - 1]).getByRole("button", { name: "Mở khóa" }));

    await waitFor(() => expect(adminUserApi.unlockUser).toHaveBeenCalledWith("user-1"));
  });
});
