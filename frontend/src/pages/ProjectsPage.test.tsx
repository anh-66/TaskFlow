import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";
import { ProjectsPage } from "./ProjectsPage";
import { projectApi } from "../api/project";
import type { PageResponse, Project } from "../types";

const mockNavigate = vi.fn();
vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom");
  return {
    ...actual,
    useNavigate: () => mockNavigate,
    useParams: () => ({ orgId: "org-1" }),
  };
});

vi.mock("../api/project", () => ({
  projectApi: {
    listByOrg: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    archive: vi.fn(),
  },
}));

const createWrapper = () => {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  return ({ children }: { children: React.ReactNode }) => (
    <MemoryRouter initialEntries={["/orgs/org-1/projects"]}>
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    </MemoryRouter>
  );
};

const mockProjects: PageResponse<Project> = {
  content: [
    {
      id: "proj-1",
      orgId: "org-1",
      name: "Dự án A",
      description: "Mô tả dự án A",
      priority: "HIGH",
      status: "ACTIVE",
      myProjectRole: "OWNER",
      startDate: "2026-01-01",
      endDate: "2026-12-31",
      createdAt: "2026-01-01T00:00:00Z",
    },
    {
      id: "proj-2",
      orgId: "org-1",
      name: "Dự án B",
      description: undefined,
      priority: "LOW",
      status: "ARCHIVED",
      myProjectRole: "MEMBER",
      startDate: undefined,
      endDate: undefined,
      createdAt: "2026-02-01T00:00:00Z",
    },
  ],
  totalElements: 2,
  totalPages: 1,
  size: 10,
  number: 0,
};

