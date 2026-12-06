import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { adminReportApi, type AdminReportDetails } from "../../api/admin";
import { useAuthStore } from "../../store/auth";
import AdminReportDetailPage from "./AdminReportDetailPage";

vi.mock("../../api/admin", () => ({
  adminReportApi: {
    getReport: vi.fn(),
    updateReport: vi.fn(),
    addComment: vi.fn(),
    listReports: vi.fn(),
    getStats: vi.fn(),
  },
}));

const createReport = (status: AdminReportDetails["status"]): AdminReportDetails => ({
  id: "report-1",
  reporterUserId: "user-1",
  type: "BUG",
  title: "Cannot save",
  description: "Save button fails.",
  pageUrl: "https://taskflow.example/page",
  organizationId: "org-ref",
  projectId: "project-ref",
  status,
  assignedAdminId: null,
  resolutionNote: null,
  createdAt: "2026-06-01T10:00:00",
  updatedAt: "2026-06-01T10:00:00",
  resolvedAt: null,
  comments: [
    {
      id: "comment-1",
      authorUserId: "admin-2",
      authorType: "ADMIN",
      content: "Internal triage",
      internal: true,
      createdAt: "2026-06-01T11:00:00",
    },
  ],
  events: [
    {
      id: "event-1",
      actorUserId: "admin-2",
      eventType: "STATUS_CHANGED",
      oldValue: "OPEN",
      newValue: status,
      createdAt: "2026-06-01T10:30:00",
    },
  ],
});

function renderDetail(report: AdminReportDetails) {
  vi.mocked(adminReportApi.getReport).mockResolvedValue(report);
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={["/admin/reports/report-1"]}>
        <Routes>
          <Route path="/admin/reports/:reportId" element={<AdminReportDetailPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  useAuthStore.setState({
    user: { id: "admin-1", displayName: "Admin", platformRole: "SYSTEM_ADMIN" },
  });
  vi.mocked(adminReportApi.updateReport).mockResolvedValue({
    id: "report-1",
    reporterUserId: "user-1",
    type: "BUG",
    title: "Cannot save",
    status: "IN_PROGRESS",
    assignedAdminId: "admin-1",
    createdAt: "2026-06-01T10:00:00",
    updatedAt: "2026-06-01T10:30:00",
  });
  vi.mocked(adminReportApi.addComment).mockResolvedValue({
    id: "comment-new",
    authorUserId: "admin-1",
    authorType: "ADMIN",
    content: "Investigating",
    internal: true,
    createdAt: "2026-06-01T12:00:00",
  });
});

afterEach(() => {
  act(() => useAuthStore.setState({ user: null }));
});

describe("AdminReportDetailPage", () => {
  it.each([
    ["OPEN", ["IN_PROGRESS", "REJECTED"]],
    ["IN_PROGRESS", ["RESOLVED", "REJECTED"]],
    ["RESOLVED", ["IN_PROGRESS"]],
    ["REJECTED", ["IN_PROGRESS"]],
  ] as const)("offers only valid transitions from %s", async (status, transitions) => {
    renderDetail(createReport(status));
    const select = await screen.findByRole("combobox", { name: "Chuyển sang" });
    const options = Array.from((select as HTMLSelectElement).options).map((option) => option.value).filter(Boolean);
    expect(options).toEqual(transitions);
  });

  it("requires a resolution note when moving an in-progress report to RESOLVED", async () => {
    renderDetail(createReport("IN_PROGRESS"));
    fireEvent.change(await screen.findByRole("combobox", { name: "Chuyển sang" }), {
      target: { value: "RESOLVED" },
    });
    const updateButton = screen.getByRole("button", { name: "Cập nhật trạng thái" });
    expect(updateButton).toBeDisabled();
    fireEvent.change(screen.getByLabelText(/Ghi chú xử lý/), { target: { value: "Fixed and verified." } });
    fireEvent.click(updateButton);

    await waitFor(() => {
      expect(adminReportApi.updateReport).toHaveBeenCalledWith("report-1", {
        status: "RESOLVED",
        resolutionNote: "Fixed and verified.",
      });
    });
  });

  it("shows internal comments and submits admin replies with the internal flag", async () => {
    renderDetail(createReport("OPEN"));
    expect(await screen.findByText("Internal triage")).toBeInTheDocument();
    expect(screen.getByText("Nội bộ · chỉ admin")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Nội dung"), { target: { value: "Investigating" } });
    fireEvent.click(screen.getByLabelText("Chỉ admin thấy (ghi chú nội bộ)"));
    fireEvent.click(screen.getByRole("button", { name: "Gửi phản hồi" }));

    await waitFor(() => {
      expect(adminReportApi.addComment).toHaveBeenCalledWith("report-1", {
        content: "Investigating",
        internal: true,
      });
    });
  });
});
