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

  it("renders admin navigation, identity, app link and nested content", () => {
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
    expect(screen.getByRole("link", { name: /Tổng quan/ })).toHaveAttribute("href", "/admin");
    expect(screen.getByRole("link", { name: /Người dùng/ })).toHaveAttribute("href", "/admin/users");
    expect(screen.getByRole("link", { name: /Báo cáo sự cố/ })).toHaveAttribute("href", "/admin/reports");
    expect(screen.getByRole("link", { name: /Nhật ký hoạt động/ })).toHaveAttribute("href", "/admin/audit-logs");
    expect(screen.getByText("Sắp có").parentElement).toHaveAttribute("aria-disabled", "true");
    expect(screen.getAllByText("System Admin")).toHaveLength(2);
    expect(screen.getByRole("link", { name: /Quay lại ứng dụng/ })).toHaveAttribute("href", "/");
    expect(screen.getByRole("heading", { name: "Tổng quan quản trị" })).toBeInTheDocument();
  });
});
