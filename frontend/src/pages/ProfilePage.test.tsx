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
    sendPasswordOtp: vi.fn(),
    changePassword: vi.fn(),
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

  it("cho phép đặt lại mật khẩu thành công và báo lỗi khi xác nhận không khớp", async () => {
    vi.mocked(userApi.getMe).mockResolvedValue({
      id: "123",
      email: "test@example.com",
      displayName: "Nguyễn Văn A",
    });
    vi.mocked(userApi.sendPasswordOtp).mockResolvedValueOnce({
      message: "Mã OTP đã được gửi đến email của bạn",
      expiresInSeconds: 300,
      resendAfterSeconds: 60,
    });
    vi.mocked(userApi.changePassword).mockResolvedValueOnce(undefined);

    render(<ProfilePage />, { wrapper: createWrapper() });

    const currentInput = await screen.findByLabelText(/Mật khẩu hiện tại/i);
    const newInput = screen.getByLabelText(/^Mật khẩu mới/i);
    const confirmInput = screen.getByLabelText(/Xác nhận mật khẩu mới/i);
    const otpInput = screen.getByLabelText(/Mã OTP xác thực email/i);
    const sendOtpBtn = screen.getByRole("button", { name: "Gửi mã OTP" });
    const submitBtn = screen.getByRole("button", { name: "Đặt lại mật khẩu" });

    fireEvent.click(sendOtpBtn);
    await waitFor(() => {
      expect(userApi.sendPasswordOtp).toHaveBeenCalledTimes(1);
    });

    // Mật khẩu xác nhận không khớp
    fireEvent.change(currentInput, { target: { value: "oldPass123" } });
    fireEvent.change(newInput, { target: { value: "newPass123" } });
    fireEvent.change(confirmInput, { target: { value: "otherPass123" } });
    fireEvent.change(otpInput, { target: { value: "123456" } });
    fireEvent.click(submitBtn);

    expect(
      await screen.findByText("Mật khẩu xác nhận không khớp")
    ).toBeInTheDocument();
    expect(userApi.changePassword).not.toHaveBeenCalled();

    // Sửa lại khớp và submit
    fireEvent.change(confirmInput, { target: { value: "newPass123" } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(userApi.changePassword).toHaveBeenCalledWith({
        currentPassword: "oldPass123",
        newPassword: "newPass123",
        otp: "123456",
      });
      expect(
        screen.getByText("Đặt lại mật khẩu thành công!")
      ).toBeInTheDocument();
    });
  });
});