describe("ProjectsPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it("hiển thị empty state khi chưa có dự án", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce({
      content: [],
      number: 0,
      size: 10,
      totalElements: 0,
      totalPages: 0,
    });

    render(<ProjectsPage />, { wrapper: createWrapper() });

    expect(
      await screen.findByText("Chưa có dự án nào. Hãy tạo dự án đầu tiên!")
    ).toBeInTheDocument();
  });

  it("hiển thị danh sách dự án với priority, ngày, vai trò và nút thao tác", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);

    render(<ProjectsPage />, { wrapper: createWrapper() });

    expect(await screen.findByText("Dự án A")).toBeInTheDocument();
    expect(await screen.findByText("Dự án B")).toBeInTheDocument();
    expect(screen.getByText("Cao")).toBeInTheDocument();
    expect(screen.getByText("Thấp")).toBeInTheDocument();
    expect(screen.getByText("01/01/2026")).toBeInTheDocument();
    expect(screen.getByText("31/12/2026")).toBeInTheDocument();
    expect(screen.getByText("Đang hoạt động")).toBeInTheDocument();
    expect(screen.getByText("Đã lưu trữ")).toBeInTheDocument();
    expect(screen.getByText("Chủ sở hữu")).toBeInTheDocument();
    expect(screen.getByText("Thành viên")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Sửa/i })).toBeInTheDocument();
  });

  it("chỉ hiển thị nút Lưu trữ cho PM/Owner (OWNER, ADMIN), không hiển thị cho MEMBER", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);

    render(<ProjectsPage />, { wrapper: createWrapper() });

    expect(
      screen.getAllByRole("button", { name: /Lưu trữ/i })
    ).toHaveLength(1);
  });
  it("mở modal tạo dự án và submit thành công", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);
    vi.mocked(projectApi.create).mockResolvedValueOnce({
      id: "proj-3",
      orgId: "org-1",
      name: "Dự án mới",
      status: "ACTIVE",
    });

    render(<ProjectsPage />, { wrapper: createWrapper() });

    fireEvent.click(screen.getByRole("button", { name: /Tạo dự án/i }));

    const dialog = await screen.findByRole("dialog");

    fireEvent.change(within(dialog).getByLabelText(/Tên dự án/i), {
      target: { value: "Dự án mới" },
    });
    fireEvent.change(within(dialog).getByLabelText(/Mô tả/i), {
      target: { value: "Mô tả dự án mới" },
    });
    fireEvent.change(within(dialog).getByLabelText(/Độ ưu tiên/i), {
      target: { value: "HIGH" },
    });

    fireEvent.click(within(dialog).getByRole("button", { name: /Tạo dự án/i }));

    await screen.findByText("Tạo dự án thành công!");
    expect(projectApi.create).toHaveBeenCalledTimes(1);
    expect(projectApi.create).toHaveBeenCalledWith(
      "org-1",
      expect.objectContaining({
        name: "Dự án mới",
        description: "Mô tả dự án mới",
        priority: "HIGH",
        startDate: expect.stringMatching(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/),
        endDate: expect.stringMatching(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/),
      })
    );
  });

  it("mở modal sửa dự án và submit thành công", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);
    vi.mocked(projectApi.update).mockResolvedValueOnce({
      id: "proj-1",
      orgId: "org-1",
      name: "Dự án A đã sửa",
      status: "ACTIVE",
    });

    render(<ProjectsPage />, { wrapper: createWrapper() });

    await screen.findByText("Dự án A");

    fireEvent.click(screen.getAllByRole("button", { name: /Sửa/i })[0]);

    await screen.findByRole("dialog");
    expect(screen.getByLabelText(/Tên dự án/i)).toHaveValue("Dự án A");

    fireEvent.click(screen.getByRole("button", { name: /Cập nhật/i }));

    await screen.findByText("Cập nhật dự án thành công!");
    expect(projectApi.update).toHaveBeenCalledTimes(1);
  });

  it("xử lý archive dự án với hộp xác nhận", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);
    vi.mocked(projectApi.archive).mockResolvedValueOnce(undefined);

    render(<ProjectsPage />, { wrapper: createWrapper() });

    await screen.findByText("Dự án A");

    fireEvent.click(screen.getAllByRole("button", { name: /Lưu trữ/i })[0]);

    await screen.findByRole("dialog");

    fireEvent.click(screen.getByRole("button", { name: /Lưu trữ/i }));

    await screen.findByText("Đã lưu trữ dự án.");
    expect(projectApi.archive).toHaveBeenCalledWith("proj-1");
  });

  it("xử lý lỗi 403 khi archive và thông báo", async () => {
    const error403: any = new Error("Forbidden");
    error403.response = { status: 403, data: { message: "Forbidden" } };
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);
    vi.mocked(projectApi.archive).mockRejectedValueOnce(error403);

    render(<ProjectsPage />, { wrapper: createWrapper() });

    await screen.findByText("Dự án A");

    fireEvent.click(screen.getAllByRole("button", { name: /Lưu trữ/i })[0]);

    await screen.findByRole("dialog");

    fireEvent.click(screen.getByRole("button", { name: /Lưu trữ/i }));

    await screen.findByText("Bạn không có quyền lưu trữ dự án này.");
  });

  it("xử lý lỗi 409 khi sửa và yêu cầu tải lại", async () => {
    const error409: any = new Error("Conflict");
    error409.response = { status: 409, data: { message: "Conflict" } };
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);
    vi.mocked(projectApi.update).mockRejectedValueOnce(error409);

    render(<ProjectsPage />, { wrapper: createWrapper() });

    await screen.findByText("Dự án A");

    fireEvent.click(screen.getAllByRole("button", { name: /Sửa/i })[0]);

    await screen.findByRole("dialog");

    fireEvent.click(screen.getByRole("button", { name: /Cập nhật/i }));

    await screen.findByText("Dữ liệu đã thay đổi. Vui lòng tải lại trang.");
  });

  it("lọc theo trạng thái ACTIVE", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce(mockProjects);

    render(<ProjectsPage />, { wrapper: createWrapper() });

    await screen.findByText("Dự án A");

    fireEvent.click(screen.getByRole("button", { name: /Đang hoạt động/i }));

    expect(projectApi.listByOrg).toHaveBeenCalledWith(
      "org-1",
      0,
      10,
      "ACTIVE"
    );
  });

  it("phân trang khi có nhiều trang", async () => {
    vi.mocked(projectApi.listByOrg).mockResolvedValueOnce({
      ...mockProjects,
      totalPages: 3,
      totalElements: 25,
    });

    render(<ProjectsPage />, { wrapper: createWrapper() });

    await screen.findByText("Dự án A");

    expect(
      screen.getByText("Hiển thị trang 1 / 3 (Tổng số 25 dự án)")
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /Trang sau/i }));

    expect(projectApi.listByOrg).toHaveBeenCalledWith("org-1", 1, 10, "ALL");
  });
});