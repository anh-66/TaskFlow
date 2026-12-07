import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { useAuthStore } from "../store/auth";
import AdminLayout from "./AdminLayout";

describe("AdminLayout", () => {
  beforeEach(() => {
    useAuthStore.setState({
      user: {
        id: "admin-1",
        email: "admin@example.com",
        displayName: "System Admin",
        platformRole: "SYSTEM_ADMIN",
      },
    });
  });

  it("renders grouped admin navigation, identity, logout and nested content", () => {
    render(
      <MemoryRouter initialEntries={["/admin"]}>
        <Routes>
          <Route path="/admin" element={<AdminLayout />}>
            <Route index element={<h1>Tổng quan quản trị</h1>} />
          </Route>
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText("Khu vực quản trị")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Quản trị hệ thống" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Tổng quan hệ thống/ })).toHaveAttribute("href", "/admin");
    expect(screen.getByRole("link", { name: /Quản lý người dùng/ })).toHaveAttribute("href", "/admin/users");
    expect(screen.getByRole("heading", { name: "Tiếp nhận báo cáo" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Báo cáo từ người dùng/ })).toHaveAttribute("href", "/admin/reports");
    expect(screen.getByRole("link", { name: /Nhật ký hoạt động/ })).toHaveAttribute("href", "/admin/audit-logs");
    expect(screen.getByRole("heading", { name: "Cá nhân" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Hồ sơ cá nhân" })).toHaveAttribute("href", "/admin/profile");
    expect(screen.getAllByText("System Admin")).toHaveLength(2);
    expect(screen.getByRole("button", { name: "Đăng xuất" })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /Quay lại ứng dụng/ })).not.toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Tổng quan quản trị" })).toBeInTheDocument();
  });
});
