import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, useLocation } from "react-router-dom";
import { adminUserApi } from "../../api/admin";
import { userApi } from "../../api/user";
import AdminAuditLogsPage from "./AdminAuditLogsPage";

vi.mock("../../api/admin", () => ({
  adminUserApi: { listAuditLogs: vi.fn() },
}));
vi.mock("../../api/user", () => ({
  userApi: { lookupUsers: vi.fn() },
}));

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(adminUserApi.listAuditLogs).mockResolvedValue({
    content: [{
      id: "log-1",
      adminUserId: "admin-1",
      action: "USER_LOCKED",
      targetType: "USER",
      targetId: "user-2",
      details: "Policy violation",
      createdAt: "2026-06-02T10:00:00",
    }],
    number: 0,
    size: 20,
    totalElements: 21,
    totalPages: 2,
  });
  vi.mocked(userApi.lookupUsers).mockResolvedValue([
    { id: "admin-1", displayName: "Admin One" },
    { id: "user-2", displayName: "Member Two" },
  ]);
});

it("filters audit logs and resolves actor/target names through user lookup", async () => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={["/admin/audit-logs?adminUserId=admin-1&action=USER_LOCKED&targetType=USER&createdFrom=2026-06-01&page=0&size=20"]}>
        <AdminAuditLogsPage />
        <CurrentSearch />
      </MemoryRouter>
    </QueryClientProvider>
  );

  expect(await screen.findByText("Policy violation")).toBeInTheDocument();
  expect(await screen.findByText("Admin One")).toBeInTheDocument();
  expect(await screen.findByText("Member Two")).toBeInTheDocument();
  expect(adminUserApi.listAuditLogs).toHaveBeenCalledWith({
    adminUserId: "admin-1",
    action: "USER_LOCKED",
    targetType: "USER",
    createdFrom: "2026-06-01",
    createdTo: undefined,
    page: 0,
    size: 20,
  });
  await waitFor(() => {
    expect(userApi.lookupUsers).toHaveBeenCalledWith(["admin-1", "user-2"]);
  });

  fireEvent.click(screen.getByRole("button", { name: "Tiếp" }));
  await waitFor(() => expect(screen.getByTestId("search")).toHaveTextContent("page=1"));
});

function CurrentSearch() {
  const location = useLocation();
  return <output data-testid="search">{location.search}</output>;
}
