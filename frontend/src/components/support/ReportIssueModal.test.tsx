import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { supportReportApi } from "../../api/support";
import { ReportIssueModal } from "./ReportIssueModal";

vi.mock("../../api/support", () => ({
  supportReportApi: { create: vi.fn(), listMine: vi.fn(), getMine: vi.fn(), addComment: vi.fn() },
}));

function renderModal(path = "/orgs/org-9/projects/project-7") {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="*" element={<ReportIssueModal isOpen onClose={vi.fn()} />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(supportReportApi.create).mockResolvedValue({
    id: "report-1",
    status: "OPEN",
    createdAt: "2026-06-01T10:00:00",
  });
});

it("submits a report with page and organization/project context", async () => {
  window.history.pushState({}, "", "/orgs/org-9/projects/project-7?tab=overview");
  renderModal();

  fireEvent.change(screen.getByLabelText(/Tiêu đề/), { target: { value: "Save button issue" } });
  fireEvent.change(screen.getByLabelText(/Mô tả/), { target: { value: "The save button fails." } });
  fireEvent.click(screen.getByRole("button", { name: "Gửi báo cáo" }));

  await waitFor(() => {
    expect(supportReportApi.create).toHaveBeenCalledWith({
      type: "BUG",
      title: "Save button issue",
      description: "The save button fails.",
      pageUrl: window.location.href,
      organizationId: "org-9",
      projectId: "project-7",
    });
  });
  await waitFor(() => {
    expect(screen.getByLabelText(/Tiêu đề/)).toHaveValue("");
  });
});

it("shows a clear report limit message for HTTP 429", async () => {
  vi.mocked(supportReportApi.create).mockRejectedValue({
    status: 429,
    message: "Too many reports",
  });
  renderModal("/projects/project-7");
  fireEvent.change(screen.getByLabelText(/Tiêu đề/), { target: { value: "A report" } });
  fireEvent.change(screen.getByLabelText(/Mô tả/), { target: { value: "Details" } });
  fireEvent.click(screen.getByRole("button", { name: "Gửi báo cáo" }));

  expect(await screen.findByRole("alert")).toHaveTextContent(
    "Bạn đã đạt giới hạn 10 báo cáo trong 24 giờ."
  );
  await waitFor(() => {
    expect(screen.getByRole("button", { name: "Gửi báo cáo" })).toBeEnabled();
  });
});

it("omits all page context when the user turns off context attachment", async () => {
  renderModal("/orgs/org-9/projects/project-7");
  fireEvent.change(screen.getByLabelText(/Tiêu đề/), { target: { value: "Private report" } });
  fireEvent.change(screen.getByLabelText(/Mô tả/), { target: { value: "Details" } });
  fireEvent.click(screen.getByLabelText("Đính kèm URL hiện tại và mã tổ chức/dự án nếu có"));
  fireEvent.click(screen.getByRole("button", { name: "Gửi báo cáo" }));

  await waitFor(() => {
    expect(supportReportApi.create).toHaveBeenCalledWith({
      type: "BUG",
      title: "Private report",
      description: "Details",
    });
  });
  await waitFor(() => {
    expect(screen.getByLabelText(/Tiêu đề/)).toHaveValue("");
  });
});
