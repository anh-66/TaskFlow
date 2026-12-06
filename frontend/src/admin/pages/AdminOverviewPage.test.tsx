import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { adminReportApi, adminUserApi } from "../../api/admin";
import AdminOverviewPage from "./AdminOverviewPage";

vi.mock("../../api/admin", () => ({
  adminUserApi: { getUserStats: vi.fn() },
  adminReportApi: { getStats: vi.fn() },
}));

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(adminUserApi.getUserStats).mockResolvedValue({
    total: 15,
    active: 12,
    locked: 3,
    admins: 1,
    newToday: 2,
    new7d: 4,
    new30d: 8,
    activeLast7d: 9,
    signupsPerDay: [
      { date: "2026-06-01", count: 0 },
      { date: "2026-06-02", count: 2 },
    ],
  });
  vi.mocked(adminReportApi.getStats).mockRejectedValue({
    status: 403,
    message: "Forbidden",
  });
});

it("keeps user metrics and chart available when the report statistics API fails", async () => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <AdminOverviewPage />
      </MemoryRouter>
    </QueryClientProvider>
  );

  expect(await screen.findByText("15")).toBeInTheDocument();
  expect(screen.getByRole("img", { name: "Biểu đồ số lượt đăng ký theo ngày" })).toBeInTheDocument();
  expect(screen.getAllByText("Bạn không có quyền xem thống kê này.")).toHaveLength(2);
  expect(adminUserApi.getUserStats).toHaveBeenCalledWith(30);

  fireEvent.change(screen.getByRole("combobox", { name: "Khoảng biểu đồ" }), {
    target: { value: "7" },
  });
  await waitFor(() => expect(adminUserApi.getUserStats).toHaveBeenCalledWith(7));
});
