import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ProfilePage } from "./ProfilePage";
import { userApi } from "../api/user";

vi.mock("../store/auth", () => ({
  useAuthStore: (selector?: (state: any) => any) => {
    const state = {
      setUser: vi.fn(),
      user: null,
    };
    return selector ? selector(state) : state;
  },
}));

vi.mock("../api/user", () => ({
  userApi: {
    getMe: vi.fn(),
    updateProfile: vi.fn(),
    uploadAvatar: vi.fn(),
    removeAvatar: vi.fn(),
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
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  );
};

describe("ProfilePage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("hiển thị thông tin người dùng tải từ backend", async () => {
    vi.mocked(userApi.getMe).mockResolvedValueOnce({
      id: "123",
      email: "test@example.com",
      displayName: "Nguyễn Văn A",
    });

    render(<ProfilePage />, { wrapper: createWrapper() });

    expect(await screen.findByDisplayValue("Nguyễn Văn A")).toBeInTheDocument();
    expect(screen.getByDisplayValue("test@example.com")).toBeInTheDocument();
  });

  it("cho phép sửa displayName và hiển thị thông báo thành công", async () => {
    vi.mocked(userApi.getMe).mockResolvedValueOnce({
      id: "123",
      email: "test@example.com",
      displayName: "Nguyễn Văn A",
    });

    vi.mocked(userApi.updateProfile).mockResolvedValueOnce({
      id: "123",
      email: "test@example.com",
      displayName: "Nguyễn Văn Mới",
    });

    render(<ProfilePage />, { wrapper: createWrapper() });

    const input = await screen.findByDisplayValue("Nguyễn Văn A");
    fireEvent.change(input, { target: { value: "Nguyễn Văn Mới" } });

    const submitBtn = screen.getByRole("button", { name: /Lưu thay đổi/i });
    expect(submitBtn).not.toBeDisabled();

    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(userApi.updateProfile).toHaveBeenCalledWith({
        displayName: "Nguyễn Văn Mới",
      });
      expect(
        screen.getByText("Cập nhật hồ sơ thành công!")
      ).toBeInTheDocument();
    });
  });

  it("cho phép chọn và tải lên ảnh đại diện", async () => {
    vi.mocked(userApi.getMe).mockResolvedValueOnce({
      id: "123",
      email: "test@example.com",
      displayName: "Nguyễn Văn A",
    });
    vi.mocked(userApi.uploadAvatar).mockResolvedValueOnce({
      id: "123",
      email: "test@example.com",
      displayName: "Nguyễn Văn A",
      avatarUrl: "data:image/png;base64,AAAA",
    });

    render(<ProfilePage />, { wrapper: createWrapper() });

    const file = new File(["avatar"], "avatar.png", { type: "image/png" });
    const input = await screen.findByLabelText("Chọn ảnh");
    fireEvent.change(input, { target: { files: [file] } });

    fireEvent.click(screen.getByRole("button", { name: "Tải lên" }));

    await waitFor(() => {
      expect(userApi.uploadAvatar).toHaveBeenCalledWith(file);
      expect(screen.getByText("Cập nhật ảnh đại diện thành công!")).toBeInTheDocument();
    });
  });

  it("báo lỗi validation nếu displayName để trống", async () => {
    vi.mocked(userApi.getMe).mockResolvedValueOnce({
      id: "123",
      email: "test@example.com",
      displayName: "Nguyễn Văn A",
    });

    render(<ProfilePage />, { wrapper: createWrapper() });

    const input = await screen.findByDisplayValue("Nguyễn Văn A");
    fireEvent.change(input, { target: { value: "" } });

    const submitBtn = screen.getByRole("button", { name: /Lưu thay đổi/i });
    fireEvent.click(submitBtn);

    expect(
      await screen.findByText("Tên hiển thị không được để trống")
    ).toBeInTheDocument();
  });
});
