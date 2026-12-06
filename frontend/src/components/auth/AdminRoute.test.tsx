import { act, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { useAuthStore } from "../../store/auth";
import AdminRoute from "./AdminRoute";

describe("AdminRoute", () => {
  afterEach(() => {
    act(() => useAuthStore.setState({ user: null }));
  });

  it("renders admin content for a platform administrator", () => {
    useAuthStore.setState({
      user: { id: "admin", displayName: "Admin", platformRole: "SYSTEM_ADMIN" },
    });

    render(
      <MemoryRouter>
        <AdminRoute>
          <div>Admin page</div>
        </AdminRoute>
      </MemoryRouter>
    );

    expect(screen.getByText("Admin page")).toBeInTheDocument();
  });

  it("shows a 403 page for regular users and missing roles", () => {
    useAuthStore.setState({
      user: { id: "user", displayName: "User", platformRole: "USER" },
    });

    const { rerender } = render(
      <MemoryRouter>
        <AdminRoute>
          <div>Admin page</div>
        </AdminRoute>
      </MemoryRouter>
    );
    expect(screen.getByText("403 – Không có quyền")).toBeInTheDocument();
    expect(screen.queryByText("Admin page")).not.toBeInTheDocument();

    act(() => useAuthStore.setState({ user: null }));
    rerender(
      <MemoryRouter>
        <AdminRoute>
          <div>Admin page</div>
        </AdminRoute>
      </MemoryRouter>
    );
    expect(screen.getByText("403 – Không có quyền")).toBeInTheDocument();
  });
});
