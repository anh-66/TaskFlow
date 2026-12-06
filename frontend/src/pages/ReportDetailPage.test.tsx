import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { supportReportApi, type SupportReportDetails } from "../api/support";
import ReportDetailPage from "./ReportDetailPage";

vi.mock("../api/support", () => ({
  supportReportApi: { create: vi.fn(), listMine: vi.fn(), getMine: vi.fn(), addComment: vi.fn() },
}));

const report: SupportReportDetails = {
  id: "report-1",
  reporterUserId: "user-1",
  type: "BUG",
  title: "Save button issue",
  description: "Saving fails.",
  pageUrl: null,
  organizationId: null,
  projectId: null,
  status: "RESOLVED",
  assignedAdminId: null,
  resolutionNote: "Fixed.",
  createdAt: "2026-06-01T10:00:00",
  updatedAt: "2026-06-01T12:00:00",
  resolvedAt: "2026-06-01T12:00:00",
  comments: [
    {
      id: "public-comment",
      authorUserId: "admin-1",
      authorType: "ADMIN",
      content: "This issue is fixed.",
      internal: false,
      createdAt: "2026-06-01T11:00:00",
    },
    {
      id: "internal-comment",
      authorUserId: "admin-1",
      authorType: "ADMIN",
      content: "Internal-only note",
      internal: true,
      createdAt: "2026-06-01T11:30:00",
    },
  ],
};

it("shows public replies, hides internal comments and hides reply form after closure", async () => {
  vi.mocked(supportReportApi.getMine).mockResolvedValue(report);
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={["/reports/report-1"]}>
        <Routes>
          <Route path="/reports/:reportId" element={<ReportDetailPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );

  expect(await screen.findByText("This issue is fixed.")).toBeInTheDocument();
  expect(screen.queryByText("Internal-only note")).not.toBeInTheDocument();
  expect(screen.queryByRole("textbox", { name: "Bình luận" })).not.toBeInTheDocument();
  expect(screen.getByText("RESOLVED")).toBeInTheDocument();
});
