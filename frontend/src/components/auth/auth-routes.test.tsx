import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { useAuthStore } from "../../store/auth";
import ProtectedRoute from "./ProtectedRoute";
import PublicOnlyRoute from "./PublicOnlyRoute";

vi.mock("../../store/auth", () => ({
  useAuthStore: vi.fn(),
}));

const renderWithRouter = (ui: React.ReactNode, initialEntries = ["/"]) =>
  render(
    <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
  );

let currentAuthState: Record<string, unknown>;

const mockAuthState = (state: Record<string, unknown>) => {
  currentAuthState = state;
  vi.mocked(useAuthStore).mockImplementation(() => currentAuthState);
};

describe("ProtectedRoute", () => {
  beforeEach(() => {
    vi.resetModules();
    mockAuthState({
      accessToken: null,
      refreshToken: null,
      user: null,
      isLoading: false,
    });
  });

  test("chưa đăng nhập không render children (chuyển hướng /login)", () => {
    renderWithRouter(
      <ProtectedRouteTest>
        <span data-testid="protected">Nội dung bảo vệ</span>
      </ProtectedRouteTest>
    );
    expect(screen.queryByTestId("protected")).toBeNull();
  });

  test("đã đăng nhập render children", () => {
    mockAuthState({
      accessToken: "access-token",
      refreshToken: "refresh-token",
      user: {
        id: "1",
        displayName: "Nguyen Van A",
        email: "a@example.com",
      },
      isLoading: false,
    });

    renderWithRouter(
      <ProtectedRouteTest>
        <span data-testid="protected">Nội dung bảo vệ</span>
      </ProtectedRouteTest>
    );
    expect(screen.getByTestId("protected")).toBeInTheDocument();
  });

  test("đang khôi phục phiên không render children", () => {
    mockAuthState({
      accessToken: null,
      refreshToken: "refresh-token",
      user: null,
      isLoading: true,
    });

    renderWithRouter(
      <ProtectedRouteTest>
        <span data-testid="protected">Nội dung bảo vệ</span>
      </ProtectedRouteTest>
    );
    expect(screen.queryByTestId("protected")).toBeNull();
  });
});

describe("PublicOnlyRoute", () => {
  beforeEach(() => {
    vi.resetModules();
    mockAuthState({
      accessToken: null,
      refreshToken: null,
      user: null,
      isLoading: false,
    });
  });

  test("chưa đăng nhập render children", () => {
    renderWithRouter(
      <PublicOnlyRouteTest>
        <span data-testid="public">Trang công khai</span>
      </PublicOnlyRouteTest>
    );
    expect(screen.getByTestId("public")).toBeInTheDocument();
  });

  test("đã đăng nhập không render children (chuyển hướng)", () => {
    mockAuthState({
      accessToken: "access-token",
      refreshToken: "refresh-token",
      user: { id: "1", displayName: "Nguyen Van A" },
      isLoading: false,
    });

    renderWithRouter(
      <PublicOnlyRouteTest>
        <span data-testid="public">Trang công khai</span>
      </PublicOnlyRouteTest>
    );
    expect(screen.queryByTestId("public")).toBeNull();
  });
});

function ProtectedRouteTest({ children }: { children: React.ReactNode }) {
  return <ProtectedRoute>{children}</ProtectedRoute>;
}

function PublicOnlyRouteTest({ children }: { children: React.ReactNode }) {
  return <PublicOnlyRoute>{children}</PublicOnlyRoute>;
}

