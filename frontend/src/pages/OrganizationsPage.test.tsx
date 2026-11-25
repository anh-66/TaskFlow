import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";
import { OrganizationsPage } from "./OrganizationsPage";
import { organizationApi } from "../api/organization";

const mockNavigate = vi.fn();
vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom");
  return {
    ...actual,
    useNavigate: () => mockNavigate,
  };
});

vi.mock("../api/organization", () => ({
  organizationApi: {
    list: vi.fn(),
    create: vi.fn(),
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
    <MemoryRouter>
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    </MemoryRouter>
  );
};

describe("OrganizationsPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it("hiển thị empty state và lời kêu gọi tạo tổ chức khi chưa có tổ chức", async () => {
    vi.mocked(organizationApi.list).mockResolvedValueOnce({
      content: [],
      page: 0,
      size: 6,
      totalElements: 0,
      totalPages: 0,
    });

    render(<OrganizationsPage />, { wrapper: createWrapper() });

    expect(
      await screen.findByText("Bạn chưa tham gia tổ chức nào")
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /Tạo tổ chức đầu tiên/i })
    ).toBeInTheDocument();
  });

  it("hiển thị danh sách tổ chức với vai trò tương ứng và chuyển org khi click", async () => {
    vi.mocked(organizationApi.list).mockResolvedValueOnce({
      content: [
        {
          id: "org-1",
          name: "TaskFlow Core Org",
          description: "Mô tả công ty",
          myRole: "OWNER",
          status: "ACTIVE",
        },
        {
          id: "org-2",
          name: "Sub Team",
          description: "Đội dự án",
          myRole: "MEMBER",
          status: "ACTIVE",
        },
      ],
      page: 0,
      size: 6,
      totalElements: 2,
      totalPages: 1,
    });

    render(<OrganizationsPage />, { wrapper: createWrapper() });

    expect(await screen.findByText("TaskFlow Core Org")).toBeInTheDocument();
    expect(screen.getByText("Chủ sở hữu")).toBeInTheDocument();
    expect(screen.getByText("Sub Team")).toBeInTheDocument();
    expect(screen.getByText("Thành viên")).toBeInTheDocument();

    // Click vào card tổ chức
    fireEvent.click(screen.getByText("TaskFlow Core Org"));

    expect(localStorage.getItem("taskflow_selected_org_id")).toBe("org-1");
    expect(mockNavigate).toHaveBeenCalledWith("/orgs/org-1");
  });
});
