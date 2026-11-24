import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { Header } from "./Header";
import { useAuthStore } from "../../store/auth";

const mockLogout = vi.fn();
vi.mock("../../hooks/useAuth", () => ({
  useAuth: () => ({
    logout: mockLogout,
  }),
}));

vi.mock("../../store/auth", () => ({
  useAuthStore: vi.fn(),
}));

describe("Header", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(useAuthStore).mockReturnValue({
      user: {
        id: "u1",
        email: "user@taskflow.dev",
        displayName: "Trần Thị B",
      },
    } as any);
  });

  it("hiển thị tên người dùng và avatar chữ cái đầu", () => {
    render(
      <MemoryRouter>
        <Header onToggleSidebar={vi.fn()} />
      </MemoryRouter>
    );

    expect(screen.getByText("Trần Thị B")).toBeInTheDocument();
    expect(screen.getByText("T")).toBeInTheDocument();
  });

  it("mở menu khi click user và hiển thị nút Hồ sơ, Đăng xuất", () => {
    render(
      <MemoryRouter>
        <Header onToggleSidebar={vi.fn()} />
      </MemoryRouter>
    );

    // Mở dropdown
    const userBtn = screen.getByRole("button", { name: /Trần Thị B/i });
    fireEvent.click(userBtn);

    expect(screen.getByText("Hồ sơ")).toBeInTheDocument();
    expect(screen.getByText("Đăng xuất")).toBeInTheDocument();
  });

  it("gọi logout khi bấm Đăng xuất", async () => {
    render(
      <MemoryRouter>
        <Header onToggleSidebar={vi.fn()} />
      </MemoryRouter>
    );

    const userBtn = screen.getByRole("button", { name: /Trần Thị B/i });
    fireEvent.click(userBtn);

    const logoutBtn = screen.getByText("Đăng xuất");
    fireEvent.click(logoutBtn);

    expect(mockLogout).toHaveBeenCalledTimes(1);
  });

  it("gọi onToggleSidebar khi bấm menu mobile", () => {
    const toggleSpy = vi.fn();
    render(
      <MemoryRouter>
        <Header onToggleSidebar={toggleSpy} />
      </MemoryRouter>
    );

    const menuBtn = screen.getByLabelText("Mở danh mục");
    fireEvent.click(menuBtn);

    expect(toggleSpy).toHaveBeenCalledTimes(1);
  });
});
